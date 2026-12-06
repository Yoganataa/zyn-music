package me.yoganata.zyn.ui

/** Pure policy for the silent update check. */
object UpdatePolicy {
    /** One silent check per day is enough; the manual button bypasses this. */
    const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    fun shouldCheck(lastCheckAt: Long, now: Long): Boolean =
        lastCheckAt <= 0L || now < lastCheckAt || now - lastCheckAt >= CHECK_INTERVAL_MS
}
