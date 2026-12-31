package by.bmk.link

/**
 * AA only sends video when the picture changes, so "no new frame" alone does not
 * mean the session is broken. Restart only if the phone has stopped answering too.
 */
object AaWatchdogPolicy {
    const val PHONE_SILENT_MS = 15_000L

    fun shouldRestart(videoStaleMs: Long, stallThresholdMs: Long, msSincePingReply: Long): Boolean =
        videoStaleMs > stallThresholdMs && msSincePingReply > PHONE_SILENT_MS
}
