package com.neversink.impermanence.domain.audio

import com.neversink.impermanence.model.Bell
import kotlinx.serialization.Serializable

/** Remaining strikes after an event's first strike. Times are elapsed realtime within one boot. */
@Serializable
data class PendingChimes(val boot: Int, val strikes: List<Strike> = emptyList()) {
    @Serializable
    data class Strike(val id: String, val at: Long, val soundId: Int) {
        val sequence: String get() = id.substringBeforeLast('/')
    }

    fun enqueue(id: String, bell: Bell, now: Long): PendingChimes {
        val tail = (1 until bell.numRings).map { Strike("$id/$it", now + it * SPACING, bell.soundId) }
        return copy(strikes = (strikes + tail).sortedBy { it.at })
    }

    /** Both the handler and the backup alarm drain this same queue, never independent copies. */
    fun drain(now: Long): Pair<List<Strike>, PendingChimes> {
        val due = strikes.takeWhile { it.at <= now }
        // After a long suspension don't play a burst of missed strikes.
        return due.filter { now - it.at < SPACING } to copy(strikes = strikes.drop(due.size))
    }

    companion object {
        const val SPACING = 3_000L
    }
}
