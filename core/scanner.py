"""
Windows Wi-Fi Scanner Engine.
Uses Windows WLAN API (wlanapi.dll) to trigger scans and netsh to retrieve BSSIDs.
"""

import re
import time
import ctypes
import threading
import subprocess
from ctypes import wintypes
from typing import List, Dict, Any, Callable, Optional

from core.scorer import StarlinkScorer
from core.distance import WifiDistanceEstimator, Environment
from core.location import LocationService
from core.database import Database

# Windows WLAN API Structures
wlanapi = ctypes.windll.wlanapi

class GUID(ctypes.Structure):
    _fields_ = [
        ("Data1", wintypes.DWORD),
        ("Data2", wintypes.WORD),
        ("Data3", wintypes.WORD),
        ("Data4", wintypes.BYTE * 8)
    ]

class WLAN_INTERFACE_INFO(ctypes.Structure):
    _fields_ = [
        ("InterfaceGuid", GUID),
        ("strInterfaceDescription", wintypes.WCHAR * 256),
        ("isState", wintypes.DWORD)
    ]

class WLAN_INTERFACE_INFO_LIST(ctypes.Structure):
    _fields_ = [
        ("dwNumberOfItems", wintypes.DWORD),
        ("dwIndex", wintypes.DWORD),
        ("InterfaceInfo", WLAN_INTERFACE_INFO * 1)
    ]


def _guid_to_str(guid: GUID) -> str:
    p1 = f"{guid.Data1:08x}"
    p2 = f"{guid.Data2:04x}"
    p3 = f"{guid.Data3:04x}"
    p4 = "".join(f"{b:02x}" for b in guid.Data4[:2])
    p5 = "".join(f"{b:02x}" for b in guid.Data4[2:])
    return f"{p1}-{p2}-{p3}-{p4}-{p5}"


