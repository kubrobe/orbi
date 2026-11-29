package com.kubrobe.orbi.domain

/** Decides when Orbi must ask for the fingerprint again. Pure logic so it can be unit-tested. */
object LockPolicy {
    /**
     * @param unlockedThisProcess false right after a cold start: then the lock always asks.
     * @param backgroundSinceElapsed SystemClock.elapsedRealtime() when Orbi left the screen, or null.
     * @param nowElapsed SystemClock.elapsedRealtime() now. elapsedRealtime can't be changed by
     *   moving the phone's clock, so nobody can skip the lock by changing the time.
     * @param timeoutSec 0 = lock every time Orbi comes back.
     */
    fun shouldLock(
        enabled: Boolean,
        unlockedThisProcess: Boolean,
        backgroundSinceElapsed: Long?,
        nowElapsed: Long,
        timeoutSec: Int,
    ): Boolean {
        if (!enabled) return false
        if (!unlockedThisProcess) return true
        val since = backgroundSinceElapsed ?: return false // never left the screen
        val away = nowElapsed - since
        if (away < 0) return true // clock went backwards: be safe
        return away >= timeoutSec * 1_000L
    }
}
