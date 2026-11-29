package com.kubrobe.orbi.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPolicyTest {
    private fun lock(enabled: Boolean = true, unlocked: Boolean = true, since: Long? = 1_000L, now: Long, timeout: Int) =
        LockPolicy.shouldLock(enabled, unlocked, since, now, timeout)

    @Test fun disabledNeverLocks() {
        assertFalse(lock(enabled = false, unlocked = false, since = null, now = 0, timeout = 0))
    }

    @Test fun coldStartAlwaysLocks() {
        assertTrue(lock(unlocked = false, since = null, now = 5_000, timeout = 300))
    }

    @Test fun immediatelyLocksOnAnyReturn() {
        assertTrue(lock(now = 1_000, timeout = 0))
    }

    @Test fun shortTripStaysUnlocked() {
        assertFalse(lock(now = 1_000 + 29_999, timeout = 30))
    }

    @Test fun locksExactlyAtTimeout() {
        assertTrue(lock(now = 1_000 + 30_000, timeout = 30))
        assertTrue(lock(now = 1_000 + 300_001, timeout = 300))
    }

    @Test fun neverLeftScreenStaysUnlocked() {
        assertFalse(lock(since = null, now = 99_999_999, timeout = 0))
    }

    @Test fun clockGoingBackwardsLocks() {
        assertTrue(lock(since = 10_000, now = 5_000, timeout = 300))
    }
}
