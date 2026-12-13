package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.os.SystemClock
import org.dolphinemu.dolphinemu.NativeLibrary

/**
 * Controls Dynamic HUD modes for Spider-Man: Web of Shadows (Wii - R3SE52)
 * using MEM1 RAM addresses, including Red/Black suit theme tracking.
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

    @Volatile
    private var lastPollTimeMs = 0L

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

        // If RAM addresses are not calibrated yet, keep full action HUD active
        if (config.addrInGame == 0) {
            currentMode = HudMode.COMBAT
            return true
        }

        val inGame = NativeLibrary.readGameMemoryU32(config.addrInGame) != 0
        if (!inGame) {
            currentMode = HudMode.MENU
            return true
        }

        if (config.addrCutsceneState != 0 && NativeLibrary.readGameMemoryU8(config.addrCutsceneState) != 0) {
            currentMode = HudMode.CUTSCENE
            return true
        }

        if (config.addrMenuState != 0 && NativeLibrary.readGameMemoryU8(config.addrMenuState) != 0) {
            currentMode = HudMode.MENU
            return true
        }

        if (config.addrSuitState != 0) {
            suitIsBlack = NativeLibrary.readGameMemoryU8(config.addrSuitState) != 0
        }

        val inCombat = config.addrCombatState == 0 ||
            NativeLibrary.readGameMemoryU8(config.addrCombatState) != 0
        currentMode = if (inCombat) HudMode.COMBAT else HudMode.FREE_ROAM
        return true
    }

    fun isControlVisible(context: Context, controlId: Int): Boolean {
        return WrapperConfig(context).dynamicHudEnabled.not() || currentMode != HudMode.CUTSCENE
    }
}
