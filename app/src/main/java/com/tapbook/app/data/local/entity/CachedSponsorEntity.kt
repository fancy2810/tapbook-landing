package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tapbook.app.sponsor.SponsorPricing
import com.tapbook.app.sponsor.SponsorSchedule
import com.tapbook.app.sponsor.SponsorSlide

@Entity(tableName = "cached_sponsors")
data class CachedSponsorEntity(
    @PrimaryKey val id: String,
    val titleAm: String,
    val titleEn: String,
    val subtitleAm: String,
    val subtitleEn: String,
    val ctaLabel: String,
    val actionUrl: String,
    val imageUrl1: String,
    val imageUrl2: String?,
    val bgColorHex: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val builtIn: Boolean,
    val updatedAt: Long,
    val startsAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val months: Int = 0,
    val sponsorTier: String = SponsorPricing.SponsorTier.STANDARD.id,
    val audienceUsers: Int = 0,
    val priceEtb: Double = 0.0
) {
    fun isLive(now: Long = System.currentTimeMillis()): Boolean =
        SponsorSchedule.isLive(isActive, startsAtMs, endsAtMs, now)

    fun toSlide(): SponsorSlide = SponsorSlide(
        id = id,
        titleEn = titleEn,
        titleAm = titleAm,
        subtitleEn = subtitleEn,
        subtitleAm = subtitleAm,
        ctaLabel = ctaLabel,
        actionUrl = actionUrl,
        imageUrl1 = imageUrl1,
        imageUrl2 = imageUrl2,
        bgColorHex = bgColorHex,
        sortOrder = sortOrder,
        builtIn = builtIn,
        startsAtMs = startsAtMs,
        endsAtMs = endsAtMs,
        months = months,
        sponsorTier = sponsorTier,
        audienceUsers = audienceUsers,
        priceEtb = priceEtb
    )

    companion object {
        fun fromSlide(slide: SponsorSlide, now: Long = System.currentTimeMillis()) = CachedSponsorEntity(
            id = slide.id,
            titleAm = slide.titleAm,
            titleEn = slide.titleEn,
            subtitleAm = slide.subtitleAm,
            subtitleEn = slide.subtitleEn,
            ctaLabel = slide.ctaLabel,
            actionUrl = slide.actionUrl,
            imageUrl1 = slide.imageUrl1,
            imageUrl2 = slide.imageUrl2,
            bgColorHex = slide.bgColorHex,
            sortOrder = slide.sortOrder,
            isActive = true,
            builtIn = slide.builtIn,
            updatedAt = now,
            startsAtMs = slide.startsAtMs,
            endsAtMs = slide.endsAtMs,
            months = slide.months,
            sponsorTier = slide.sponsorTier,
            audienceUsers = slide.audienceUsers,
            priceEtb = slide.priceEtb
        )
    }
}