class WifiScanner:
    def __init__(self, scorer: Optional[StarlinkScorer] = None):
        self.scorer = scorer or StarlinkScorer()
        self.distance_estimator = WifiDistanceEstimator()
        self.location_service = LocationService()
        self.db = Database()

        self.is_scanning = False
        self.scan_interval = 3.0  # seconds
        self.scan_count = 0
        self._thread: Optional[threading.Thread] = None
        self._stop_event = threading.Event()

        # Adapter / interface selection
        self.interfaces: List[Dict[str, Any]] = []
        self.selected_interface: str = self.db.get_setting("selected_wifi_interface", "ALL") or "ALL"

        # Callbacks: on_results(networks), on_starlink_detected(network), on_interfaces_updated(interfaces, selected)
        self.on_results: Optional[Callable[[List[Dict[str, Any]]], None]] = None
        self.on_starlink_detected: Optional[Callable[[Dict[str, Any]], None]] = None
        self.on_interfaces_updated: Optional[Callable[[List[Dict[str, Any]], str], None]] = None

        self.refresh_interfaces(notify=False)

    def _run_netsh_silent(self, args: List[str], timeout: int = 5) -> str:
        """Executes a netsh command silently without flashing a console window."""
        try:
            startupinfo = None
            creationflags = 0
            if hasattr(subprocess, "CREATE_NO_WINDOW"):
                creationflags |= subprocess.CREATE_NO_WINDOW
            if hasattr(subprocess, "STARTF_USESHOWWINDOW"):
                startupinfo = subprocess.STARTUPINFO()
                startupinfo.dwFlags |= subprocess.STARTF_USESHOWWINDOW
                startupinfo.wShowWindow = subprocess.SW_HIDE

            r = subprocess.run(
                ["netsh", *args],
                capture_output=True,
                text=True,
                errors="replace",
                timeout=timeout,
                startupinfo=startupinfo,
                creationflags=creationflags
            )
            return r.stdout or ""
        except Exception:
            return ""

    def get_interfaces(self) -> List[Dict[str, Any]]:
        """Queries Windows for all available Wi-Fi network adapters."""
        raw_output = self._run_netsh_silent(["wlan", "show", "interfaces"])
        interfaces: List[Dict[str, Any]] = []
        current: Dict[str, Any] = {}

        for line in raw_output.splitlines():
            line = line.strip()
            if not line:
                continue

            m_name = re.match(r"^Name\s*:\s*(.*)$", line)
            if m_name:
                if current and current.get("name"):
                    interfaces.append(current)
                current = {
                    "name": m_name.group(1).strip(),
                    "description": "",
                    "guid": "",
                    "mac": "",
                    "state": "unknown",
                    "is_connected": False
                }
                continue

            if not current:
                continue

            m_desc = re.match(r"^Description\s*:\s*(.*)$", line)
            if m_desc:
                current["description"] = m_desc.group(1).strip()
                continue

            m_guid = re.match(r"^GUID\s*:\s*(.*)$", line)
            if m_guid:
                current["guid"] = m_guid.group(1).strip().lower()
                continue

            m_mac = re.match(r"^Physical address\s*:\s*(.*)$", line)
            if m_mac:
                current["mac"] = m_mac.group(1).strip().upper()
                continue

            m_state = re.match(r"^State\s*:\s*(.*)$", line)
            if m_state:
                state_val = m_state.group(1).strip()
                current["state"] = state_val
                current["is_connected"] = (state_val.lower() == "connected")
                continue

        if current and current.get("name"):
            interfaces.append(current)

        return interfaces

    def refresh_interfaces(self, notify: bool = True) -> List[Dict[str, Any]]:
        """Refreshes cached Wi-Fi interface list and ensures selected_interface is valid."""
        self.interfaces = self.get_interfaces()
        available_names = [iface["name"] for iface in self.interfaces]

        if self.selected_interface != "ALL" and self.selected_interface not in available_names:
            self.selected_interface = "ALL"

        if notify and self.on_interfaces_updated:
            self.on_interfaces_updated(self.interfaces, self.selected_interface)

        return self.interfaces

    def set_selected_interface(self, interface_name: str, persist: bool = True):
        """Sets active Wi-Fi interface ('ALL' or exact interface name) and persists preference."""
        self.selected_interface = interface_name.strip() if interface_name else "ALL"
        if persist:
            self.db.set_setting("selected_wifi_interface", self.selected_interface)
        if self.on_interfaces_updated:
            self.on_interfaces_updated(self.interfaces, self.selected_interface)

    def trigger_active_scan(self, target_interface: Optional[str] = None) -> bool:
        """Invokes WlanScan on the selected WLAN interface (or all interfaces if 'ALL')."""
        target = target_interface if target_interface is not None else self.selected_interface
        target_guid_str = None

        if target and target.upper() != "ALL":
            if not self.interfaces:
                self.interfaces = self.get_interfaces()
            for iface in self.interfaces:
                if iface["name"].lower() == target.lower():
                    target_guid_str = iface["guid"].lower()
                    break

        client_handle = wintypes.HANDLE()
        negotiated_version = wintypes.DWORD()
        ret = wlanapi.WlanOpenHandle(2, None, ctypes.byref(negotiated_version), ctypes.byref(client_handle))
        if ret != 0:
            return False

        try:
            p_list = ctypes.c_void_p()
            ret = wlanapi.WlanEnumInterfaces(client_handle, None, ctypes.byref(p_list))
            if ret != 0 or not p_list.value:
                return False

            try:
                dw_items = ctypes.cast(p_list, ctypes.POINTER(wintypes.DWORD))[0]
                if dw_items == 0:
                    return False

                offset = WLAN_INTERFACE_INFO_LIST.InterfaceInfo.offset
                info_array_ptr = ctypes.cast(
                    p_list.value + offset,
                    ctypes.POINTER(WLAN_INTERFACE_INFO * dw_items)
                )

                scanned_any = False
                for info in info_array_ptr.contents:
                    if target_guid_str:
                        curr_guid = _guid_to_str(info.InterfaceGuid).lower()
                        if curr_guid != target_guid_str:
                            continue
                    wlanapi.WlanScan(client_handle, ctypes.byref(info.InterfaceGuid), None, None, None)
                    scanned_any = True

                # Fallback if specific GUID was not matched
                if target_guid_str and not scanned_any:
                    for info in info_array_ptr.contents:
                        wlanapi.WlanScan(client_handle, ctypes.byref(info.InterfaceGuid), None, None, None)

                return True
            finally:
                wlanapi.WlanFreeMemory(p_list)
        except Exception:
            return False
        finally:
            wlanapi.WlanCloseHandle(client_handle, None)

    def scan_once(self) -> List[Dict[str, Any]]:
        """Performs a single scan using the chosen Wi-Fi adapter, parses output, and evaluates networks."""
        target = self.selected_interface or "ALL"

        # 1. Trigger fresh scan
        self.trigger_active_scan(target)
        # Short settle delay for Windows driver
        time.sleep(0.4)

        # 2. Query BSSID list silently without popping up console window
        args = ["wlan", "show", "networks"]
        if target != "ALL":
            args.append(f"interface={target}")
        args.append("mode=bssid")

        raw_output = self._run_netsh_silent(args, timeout=5)

        # If chosen interface was unplugged mid-session, refresh and fall back to ALL
        if target != "ALL" and "no such wireless interface" in raw_output.lower():
            self.refresh_interfaces(notify=True)
            if self.selected_interface == "ALL":
                self.trigger_active_scan("ALL")
                time.sleep(0.4)
                raw_output = self._run_netsh_silent(["wlan", "show", "networks", "mode=bssid"], timeout=5)

        networks = self._parse_netsh_output(raw_output)

        # 3. Calculate BSSID clusters (grouping APs by first 5 MAC octets)
        cluster_counts: Dict[str, int] = {}
        for net in networks:
            prefix = net["bssid"][:14].upper()
            cluster_counts[prefix] = cluster_counts.get(prefix, 0) + 1

        # 4. Score and enrich each network
        evaluated_networks: List[Dict[str, Any]] = []
        starlinks_found: List[Dict[str, Any]] = []

        # Current location (instant from cache or background fetcher)
        lat, lon, loc_source = self.location_service.get_current_location()

        for net in networks:
            prefix = net["bssid"][:14].upper()
            cluster_size = cluster_counts.get(prefix, 1)

            breakdown = self.scorer.evaluate(
                bssid=net["bssid"],
                ssid=net["ssid"],
                channel=net["channel"],
                radio_type=net["radio_type"],
                cluster_size=cluster_size
            )

            dist_info = self.distance_estimator.estimate_distance(
                rssi_dbm=net["signal_dbm"],
                channel=net["channel"],
                env=Environment.INDOOR_NORMAL
            )

            is_starlink = breakdown.confidence in ["VERY_HIGH", "HIGH", "MEDIUM"]
            is_pinned = self.db.is_pinned(net["bssid"])

            enriched = {
                **net,
                "score": breakdown.total,
                "confidence": breakdown.confidence,
                "factors": breakdown.factors,
                "distance_meters": dist_info.estimated_meters,
                "distance_min": dist_info.min_meters,
                "distance_max": dist_info.max_meters,
                "signal_quality": dist_info.signal_quality.label,
                "signal_color": dist_info.signal_quality.color,
                "is_starlink": is_starlink,
                "is_pinned": is_pinned,
                "latitude": lat,
                "longitude": lon,
                "location_source": loc_source
            }
            evaluated_networks.append(enriched)

            if is_starlink:
                starlinks_found.append(enriched)
                # Auto-save to database with valid coordinates!
                self.db.save_starlink(
                    bssid=enriched["bssid"],
                    ssid=enriched["ssid"],
                    score=enriched["score"],
                    confidence=enriched["confidence"],
                    signal_dbm=enriched["signal_dbm"],
                    channel=enriched["channel"],
                    frequency=enriched["band"],
                    radio_type=enriched["radio_type"],
                    latitude=lat,
                    longitude=lon,
                    location_source=loc_source
                )

        # Sort: Highest score first, then strongest signal
        evaluated_networks.sort(key=lambda x: (x["score"], x["signal_dbm"]), reverse=True)

        self.scan_count += 1

        if self.on_results:
            self.on_results(evaluated_networks)

        for sl in starlinks_found:
            if self.on_starlink_detected:
                self.on_starlink_detected(sl)

        return evaluated_networks

    def start_continuous_scan(self):
        if self.is_scanning:
            return
        self.is_scanning = True
        self._stop_event.clear()
        self._thread = threading.Thread(target=self._scan_loop, daemon=True)
        self._thread.start()

    def stop_scan(self):
        self.is_scanning = False
        self._stop_event.set()

    def _scan_loop(self):
        while not self._stop_event.is_set():
            try:
                self.scan_once()
            except Exception as e:
                print(f"[Scanner Error] {e}")

            # Wait for next interval
            self._stop_event.wait(self.scan_interval)

    def _parse_netsh_output(self, output: str) -> List[Dict[str, Any]]:
        networks = []
        current_interface = ""
        current_net = None
        current_bssid = None

        for line in output.splitlines():
            line = line.strip()
            if not line:
                continue

            iface_match = re.match(r"^Interface\s+name\s*:\s*(.*)$", line)
            if iface_match:
                current_interface = iface_match.group(1).strip()
                current_net = None
                current_bssid = None
                continue

            ssid_match = re.match(r"^SSID\s+\d+\s*:\s*(.*)$", line)
            if ssid_match:
                raw_ssid = ssid_match.group(1).strip()
                current_net = {
                    "interface": current_interface,
                    "ssid": raw_ssid if raw_ssid else "[Hidden]",
                    "auth": "Unknown",
                    "encryption": "Unknown",
                    "bssids": []
                }
                networks.append(current_net)
                current_bssid = None
                continue

            if current_net is None:
                continue

            if line.startswith("Authentication"):
                current_net["auth"] = line.split(":", 1)[1].strip()
            elif line.startswith("Encryption"):
                current_net["encryption"] = line.split(":", 1)[1].strip()

            bssid_match = re.match(r"^BSSID\s+\d+\s*:\s*([0-9a-fA-F:-]{17})", line)
            if bssid_match:
                current_bssid = {
                    "bssid": bssid_match.group(1).upper().replace("-", ":"),
                    "signal_percent": 0,
                    "signal_dbm": -100,
                    "radio_type": "802.11",
                    "band": "2.4 GHz",
                    "channel": 1
                }
                current_net["bssids"].append(current_bssid)
                continue

            if current_bssid is not None:
                if line.startswith("Signal"):
                    sig_str = line.split(":", 1)[1].strip().replace("%", "")
                    try:
                        pct = int(sig_str)
                        current_bssid["signal_percent"] = pct
                        current_bssid["signal_dbm"] = round((pct / 2.0) - 100)
                    except ValueError:
                        pass
                elif line.startswith("Radio type"):
                    current_bssid["radio_type"] = line.split(":", 1)[1].strip()
                elif line.startswith("Band"):
                    current_bssid["band"] = line.split(":", 1)[1].strip()
                elif line.startswith("Channel"):
                    try:
                        current_bssid["channel"] = int(line.split(":", 1)[1].strip())
                    except ValueError:
                        pass

        # Flatten BSSIDs and deduplicate across multiple interfaces (keep strongest reception)
        by_bssid: Dict[str, Dict[str, Any]] = {}
        for n in networks:
            iface = n.get("interface", "")
            for b in n["bssids"]:
                bssid = b["bssid"]
                item = {
                    "ssid": n["ssid"],
                    "bssid": bssid,
                    "signal_percent": b["signal_percent"],
                    "signal_dbm": b["signal_dbm"],
                    "radio_type": b["radio_type"],
                    "band": b["band"],
                    "channel": b["channel"],
                    "auth": n["auth"],
                    "encryption": n["encryption"],
                    "interface": iface,
                    "interfaces_seen": [iface] if iface else []
                }
                if bssid not in by_bssid:
                    by_bssid[bssid] = item
                else:
                    existing = by_bssid[bssid]
                    if iface and iface not in existing["interfaces_seen"]:
                        existing["interfaces_seen"].append(iface)
                    # Preserve resolved SSID if one interface reported Hidden
                    best_ssid = existing["ssid"]
                    if best_ssid == "[Hidden]" and item["ssid"] != "[Hidden]":
                        best_ssid = item["ssid"]
                    if item["signal_percent"] > existing["signal_percent"]:
                        item["interfaces_seen"] = existing["interfaces_seen"]
                        item["ssid"] = best_ssid
                        by_bssid[bssid] = item
                    else:
                        existing["ssid"] = best_ssid
        return list(by_bssid.values())
