package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.content.SharedPreferences

class WrapperConfig(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("spidey_wos_wrapper_prefs", Context.MODE_PRIVATE)

    var disc1Path: String
        get() = prefs.getString("disc1_path", "") ?: ""
        set(value) = prefs.edit().putString("disc1_path", value).apply()

    // Kept as empty compatibility property so existing callers compile cleanly
    var disc2Path: String
        get() = ""
        set(_) {}

    var arabicEnabled: Boolean
        get() = prefs.getBoolean("arabic_enabled", true)
        set(value) = prefs.edit().putBoolean("arabic_enabled", value).apply()

    var dynamicHudEnabled: Boolean
        get() = prefs.getBoolean("dynamic_hud_enabled", true)
        set(value) = prefs.edit().putBoolean("dynamic_hud_enabled", value).apply()

    var showFps: Boolean
        get() = prefs.getBoolean("show_fps", false)
        set(value) = prefs.edit().putBoolean("show_fps", value).apply()

    var showPerfStats: Boolean
        get() = prefs.getBoolean("show_perf_stats", false)
        set(value) = prefs.edit().putBoolean("show_perf_stats", value).apply()

    var videoBackend: String
        get() = prefs.getString("video_backend", "OpenGL") ?: "OpenGL"
        set(value) = prefs.edit().putString("video_backend", value).apply()

    var internalResolution: Int
        get() = prefs.getInt("internal_resolution", 1)
        set(value) = prefs.edit().putInt("internal_resolution", value).apply()

    var fpsLimit: String
        get() = prefs.getString("fps_limit", "60 FPS") ?: "60 FPS"
        set(value) = prefs.edit().putString("fps_limit", value).apply()

    var aspectRatio: String
        get() = prefs.getString("aspect_ratio", "16:9") ?: "16:9"
        set(value) = prefs.edit().putString("aspect_ratio", value).apply()

    // R3SE52 (Spider-Man: Web of Shadows USA) MEM1 addresses (3-mode Dynamic HUD)
    var addrInGame: Int
        get() = prefs.getInt("addr_in_game", 0x807922cc.toInt())
        set(value) = prefs.edit().putInt("addr_in_game", value).apply()

    var addrCombatState: Int
        get() = prefs.getInt("addr_combat_state", 0)
        set(value) = prefs.edit().putInt("addr_combat_state", value).apply()

    var addrMenuState: Int
        get() = prefs.getInt("addr_menu_state", 0x807920fc.toInt())
        set(value) = prefs.edit().putInt("addr_menu_state", value).apply()

    var addrCutsceneState: Int
        get() = prefs.getInt("addr_cutscene_state", 0x80792e8c.toInt())
        set(value) = prefs.edit().putInt("addr_cutscene_state", value).apply()

    var addrSuitState: Int
        get() = prefs.getInt("addr_suit_state", 0)
        set(value) = prefs.edit().putInt("addr_suit_state", value).apply()
}
