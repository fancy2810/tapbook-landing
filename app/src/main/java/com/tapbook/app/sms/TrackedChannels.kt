package com.tapbook.app.sms

/**
 * User-selected payment rails. Unselected channels are dropped before insert
 * so personal/other-account SMS never touches trips, totals, or PDFs.
 */
object TrackedChannels {

    fun encode(ids: Collection<String>): String =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")

    fun decode(raw: String): Set<String> =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun defaults(isEthiopia: Boolean): String = encode(
        selectable(isEthiopia).map { it.id }
    )

    fun selectable(isEthiopia: Boolean): List<PaymentChannel> =
        if (isEthiopia) PaymentChannel.ethiopianDropdown() else PaymentChannel.internationalOptions()

    fun allows(trackedCsv: String, channelId: String): Boolean {
        val ids = decode(trackedCsv)
        if (channelId in ids) return true
        if (channelId == PaymentChannel.GENERIC_BANK.id || channelId == PaymentChannel.OTHER_ET.id) {
            return PaymentChannel.GENERIC_BANK.id in ids || PaymentChannel.OTHER_ET.id in ids
        }
        return false
    }
}
