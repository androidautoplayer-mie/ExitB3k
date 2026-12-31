package by.bmk.link

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AaWatchdogPolicyTest {
    @Test
    fun `still picture with a replying phone is not restarted`() {
        assertFalse(AaWatchdogPolicy.shouldRestart(60_000, 10_000, 2_000))
    }

    @Test
    fun `no picture and silent phone is restarted`() {
        assertTrue(AaWatchdogPolicy.shouldRestart(20_000, 10_000, 20_000))
    }

    @Test
    fun `fresh picture is never restarted`() {
        assertFalse(AaWatchdogPolicy.shouldRestart(1_000, 10_000, 60_000))
    }
}
