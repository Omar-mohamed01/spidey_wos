package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.os.SystemClock
import org.dolphinemu.dolphinemu.NativeLibrary

/**
 * Controls 3-mode Dynamic HUD for Spider-Man: Web of Shadows (Wii - R3SE52)
 * using persistent MEM1 RAM addresses: Gameplay (COMBAT), Menus (MENU), and Cutscene (CUTSCENE).
 */
object WrapperDynamicHudController {
    enum class HudMode {
        STATIC,
        FREE_ROAM,
        COMBAT,
        MENU,
        CUTSCENE
    }

    private const val POLL_INTERVAL_MS = 80L
    private const val STABLE_SAMPLES_REQUIRED = 2

    @Volatile
    private var lastPollTimeMs = 0L

    @Volatile
    private var pendingMode: HudMode = HudMode.COMBAT

    @Volatile
    private var pendingCount: Int = 0

    @Volatile
    var currentMode: HudMode = HudMode.COMBAT
        private set

    @Volatile
    var suitIsBlack: Boolean = false
        private set

    fun tick(context: Context): Boolean {
        val config = WrapperConfig(context)
        if (!config.dynamicHudEnabled) {
            currentMode = HudMode.STATIC
            pendingMode = HudMode.STATIC
            pendingCount = 0
            return false
        }

        val now = SystemClock.uptimeMillis()
        if (now - lastPollTimeMs < POLL_INTERVAL_MS) {
            return true
        }
        lastPollTimeMs = now

        if (!NativeLibrary.IsRunningAndUnpaused()) {
            return true
        }

        val detectedMode = detectMode(config)
        if (detectedMode == currentMode) {
            pendingMode = currentMode
            pendingCount = 0
        } else if (detectedMode == pendingMode) {
            pendingCount++
            if (pendingCount >= STABLE_SAMPLES_REQUIRED) {
                currentMode = detectedMode
                pendingCount = 0
            }
        } else {
            pendingMode = detectedMode
            pendingCount = 1
        }
        return true
    }

    private fun detectMode(config: WrapperConfig): HudMode {
        if (config.addrCutsceneState != 0 && NativeLibrary.readGameMemoryU32(config.addrCutsceneState) != 0) {
            return HudMode.CUTSCENE
        }

        if (config.addrInGame == 0) {
            return HudMode.COMBAT
        }

        val inGame = NativeLibrary.readGameMemoryU32(config.addrInGame) != 0
        if (!inGame) {
            return HudMode.MENU
        }

        if (config.addrMenuState != 0 && NativeLibrary.readGameMemoryU32(config.addrMenuState) != 0) {
            return HudMode.MENU
        }

        return HudMode.COMBAT
    }

    fun isControlVisible(context: Context, controlId: Int): Boolean {
        return WrapperConfig(context).dynamicHudEnabled.not() || currentMode != HudMode.CUTSCENE
    }
}
