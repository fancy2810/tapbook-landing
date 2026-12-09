package com.tapbook.app.ui.ads

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Hook for a future AdMob banner. Keep [ENABLED] false until an AdMob App ID
 * and Banner ad unit are wired. Manual [com.tapbook.app.ui.sponsor.SponsorCarousel]
 * stays visible independently so both can stack when AdMob is turned on.
 */
object AdMobBannerHook {
    const val ENABLED = false
}

@Composable
fun AdMobBannerSlot(modifier: Modifier = Modifier) {
    if (!AdMobBannerHook.ENABLED) return
    Box(modifier = modifier.fillMaxWidth())
}
