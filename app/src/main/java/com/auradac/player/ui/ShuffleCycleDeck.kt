package com.auradac.player.ui

import kotlin.random.Random

/**
 * True Fisher-Yates no-repeat shuffle deck with back-navigation history.
 *
 * Guarantees:
 * - Every unique track in the queue plays EXACTLY ONCE per cycle before any track can repeat.
 * - When a cycle completes and starts a new cycle, the first track is never the song that just finished.
 * - Pressing Previous walks backward through the actual shuffled songs heard.
 */
class ShuffleCycleDeck(private val random: Random = Random.Default) {
    private val remainingIds = ArrayDeque<Long>()
    private val historyIds = ArrayDeque<Long>()
    private var lastQueueSignature: Set<Long> = emptySet()

    fun reset(queueIds: List<Long>, currentId: Long?) {
        remainingIds.clear()
        historyIds.clear()
        val unique = queueIds.distinct()
        lastQueueSignature = unique.toSet()
        refillBag(unique, excludeId = currentId)
    }

    fun onTrackPlayed(trackId: Long, queueIds: List<Long>) {
        syncQueue(queueIds, currentId = trackId)
        remainingIds.remove(trackId)
        if (historyIds.lastOrNull() != trackId) {
            historyIds.addLast(trackId)
            while (historyIds.size > 200) {
                historyIds.removeFirst()
            }
        }
    }

    fun nextTrackId(
        queueIds: List<Long>,
        currentId: Long?,
        allowWrapCycle: Boolean
    ): Long? {
        val unique = queueIds.distinct()
        if (unique.isEmpty()) return null
        if (unique.size == 1) return if (allowWrapCycle) unique.first() else null

        syncQueue(unique, currentId = currentId)

        // Drop any stale IDs or current song from head of bag
        while (remainingIds.isNotEmpty()) {
            val candidate = remainingIds.removeFirst()
            if (candidate != currentId && candidate in lastQueueSignature) {
                return candidate
            }
        }

        // Cycle completed! Only wrap if allowed (Repeat ALL or explicit user Next tap)
        if (!allowWrapCycle) return null
        refillBag(unique, excludeId = currentId)
        return remainingIds.removeFirstOrNull()
    }

    fun prevTrackId(queueIds: List<Long>, currentId: Long?): Long? {
        val valid = queueIds.toSet()
        if (valid.isEmpty()) return null

        // Pop current track off top of history if present
        while (historyIds.isNotEmpty() && (historyIds.last() == currentId || historyIds.last() !in valid)) {
            historyIds.removeLast()
        }
        val prev = historyIds.removeLastOrNull() ?: return null
        // Put current back at front of remaining so pressing Next goes forward again cleanly
        if (currentId != null && currentId in valid && currentId != prev) {
            remainingIds.remove(currentId)
            remainingIds.addFirst(currentId)
        }
        return prev
    }

    private fun syncQueue(uniqueIds: List<Long>, currentId: Long?) {
        val newSet = uniqueIds.toSet()
        if (newSet == lastQueueSignature) return
        val removed = lastQueueSignature - newSet
        val added = newSet - lastQueueSignature
        if (removed.isNotEmpty()) {
            remainingIds.removeAll(removed)
            historyIds.removeAll(removed)
        }
        if (added.isNotEmpty()) {
            val shuffledNew = added.filter { it != currentId }.shuffled(random)
            shuffledNew.forEach { remainingIds.addLast(it) }
            // Keep remaining bag well-mixed after additions
            val mixed = remainingIds.toMutableList().apply { shuffle(random) }
            remainingIds.clear()
            mixed.forEach { remainingIds.addLast(it) }
        }
        lastQueueSignature = newSet
    }

    private fun refillBag(uniqueIds: List<Long>, excludeId: Long?) {
        val pool = uniqueIds.filter { it != excludeId }.toMutableList()
        if (pool.isEmpty() && excludeId != null && uniqueIds.contains(excludeId)) {
            return
        }
        pool.shuffle(random)
        remainingIds.clear()
        pool.forEach { remainingIds.addLast(it) }
    }
}
