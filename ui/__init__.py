# UI Module for Starlink Scanner
from typing import List, Dict, Any, Tuple

ALL_ADAPTERS_LABEL = "All Wi-Fi Adapters (Combined)"


def build_adapter_menu_mapping(
    interfaces: List[Dict[str, Any]]
) -> Tuple[List[str], Dict[str, str], Dict[str, str]]:
    """Build OptionMenu labels and bidirectional maps between labels and adapter names."""
    labels = [ALL_ADAPTERS_LABEL]
    label_to_name = {ALL_ADAPTERS_LABEL: "ALL"}
    name_to_label = {"ALL": ALL_ADAPTERS_LABEL}

    for iface in interfaces:
        name = iface.get("name", "Unknown")
        desc = iface.get("description", "")
        if len(desc) > 36:
            desc = desc[:33] + "..."
        status = " [Connected]" if iface.get("is_connected") else ""
        label = f"{name} — {desc}{status}" if desc else f"{name}{status}"
        if label in label_to_name:
            mac = iface.get("mac", "")
            label = f"{label} ({mac})" if mac else f"{label} #{len(labels)}"
        labels.append(label)
        label_to_name[label] = name
        name_to_label[name] = label

    return labels, label_to_name, name_to_label
