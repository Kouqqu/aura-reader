package com.aura.reader.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Hardware processor tier inferred from `/sys/devices/system/cpu/cpuN/cpufreq/cpuinfo_max_freq`
 * and ARMv8.2 feature flags in `/proc/cpuinfo` (`atomics`, `asimdhp`), inspired by Mornye's
 * RuntimeProfile so budget phones with 8 GB RAM are not misclassified as flagships.
 */
enum class PhoneChip {
    SLOW,
    ORDINARY,
    FAST;

    companion object {
        fun fromSpecs(coreMaxKHz: List<Int?>, hasModernArmv82: Boolean?): PhoneChip {
            if (hasModernArmv82 == false) return SLOW
            val known = coreMaxKHz.filterNotNull()
            val top = known.maxOrNull() ?: 0
            if (top >= 2_720_000) return if (hasModernArmv82 == true) FAST else ORDINARY
            if (known.isEmpty() || known.size < coreMaxKHz.size) return ORDINARY
            if (top < 2_300_000) return SLOW
            // 2+6 budget cluster reaching ~2.4 GHz
            val topCount = known.count { it == top }
            val distinctClusters = known.toSet().size
            if (topCount == 2 && distinctClusters == 2 && top < 2_450_000) return SLOW
            return ORDINARY
        }

        fun parseModernArmv82(cpuInfo: String?): Boolean? {
            if (cpuInfo.isNullOrBlank()) return null
            val match = Regex("""^Features\s*:(.*)$""", RegexOption.MULTILINE).find(cpuInfo)
                ?: return null
            val features = match.groupValues[1].trim().split(Regex("""\s+""")).toSet()
            if ("asimd" !in features) return null
            return "atomics" in features || "asimdhp" in features
        }
    }
}

/**
 * Decorative animation budget for Expressive Material & Liquid Glass effects.
 * Core layout and reading remain completely unaffected regardless of tier.
 */
enum class DeviceMotionTier {
    LOW,
    MID,
    HIGH,
    FLAGSHIP;

    fun atLeast(minimum: DeviceMotionTier): Boolean = ordinal >= minimum.ordinal

    companion object {
        fun resolve(
            lowRamDevice: Boolean,
            ramMiB: Int,
            processors: Int,
            sdkInt: Int,
            chip: PhoneChip = PhoneChip.ORDINARY
        ): DeviceMotionTier {
            if (lowRamDevice || (ramMiB in 1..3072) || processors <= 4) {
                return LOW
            }
            val enoughRam = if (chip == PhoneChip.FAST) 5000 else 6000
            if (chip == PhoneChip.SLOW || ramMiB < enoughRam || processors < 6 || sdkInt < 29) {
                return MID
            }
            if (ramMiB >= 10000 && processors >= 8 && sdkInt >= 33) return FLAGSHIP
            return HIGH
        }

        fun detect(context: Context): DeviceMotionTier {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            val ramMiB = if (am != null) {
                am.getMemoryInfo(memInfo)
                (memInfo.totalMem / (1024L * 1024L)).toInt()
            } else {
                0
            }
            val lowRam = am?.isLowRamDevice == true
            val processors = Runtime.getRuntime().availableProcessors()
            val coreCount = max(8, processors)
            val coreFreqs = (0 until coreCount).map { idx ->
                runCatching {
                    File("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_max_freq")
                        .takeIf { it.exists() }
                        ?.readText()
                        ?.trim()
                        ?.toIntOrNull()
                }.getOrNull()
            }
            val cpuInfo = runCatching {
                File("/proc/cpuinfo").takeIf { it.exists() }?.readText()
            }.getOrNull()
            val chip = PhoneChip.fromSpecs(
                coreMaxKHz = coreFreqs,
                hasModernArmv82 = PhoneChip.parseModernArmv82(cpuInfo)
            )
            return resolve(
                lowRamDevice = lowRam,
                ramMiB = ramMiB,
                processors = processors,
                sdkInt = Build.VERSION.SDK_INT,
                chip = chip
            )
        }
    }
}

val LocalDeviceMotionTier = compositionLocalOf { DeviceMotionTier.HIGH }

@Composable
fun rememberDeviceMotionTier(): DeviceMotionTier {
    val context = LocalContext.current
    var tier by remember { mutableStateOf(DeviceMotionTier.HIGH) }
    LaunchedEffect(context) {
        tier = withContext(Dispatchers.IO) {
            runCatching { DeviceMotionTier.detect(context.applicationContext) }
                .getOrDefault(DeviceMotionTier.HIGH)
        }
    }
    return tier
}
