package uk.kulikov.macroslite.domain

import kotlinx.datetime.Clock as KxClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun interface NowMillis {
    fun now(): Long
}

object SystemClockMillis : NowMillis {
    override fun now(): Long = KxClock.System.now().toEpochMilliseconds()
}

fun today(zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    KxClock.System.now().toLocalDateTime(zone).date
