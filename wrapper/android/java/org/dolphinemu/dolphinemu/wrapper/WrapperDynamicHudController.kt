package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.os.SystemClock
import org.dolphinemu.dolphinemu.NativeLibrary

/**
 * Controls 3-mode Dynamic HUD for Spider-Man: Web of Shadows (Wii - R3SE52)
 * using MEM1 RAM addresses: Gameplay (COMBAT), Menus (MENU), and Cutscene (CUTSCENE).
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

        if (config.addrInGame == 0) {
            currentMode = HudMode.COMBAT
            return true
        }

        val inGame = NativeLibrary.readGameMemoryU32(config.addrInGame) != 0
        if (!inGame) {
            currentMode = HudMode.MENU
            return true
        }

        if (config.addrMenuState != 0 && NativeLibrary.readGameMemoryU32(config.addrMenuState) != 0) {
            currentMode = HudMode.MENU
            return true
        }

        if (config.addrCutsceneState != 0 && NativeLibrary.readGameMemoryU32(config.addrCutsceneState) != 0) {
            currentMode = HudMode.CUTSCENE
            return true
        }

        currentMode = HudMode.COMBAT
        return true
    }

    fun isControlVisible(context: Context, controlId: Int): Boolean {
        return WrapperConfig(context).dynamicHudEnabled.not() || currentMode != HudMode.CUTSCENE
    }
}
