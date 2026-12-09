package com.tapbook.app.sponsor

/**
 * Built-in, offline-ready sponsor slides. Shown immediately with no network.
 * When online, active rows from Supabase `sponsors` replace the remote cache;
 * if that cache is empty, these defaults remain.
 */
object SponsorConfig {

    const val CAROUSEL_HEIGHT_DP = 74
    const val AUTO_SLIDE_MS = 4_500L

    val defaults: List<SponsorSlide> = listOf(
        SponsorSlide(
            id = "builtin-1",
            titleEn = "all finishin work",
            titleAm = "all finishin work",
            subtitleEn = "Telegram • @sisaytaye",
            subtitleAm = "Telegram • @sisaytaye",
            ctaLabel = "Open",
            actionUrl = "https://t.me/sisaytaye",
            imageUrl1 = "https://oiebtqpkemgwlxwouutu.supabase.co/storage/v1/object/public/sponsor-images/20260925_102005.jpg",
            imageUrl2 = null,
            bgColorHex = "#0B6E4F",
            sortOrder = 0,
            builtIn = true
        ),
        SponsorSlide(
            id = "builtin-2",
            titleEn = "Call Now ☎️",
            titleAm = "Call Now ☎️",
            subtitleEn = "0921261754",
            subtitleAm = "0921261754",
            ctaLabel = "Call",
            actionUrl = "tel:+251921261754",
            imageUrl1 = "https://oiebtqpkemgwlxwouutu.supabase.co/storage/v1/object/public/sponsor-images/IMG_20261120_094734_089.jpg",
            imageUrl2 = null,
            bgColorHex = "#083F2E",
            sortOrder = 1,
            builtIn = true
        ),
        SponsorSlide(
            id = "builtin-3",
            titleEn = "Interior Design • ኢንተርየር ዲዛይን",
            titleAm = "Interior Design • ኢንተርየር ዲዛይን",
            subtitleEn = "Telegram • @Biniyes",
            subtitleAm = "Telegram • @Biniyes",
            ctaLabel = "Open",
            actionUrl = "https://t.me/Biniyes",
            imageUrl1 = "https://oiebtqpkemgwlxwouutu.supabase.co/storage/v1/object/public/sponsor-images/IMG_20261120_094734_707.jpg",
            imageUrl2 = null,
            bgColorHex = "#0B6E4F",
            sortOrder = 2,
            builtIn = true
        ),
        SponsorSlide(
            id = "builtin-4",
            titleEn = "wpc for you",
            titleAm = "wpc for you",
            subtitleEn = "Telegram • @sisaytaye",
            subtitleAm = "Telegram • @sisaytaye",
            ctaLabel = "Open",
            actionUrl = "https://t.me/sisaytaye",
            imageUrl1 = "https://oiebtqpkemgwlxwouutu.supabase.co/storage/v1/object/public/sponsor-images/IMG_20261120_094753_473.jpg",
            imageUrl2 = null,
            bgColorHex = "#083F2E",
            sortOrder = 3,
            builtIn = true
        )
    )
}

data class SponsorSlide(
    val id: String,
    val titleEn: String,
    val titleAm: String,
    val subtitleEn: String,
    val subtitleAm: String,
    val ctaLabel: String,
    val actionUrl: String,
    val imageUrl1: String,
    val imageUrl2: String?,
    val bgColorHex: String,
    val sortOrder: Int,
    val builtIn: Boolean = false,
    val startsAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val months: Int = 0,
    val sponsorTier: String = SponsorPricing.SponsorTier.STANDARD.id,
    val audienceUsers: Int = 0,
    val priceEtb: Double = 0.0
) {
    fun title(amharic: Boolean): String = if (amharic) titleAm.ifBlank { titleEn } else titleEn
    fun subtitle(amharic: Boolean): String = if (amharic) subtitleAm.ifBlank { subtitleEn } else subtitleEn
    val hasSecondImage: Boolean get() = !imageUrl2.isNullOrBlank()

    fun isLive(now: Long = System.currentTimeMillis()): Boolean =
        SponsorSchedule.isLive(isActive = true, startsAtMs = startsAtMs, endsAtMs = endsAtMs, now = now)
}
