package me.yoganata.zyn.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {

    private val gib = 1024L * 1024L * 1024L

    @Test
    fun `classify maps marketed ram sizes to tiers`() {
        assertEquals(DeviceTier.LOW, DeviceProfile.classify(2L * gib, lowRamDevice = false))
        assertEquals(DeviceTier.LOW, DeviceProfile.classify(3L * gib, lowRamDevice = false))
        assertEquals(DeviceTier.MID, DeviceProfile.classify(4L * gib, lowRamDevice = false))
        assertEquals(DeviceTier.MID, DeviceProfile.classify(6L * gib, lowRamDevice = false))
        assertEquals(DeviceTier.HIGH, DeviceProfile.classify(8L * gib, lowRamDevice = false))
        assertEquals(DeviceTier.FLAGSHIP, DeviceProfile.classify(12L * gib, lowRamDevice = false))
    }

    @Test
    fun `android low ram flag forces the low tier`() {
        assertEquals(DeviceTier.LOW, DeviceProfile.classify(8L * gib, lowRamDevice = true))
    }

    @Test
    fun `unknown ram is treated as low`() {
        assertEquals(DeviceTier.LOW, DeviceProfile.classify(0L, lowRamDevice = false))
    }

    @Test
    fun `tier presets scale cache and seed budgets`() {
        val low = profile(DeviceTier.LOW)
        val mid = profile(DeviceTier.MID)
        val high = profile(DeviceTier.HIGH)
        val flagship = profile(DeviceTier.FLAGSHIP)

        assertTrue(low.liteByDefault)
        assertEquals(3, low.personalSeedLimit)
        assertEquals(4, mid.personalSeedLimit)
        assertEquals(6, high.personalSeedLimit)
        assertEquals(6, flagship.personalSeedLimit)
        assertEquals(CoverQuality.MEDIUM, low.defaultCoverQuality)
        assertEquals(CoverQuality.HIGH, high.defaultCoverQuality)
        assertTrue(flagship.imageMemoryCacheBytes > high.imageMemoryCacheBytes)
        assertTrue(high.navShadowDp > mid.navShadowDp)
    }

    private fun profile(tier: DeviceTier) = DeviceProfile(
        tier = tier,
        totalRamBytes = gib,
        cores = 8,
        model = "Test",
        lowRamDevice = tier == DeviceTier.LOW
    )
}
