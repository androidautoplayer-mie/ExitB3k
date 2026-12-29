package by.bmk.video

/** Allows a few encoder rebuilds per time window, so a broken codec cannot loop forever. */
class EncoderRecoveryPolicy(private val maxRetries: Int = 3, private val windowMs: Long = 60_000L) {
    private val failures = ArrayDeque<Long>()

    /** Delay before the next rebuild, or null when the budget is used up. */
    @Synchronized
    fun nextDelayMs(nowMs: Long): Long? {
        while (failures.isNotEmpty() && nowMs - failures.first() > windowMs) failures.removeFirst()
        if (failures.size >= maxRetries) return null
        failures.addLast(nowMs)
        return 500L shl (failures.size - 1)
    }
}
