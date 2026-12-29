package com.aura.reader.ui.components

import com.aura.reader.data.model.Book
import com.aura.reader.data.model.BookFormat
import com.aura.reader.util.AppLauncherIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MornyeExpressiveMotionTest {

    @Test
    fun phoneChip_classifiesFlagshipAndBudgetCorrectly() {
        val flagshipCpu = "Features\t: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics fphp asimdhp"
        assertEquals(true, PhoneChip.parseModernArmv82(flagshipCpu))
        assertEquals(
            PhoneChip.FAST,
            PhoneChip.fromSpecs(listOf(3_200_000, 2_800_000, 2_000_000), hasModernArmv82 = true)
        )
        // Budget 2+6 cluster at 2.4 GHz should not be treated as flagship
        assertEquals(
            PhoneChip.SLOW,
            PhoneChip.fromSpecs(
                listOf(2_400_000, 2_400_000, 1_800_000, 1_800_000, 1_800_000, 1_800_000, 1_800_000, 1_800_000),
                hasModernArmv82 = true
            )
        )
        assertEquals(
            PhoneChip.SLOW,
            PhoneChip.fromSpecs(listOf(2_800_000), hasModernArmv82 = false)
        )
    }

    @Test
    fun deviceMotionTier_resolvesHardwareBudgets() {
        assertEquals(
            DeviceMotionTier.LOW,
            DeviceMotionTier.resolve(lowRamDevice = true, ramMiB = 4096, processors = 8, sdkInt = 34)
        )
        assertEquals(
            DeviceMotionTier.MID,
            DeviceMotionTier.resolve(lowRamDevice = false, ramMiB = 8192, processors = 8, sdkInt = 34, chip = PhoneChip.SLOW)
        )
        assertEquals(
            DeviceMotionTier.FLAGSHIP,
            DeviceMotionTier.resolve(lowRamDevice = false, ramMiB = 12288, processors = 8, sdkInt = 34, chip = PhoneChip.FAST)
        )
        assertTrue(DeviceMotionTier.HIGH.atLeast(DeviceMotionTier.MID))
        assertFalse(DeviceMotionTier.LOW.atLeast(DeviceMotionTier.MID))
    }

    @Test
    fun rollingDirection_detectsIncreaseAndDecrease() {
        assertEquals(1, rollingDirection("42%", "45%"))
        assertEquals(-1, rollingDirection("45%", "40%"))
        assertEquals(1, rollingDirection("abc", "def"))
    }

    @Test
    fun sleepFlower_mapsAnglesAndLastMinuteFade() {
        // Center tap turns off
        assertEquals(0, sleepFlowerMinutesForTouch(dx = 5f, dy = 5f, radius = 100f, currentMinutes = 30))
        // 3 o'clock inner ring = 15 minutes
        assertEquals(15, sleepFlowerMinutesForTouch(dx = 60f, dy = 0f, radius = 100f, currentMinutes = 0))
        // 6 o'clock inner ring = 30 minutes
        assertEquals(30, sleepFlowerMinutesForTouch(dx = 0f, dy = 60f, radius = 100f, currentMinutes = 0))
        // Outer ring 3 o'clock = 75 minutes
        assertEquals(75, sleepFlowerMinutesForTouch(dx = 92f, dy = 0f, radius = 100f, currentMinutes = 60))

        // Fade multiplier
        assertEquals(1f, sleepFadeVolumeMultiplier(60), 0.001f)
        assertEquals(0.25f, sleepFadeVolumeMultiplier(30), 0.001f)
        assertEquals(0f, sleepFadeVolumeMultiplier(0), 0.001f)
    }

    @Test
    fun dockSnowBrush_reducesAndClampsSnow() {
        val after = brushSnowAmount(1f, 70f)
        assertEquals(0.5f, after, 0.01f)
        assertEquals(0f, brushSnowAmount(after, 200f), 0.001f)

        val drift = SnowDriftModel(stepPx = 3f, deepestPx = 7f, cornerRadiusPx = 30f, widthPx = 240f)
        drift.fillNatural(density = 1f)
        assertFalse(drift.isEmpty)
        // Corner ends taper to 0 while center has snow
        assertEquals(0f, drift.depths.first(), 0.01f)
        assertTrue(drift.depths[drift.length / 2] > 2f)
        // Local sweep clears center without wiping distant edges
        assertTrue(drift.sweep(atX = 120f, reachPx = 30f))
        assertEquals(0f, drift.depths[drift.length / 2], 0.01f)
        assertTrue(drift.depths[drift.length / 4] > 1f)
    }

    @Test
    fun collectionPocket_prioritizesActiveBookCover() {
        val b1 = Book(id = "1", title = "A", author = "X", uriString = "file:///a", format = BookFormat.EPUB, coverBase64 = "c1", collections = listOf("Sci-Fi"))
        val b2 = Book(id = "2", title = "B", author = "Y", uriString = "file:///b", format = BookFormat.EPUB, coverBase64 = "c2", collections = listOf("Sci-Fi"))
        val b3 = Book(id = "3", title = "C", author = "Z", uriString = "file:///c", format = BookFormat.EPUB, coverBase64 = "c3", collections = listOf("Sci-Fi"))
        val b4 = Book(id = "4", title = "D", author = "W", uriString = "file:///d", format = BookFormat.EPUB, coverBase64 = "c4", collections = listOf("Sci-Fi"))
        val covers = pocketPreviewCovers("Sci-Fi", listOf(b1, b2, b3, b4), activeBook = b4, maxCovers = 3)
        assertEquals(listOf("c4", "c1", "c2"), covers)
    }

    @Test
    fun appLauncherIcon_matchesColorPresets() {
        assertEquals(AppLauncherIcon.EMERALD, AppLauncherIcon.matchForColorPreset("GREEN"))
        assertEquals(AppLauncherIcon.ROSE, AppLauncherIcon.matchForColorPreset("PINK"))
        assertEquals(AppLauncherIcon.AMBER, AppLauncherIcon.matchForColorPreset("ORANGE"))
        assertEquals(AppLauncherIcon.INDIGO, AppLauncherIcon.matchForColorPreset("INDIGO"))
    }

    @Test
    fun mornyeTouchScale_scalesLargerForChipsAndSubtlerForWideRows() {
        val chipScale = mornyeTouchScale(widthDp = 100f, heightDp = 40f)
        val tileScale = mornyeTouchScale(widthDp = 180f, heightDp = 220f)
        val rowScale = mornyeTouchScale(widthDp = 360f, heightDp = 88f)
        assertTrue(chipScale < tileScale)
        assertTrue(tileScale < rowScale)
        assertTrue(chipScale in 0.90f..0.95f)
        assertTrue(rowScale in 0.95f..0.99f)
    }

    @Test
    fun connectedRowShape_assignsOuterAndInnerCorners() {
        val first = connectedRowShape(index = 0, count = 3)
        val middle = connectedRowShape(index = 1, count = 3)
        val last = connectedRowShape(index = 2, count = 3)
        assertEquals(first.topStart, last.bottomStart)
        assertEquals(middle.topStart, middle.bottomStart)
        assertTrue(first.topStart != middle.topStart)
    }
}
