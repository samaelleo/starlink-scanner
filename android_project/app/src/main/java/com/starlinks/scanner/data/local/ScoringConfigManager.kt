package com.starlinks.scanner.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScoringConfig(
    val weights: ScoringWeights = ScoringWeights(),
    val minScore: Int = DEFAULT_MIN_SCORE
) {
    val maxPossibleScore: Int
        get() = weights.ouiMatch +
            weights.vendorIE +
            weights.htVht +
            weights.he +
            weights.hidden +
            weights.starlinkChannel +
            weights.cluster

    companion object {
        const val DEFAULT_MIN_SCORE = 40
    }
}

object ScoringConfigManager {

    private const val PREFS_NAME = "starlink_scoring_prefs"
    private const val KEY_OUI = "weight_oui"
    private const val KEY_VENDOR_IE = "weight_vendor_ie"
    private const val KEY_HT_VHT = "weight_ht_vht"
    private const val KEY_HE = "weight_he"
    private const val KEY_HIDDEN = "weight_hidden"
    private const val KEY_CHANNEL = "weight_channel"
    private const val KEY_CLUSTER = "weight_cluster"
    private const val KEY_CLUSTER_MIN = "weight_cluster_min"
    private const val KEY_MIN_SCORE = "min_starlink_score"

    private var initialized = false

    private val _config = MutableStateFlow(ScoringConfig())
    val config: StateFlow<ScoringConfig> = _config.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = ScoringWeights()
        val loadedWeights = ScoringWeights(
            ouiMatch = prefs.getInt(KEY_OUI, defaults.ouiMatch),
            vendorIE = prefs.getInt(KEY_VENDOR_IE, defaults.vendorIE),
            htVht = prefs.getInt(KEY_HT_VHT, defaults.htVht),
            he = prefs.getInt(KEY_HE, defaults.he),
            hidden = prefs.getInt(KEY_HIDDEN, defaults.hidden),
            starlinkChannel = prefs.getInt(KEY_CHANNEL, defaults.starlinkChannel),
            cluster = prefs.getInt(KEY_CLUSTER, defaults.cluster),
            clusterSizeMin = prefs.getInt(KEY_CLUSTER_MIN, defaults.clusterSizeMin)
        )
        val loadedMin = prefs.getInt(KEY_MIN_SCORE, ScoringConfig.DEFAULT_MIN_SCORE)
        _config.value = ScoringConfig(weights = loadedWeights, minScore = loadedMin)
        initialized = true
    }

    fun updateConfig(context: Context, newConfig: ScoringConfig) {
        _config.value = newConfig
        val w = newConfig.weights
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_OUI, w.ouiMatch)
            .putInt(KEY_VENDOR_IE, w.vendorIE)
            .putInt(KEY_HT_VHT, w.htVht)
            .putInt(KEY_HE, w.he)
            .putInt(KEY_HIDDEN, w.hidden)
            .putInt(KEY_CHANNEL, w.starlinkChannel)
            .putInt(KEY_CLUSTER, w.cluster)
            .putInt(KEY_CLUSTER_MIN, w.clusterSizeMin)
            .putInt(KEY_MIN_SCORE, newConfig.minScore)
            .apply()
    }

    fun resetDefaults(context: Context) {
        updateConfig(context, ScoringConfig())
    }
}
