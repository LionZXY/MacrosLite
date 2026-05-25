package uk.kulikov.macroslite.domain

import kotlin.random.Random

fun interface IdGen {
    fun next(): String
}

object Uuid4Gen : IdGen {
    private val hex = "0123456789abcdef"
    override fun next(): String {
        val bytes = ByteArray(16).also { Random.nextBytes(it) }
        // Set version (4) and variant (10xx) bits
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val sb = StringBuilder(36)
        for (i in 0 until 16) {
            val b = bytes[i].toInt() and 0xFF
            sb.append(hex[b ushr 4]).append(hex[b and 0x0F])
            if (i == 3 || i == 5 || i == 7 || i == 9) sb.append('-')
        }
        return sb.toString()
    }
}
