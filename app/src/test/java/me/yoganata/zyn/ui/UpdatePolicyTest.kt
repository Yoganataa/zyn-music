package me.yoganata.zyn.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun shouldCheck_whenNeverChecked() {
        assertTrue(UpdatePolicy.shouldCheck(lastCheckAt = 0L, now = 1_000L))
    }

    @Test
    fun shouldCheck_afterOneDay() {
        assertTrue(UpdatePolicy.shouldCheck(lastCheckAt = 1_000L, now = 1_000L + day))
    }

    @Test
    fun shouldCheck_beforeOneDay() {
        assertFalse(UpdatePolicy.shouldCheck(lastCheckAt = 1_000L, now = 1_000L + day - 1L))
    }

    @Test
    fun shouldCheck_whenClockMovedBackwards() {
        assertTrue(UpdatePolicy.shouldCheck(lastCheckAt = 5_000L, now = 1_000L))
    }
}
