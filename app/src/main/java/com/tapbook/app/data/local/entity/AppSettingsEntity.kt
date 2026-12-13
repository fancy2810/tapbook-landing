package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tapbook.app.sms.TrackedChannels

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = ROW_ID,
    val appMode: String = AppMode.TAXI.name,
    val countryCode: String = "ET",
    val languageCode: String = "en",
    val currency: String = "ETB",
    val onboardingComplete: Boolean = false,
    val smsPermissionExplained: Boolean = false,
    val activePlanId: String? = null,
    val planExpiresAt: Long? = null,
    /** Comma-separated [com.tapbook.app.sms.PaymentChannel] ids. Empty = track nothing. */
    val trackedChannelIds: String = "",
    val deviceRole: String = DeviceRole.OWNER.name,
    val workspaceId: String? = null,
    val joinCode: String? = null,
    val staffName: String? = null,
    /** Unused plan overpayment kept for the next qualifying renewal (ቀሪ ባላንስ). */
    val creditBalance: Double = 0.0,
    val refundRequested: Boolean = false,
    val lastOverpayment: Double = 0.0,
    /** Epoch millis of first owner registration; 0 = not started. Never moved later. */
    val trialStartedAt: Long = 0L,
    /** Comma-separated `channelId:lastDigits` keys. Empty = all accounts on tracked channels. */
    val trackedAccountKeys: String = "",
    val deviceId: String = "",
    val businessName: String = "",
    val businessAddress: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    /** [AccountType] name. Pre-v13 installs migrate as CORPORATE so existing join codes keep working. */
    val accountType: String = AccountType.CORPORATE.name
) {
    companion object {
        const val ROW_ID = 1
    }

    val mode: AppMode
        get() = runCatching { AppMode.valueOf(appMode) }.getOrDefault(AppMode.TAXI)

    val role: DeviceRole
        get() = runCatching { DeviceRole.valueOf(deviceRole) }.getOrDefault(DeviceRole.OWNER)

    val isStaff: Boolean get() = role == DeviceRole.STAFF
    val isOwner: Boolean get() = role == DeviceRole.OWNER

    val account: AccountType get() = AccountType.from(accountType)

    /** Personal Owners never mint/publish a join code or cloud workspace. */
    val isPersonalAccount: Boolean get() = account == AccountType.PERSONAL

    /** True when this Owner may hold a join code and publish to a Supabase workspace. */
    val canShareWorkspace: Boolean get() = isOwner && !isPersonalAccount

    fun trackedIds(): Set<String> = TrackedChannels.decode(trackedChannelIds)

    fun tracks(channelId: String): Boolean = TrackedChannels.allows(trackedChannelIds, channelId)

    fun tracksAccount(channelId: String, suffix: String?, body: String? = null): Boolean =
        tracks(channelId) &&
            com.tapbook.app.sms.AccountDigits.allows(trackedAccountKeys, channelId, suffix, body)
}
