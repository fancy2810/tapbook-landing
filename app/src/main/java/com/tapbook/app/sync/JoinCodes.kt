package com.tapbook.app.sync

import kotlin.random.Random

object JoinCodes {
    private val uuidPattern = Regex(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )
    private val codePattern = Regex("^TB-[A-Z0-9]{4}$")

    fun next(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val body = (1..4).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
        return "TB-$body"
    }

    /**
     * Normalize user/owner join codes so TB–EPN4 / tb epn4 / TB—EPN4 all become TB-EPN4.
     */
    fun normalize(raw: String): String {
        var value = raw.trim().uppercase()
            .replace('\u00A0', ' ')
            .replace(" ", "")
            .replace('\u2010', '-') // hyphen
            .replace('\u2011', '-') // non-breaking hyphen
            .replace('\u2012', '-') // figure dash
            .replace('\u2013', '-') // en dash
            .replace('\u2014', '-') // em dash
            .replace('\u2212', '-') // minus
            .replace('—', '-')
            .replace('–', '-')
            .filter { it.isLetterOrDigit() || it == '-' }
        if (value.startsWith("TB") && !value.startsWith("TB-") && value.length >= 6) {
            value = "TB-" + value.removePrefix("TB")
        }
        return value
    }

    fun isValid(code: String): Boolean = codePattern.matches(normalize(code))

    /** True when [id] is a real Supabase workspace UUID (not pending:CODE). */
    fun isRemoteId(id: String?): Boolean {
        val value = id.orEmpty().trim()
        if (value.isBlank() || value.startsWith("pending:", ignoreCase = true)) return false
        return uuidPattern.matches(value)
    }

    fun codeFromPending(workspaceId: String?, joinCode: String?): String {
        val fromJoin = joinCode?.let { normalize(it) }.orEmpty()
        if (fromJoin.isNotBlank()) return fromJoin
        val pending = workspaceId.orEmpty()
        return if (pending.startsWith("pending:", ignoreCase = true)) {
            normalize(pending.substringAfter(":"))
        } else {
            normalize(pending)
        }
    }
}
