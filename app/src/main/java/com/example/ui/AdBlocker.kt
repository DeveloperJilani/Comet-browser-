package com.example.ui

import android.net.Uri

object AdBlocker {
    // List of common ad, tracker, and telemetry domain signatures
    private val AD_SIGNATURES = listOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adnxs.com",
        "taboola.com",
        "outbrain.com",
        "adcolony.com",
        "applovin.com",
        "flurry.com",
        "mixpanel.com",
        "crashlytics.com",
        "scorecardresearch.com",
        "adservice.google",
        "amazon-adsystem",
        "quantserve.com",
        "popads.net",
        "popcash.net",
        "ad-delivery",
        "analytics.",
        "telemetry.",
        "trackers."
    )

    /**
     * Determines if a request URL belongs to an advertiser or tracker.
     */
    fun isAdRequest(url: String): Boolean {
        return try {
            val host = Uri.parse(url).host?.lowercase() ?: return false
            AD_SIGNATURES.any { signature -> host.contains(signature) }
        } catch (e: Exception) {
            false
        }
    }
}
