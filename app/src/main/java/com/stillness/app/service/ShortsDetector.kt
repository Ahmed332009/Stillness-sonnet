package com.stillness.app.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * EXPERIMENTAL / FRAGILE.
 *
 * Tries to tell whether a Shorts / Reels feed is currently on screen, using only
 *  1. well-known view-id fragments (found via findAccessibilityNodeInfosByViewId), and
 *  2. a *selected* bottom-tab labelled "Shorts" / "Reels" (found via findAccessibilityNodeInfosByText).
 *
 * These ids/labels are internal implementation details of third-party apps. They change
 * whenever YouTube/Instagram/Facebook ship a UI update, and they differ per app version,
 * region and A/B test. When they break, detection silently stops working (no block happens).
 * Whole-app blocking is the reliable default. To repair detection, dump the node tree
 * (e.g. with `uiautomator dump` or Android Studio's Layout Inspector) while on a Shorts/Reels
 * screen and update the signatures below.
 */
object ShortsDetector {

    private class Signature(
        val viewIds: List<String>,
        val selectedTabLabels: List<String>,
        /** TikTok-style apps: the entire app is the feed. */
        val wholeAppIsFeed: Boolean = false,
    )

    private val signatures: Map<String, Signature> = mapOf(
        "com.google.android.youtube" to Signature(
            viewIds = listOf("reel_recycler", "reel_player_page_container", "reel_watch_player", "shorts_container"),
            selectedTabLabels = listOf("Shorts"),
        ),
        "com.instagram.android" to Signature(
            viewIds = listOf("clips_viewer_view_pager", "root_clips_layout", "clips_viewer_clips_tab"),
            selectedTabLabels = listOf("Reels"),
        ),
        "com.facebook.katana" to Signature(
            viewIds = listOf("reels_viewer_root", "reel_viewer_container"),
            selectedTabLabels = listOf("Reels"),
        ),
        "com.zhiliaoapp.musically" to Signature(emptyList(), emptyList(), wholeAppIsFeed = true),
        "com.ss.android.ugc.trill" to Signature(emptyList(), emptyList(), wholeAppIsFeed = true),
    )

    fun supports(packageName: String): Boolean = signatures.containsKey(packageName)

    fun isFeedVisible(packageName: String, root: AccessibilityNodeInfo): Boolean {
        val sig = signatures[packageName] ?: return false
        if (sig.wholeAppIsFeed) return true

        for (id in sig.viewIds) {
            val hits = root.findAccessibilityNodeInfosByViewId("$packageName:id/$id")
            if (!hits.isNullOrEmpty()) return true
        }
        for (label in sig.selectedTabLabels) {
            val hits = root.findAccessibilityNodeInfosByText(label) ?: continue
            if (hits.any { it.isSelected || it.parent?.isSelected == true }) return true
        }
        return false
    }
}
