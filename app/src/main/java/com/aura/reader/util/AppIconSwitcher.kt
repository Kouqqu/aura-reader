package com.aura.reader.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color

enum class AppLauncherIcon(
    val id: String,
    val aliasSuffix: String?,
    val swatchColor: Color,
    val labelRu: String,
    val labelEn: String
) {
    DEFAULT("DEFAULT", null, Color(0xFF4F46E5), "Стандартная", "Default"),
    INDIGO("INDIGO", ".IconIndigo", Color(0xFF3F51B5), "Индиго", "Indigo"),
    EMERALD("EMERALD", ".IconEmerald", Color(0xFF059669), "Изумруд", "Emerald"),
    ROSE("ROSE", ".IconRose", Color(0xFFE11D48), "Роза", "Rose"),
    AMBER("AMBER", ".IconAmber", Color(0xFFD97706), "Янтарь", "Amber");

    companion object {
        fun fromId(id: String): AppLauncherIcon =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT

        fun matchForColorPreset(preset: String): AppLauncherIcon = when (preset.uppercase()) {
            "GREEN", "EMERALD", "FOREST", "TEAL", "MINT" -> EMERALD
            "PINK", "ROSE", "CRIMSON", "RED", "CORAL" -> ROSE
            "ORANGE", "AMBER", "GOLD", "YELLOW", "SEPIA" -> AMBER
            "INDIGO", "BLUE", "OCEAN", "PURPLE", "VIOLET" -> INDIGO
            else -> DEFAULT
        }
    }
}

object AppIconSwitcher {
    private const val MAIN_ACTIVITY_CLASS = "com.aura.reader.MainActivity"

    fun currentIcon(context: Context): AppLauncherIcon {
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in AppLauncherIcon.entries) {
            val suffix = icon.aliasSuffix ?: continue
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, "com.aura.reader$suffix"))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon
            }
        }
        return AppLauncherIcon.DEFAULT
    }

    fun applyIcon(context: Context, target: AppLauncherIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        val mainComponent = ComponentName(pkg, MAIN_ACTIVITY_CLASS)
        val enableMain = target == AppLauncherIcon.DEFAULT

        // Enable target component first so the launcher always sees at least one active icon
        if (enableMain) {
            try {
                pm.setComponentEnabledSetting(
                    mainComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            } catch (_: Exception) {}
        } else {
            val targetAlias = ComponentName(pkg, "com.aura.reader${target.aliasSuffix}")
            try {
                pm.setComponentEnabledSetting(
                    targetAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            } catch (_: Exception) {}
        }

        // Disable all other launcher components
        for (icon in AppLauncherIcon.entries) {
            if (icon == target) continue
            val comp = if (icon.aliasSuffix == null) {
                mainComponent
            } else {
                ComponentName(pkg, "com.aura.reader${icon.aliasSuffix}")
            }
            val desired = if (icon.aliasSuffix == null && enableMain) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            try {
                pm.setComponentEnabledSetting(comp, desired, PackageManager.DONT_KILL_APP)
            } catch (_: Exception) {}
        }
    }
}
