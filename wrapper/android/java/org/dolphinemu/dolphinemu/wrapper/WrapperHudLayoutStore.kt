package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import org.dolphinemu.dolphinemu.R
import org.json.JSONArray
import org.json.JSONObject

object WrapperHudLayoutStore {
    enum class ControlKind {
        MAIN_STICK, CAMERA_DPAD,
        JUMP_A, ATTACK_B,
        WEB_SWING, WEB_STRIKE, SHAKE_X,
        WEB_SHOOT_Z, WALL_CRAWL_C,
        LOCK_ON, SUIT_SWAP,
        PLUS_PAUSE, MINUS_SENSE, BTN_1, BTN_2
    }

    data class CatalogEntry(
        val kind: ControlKind,
        val label: String,
        val shortText: String,
        val defaultSizeH: Float,
        val aspect: Float,
        val defRes: Int,
        val prsRes: Int
    )

    data class ControlPlacement(
        val kind: ControlKind,
        var cxRatio: Float,
        var cyRatio: Float,
        var sizeH: Float
    )

    val catalog: List<CatalogEntry> = listOf(
        CatalogEntry(ControlKind.MAIN_STICK, "Nunchuk Stick (Move)", "", 0.30f, 1f,
            R.drawable.spidey_main_stick_range_red_normal, R.drawable.spidey_main_stick_range_red_pressed),
        CatalogEntry(ControlKind.CAMERA_DPAD, "Menu D-Pad", "DPAD", 0.24f, 1f,
            R.drawable.spidey_camera_dpad_red_normal, R.drawable.spidey_camera_dpad_red_pressed),
        CatalogEntry(ControlKind.JUMP_A, "A - Jump / Boost", "JUMP", 0.15f, 1f,
            R.drawable.spidey_jump_a_red_normal, R.drawable.spidey_jump_a_red_pressed),
        CatalogEntry(ControlKind.ATTACK_B, "B - Melee Attack", "ATTACK", 0.17f, 1f,
            R.drawable.spidey_attack_b_red_normal, R.drawable.spidey_attack_b_red_pressed),
        CatalogEntry(ControlKind.WEB_SWING, "Swing Down - Web-Swing", "SWING", 0.15f, 1f,
            R.drawable.spidey_web_swing_red_normal, R.drawable.spidey_web_swing_red_pressed),
        CatalogEntry(ControlKind.WEB_STRIKE, "Swing Left - Web-Strike", "STRIKE", 0.14f, 1f,
            R.drawable.spidey_web_strike_red_normal, R.drawable.spidey_web_strike_red_pressed),
        CatalogEntry(ControlKind.SHAKE_X, "Shake - Break Grab", "SHAKE", 0.12f, 1f,
            R.drawable.spidey_shake_x_red_normal, R.drawable.spidey_shake_x_red_pressed),
        CatalogEntry(ControlKind.WEB_SHOOT_Z, "Z - Web-Shoot / Grab", "WEB", 0.13f, 1f,
            R.drawable.spidey_web_shoot_z_red_normal, R.drawable.spidey_web_shoot_z_red_pressed),
        CatalogEntry(ControlKind.WALL_CRAWL_C, "C - Wall Crawl / Sprint", "WALL", 0.12f, 1f,
            R.drawable.spidey_wall_crawl_c_red_normal, R.drawable.spidey_wall_crawl_c_red_pressed),
        CatalogEntry(ControlKind.LOCK_ON, "Nunchuk Down - Lock-On", "LOCK", 0.13f, 1f,
            R.drawable.spidey_lock_on_red_normal, R.drawable.spidey_lock_on_red_pressed),
        CatalogEntry(ControlKind.SUIT_SWAP, "Nunchuk Left - Suit Swap", "SUIT", 0.12f, 1f,
            R.drawable.spidey_suit_swap_red_normal, R.drawable.spidey_suit_swap_red_pressed),
        CatalogEntry(ControlKind.PLUS_PAUSE, "+ Pause / Map", "PAUSE", 0.11f, 1f,
            R.drawable.spidey_plus_pause_red_normal, R.drawable.spidey_plus_pause_red_pressed),
        CatalogEntry(ControlKind.MINUS_SENSE, "- Spider-Sense", "SENSE", 0.11f, 1f,
            R.drawable.spidey_minus_sense_red_normal, R.drawable.spidey_minus_sense_red_pressed),
        CatalogEntry(ControlKind.BTN_1, "1 - Start / Confirm", "1", 0.11f, 1f,
            R.drawable.spidey_btn_1_red_normal, R.drawable.spidey_btn_1_red_pressed),
        CatalogEntry(ControlKind.BTN_2, "2 - Extra", "2", 0.11f, 1f,
            R.drawable.spidey_btn_2_red_normal, R.drawable.spidey_btn_2_red_pressed)
    )

    fun entryFor(kind: ControlKind): CatalogEntry =
        catalog.first { it.kind == kind }

    fun defaultLayoutForMode(mode: WrapperDynamicHudController.HudMode): List<ControlPlacement> {
        return when (mode) {
            WrapperDynamicHudController.HudMode.FREE_ROAM -> listOf(
                ControlPlacement(ControlKind.MAIN_STICK, 0.16f, 0.72f, 0.30f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.08f, 0.12f, 0.11f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.17f, 0.12f, 0.11f),
                ControlPlacement(ControlKind.WEB_SWING, 0.86f, 0.70f, 0.17f),
                ControlPlacement(ControlKind.JUMP_A, 0.73f, 0.78f, 0.15f),
                ControlPlacement(ControlKind.WALL_CRAWL_C, 0.88f, 0.46f, 0.13f),
                ControlPlacement(ControlKind.SUIT_SWAP, 0.76f, 0.56f, 0.12f)
            )
            WrapperDynamicHudController.HudMode.COMBAT,
            WrapperDynamicHudController.HudMode.STATIC -> listOf(
                ControlPlacement(ControlKind.MAIN_STICK, 0.16f, 0.72f, 0.30f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.08f, 0.12f, 0.11f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.17f, 0.12f, 0.11f),
                ControlPlacement(ControlKind.ATTACK_B, 0.89f, 0.72f, 0.17f),
                ControlPlacement(ControlKind.JUMP_A, 0.89f, 0.49f, 0.14f),
                ControlPlacement(ControlKind.WEB_SHOOT_Z, 0.89f, 0.28f, 0.13f),
                ControlPlacement(ControlKind.WEB_SWING, 0.75f, 0.78f, 0.15f),
                ControlPlacement(ControlKind.WEB_STRIKE, 0.75f, 0.57f, 0.14f),
                ControlPlacement(ControlKind.SUIT_SWAP, 0.77f, 0.36f, 0.12f),
                ControlPlacement(ControlKind.WALL_CRAWL_C, 0.61f, 0.80f, 0.12f),
                ControlPlacement(ControlKind.LOCK_ON, 0.63f, 0.60f, 0.13f),
                ControlPlacement(ControlKind.SHAKE_X, 0.64f, 0.40f, 0.12f)
            )
            WrapperDynamicHudController.HudMode.MENU -> listOf(
                ControlPlacement(ControlKind.CAMERA_DPAD, 0.15f, 0.74f, 0.26f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.10f, 0.15f, 0.11f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.90f, 0.15f, 0.11f),
                ControlPlacement(ControlKind.JUMP_A, 0.88f, 0.75f, 0.16f),
                ControlPlacement(ControlKind.ATTACK_B, 0.74f, 0.80f, 0.14f),
                ControlPlacement(ControlKind.BTN_1, 0.88f, 0.52f, 0.12f),
                ControlPlacement(ControlKind.BTN_2, 0.75f, 0.56f, 0.12f)
            )
            WrapperDynamicHudController.HudMode.CUTSCENE -> listOf(
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.90f, 0.12f, 0.11f)
            )
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("spidey_hud_layouts_v2", Context.MODE_PRIVATE)

    fun getModeLayout(context: Context, mode: WrapperDynamicHudController.HudMode): MutableList<ControlPlacement> {
        val raw = prefs(context).getString("layout_${mode.name}", null)
        if (raw.isNullOrBlank()) return defaultLayoutForMode(mode).toMutableList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<ControlPlacement>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val kind = ControlKind.valueOf(obj.getString("kind"))
                list.add(
                    ControlPlacement(
                        kind,
                        obj.getDouble("cx").toFloat(),
                        obj.getDouble("cy").toFloat(),
                        obj.getDouble("sizeH").toFloat()
                    )
                )
            }
            list
        }.getOrElse { defaultLayoutForMode(mode).toMutableList() }
    }

    fun saveModeLayout(context: Context, mode: WrapperDynamicHudController.HudMode, items: List<ControlPlacement>) {
        val arr = JSONArray()
        for (p in items) {
            arr.put(JSONObject().apply {
                put("kind", p.kind.name)
                put("cx", p.cxRatio.toDouble())
                put("cy", p.cyRatio.toDouble())
                put("sizeH", p.sizeH.toDouble())
            })
        }
        prefs(context).edit().putString("layout_${mode.name}", arr.toString()).apply()
    }

    fun resetModeLayout(context: Context, mode: WrapperDynamicHudController.HudMode) {
        prefs(context).edit().remove("layout_${mode.name}").apply()
    }

    fun exportAllLayoutsJson(context: Context): String {
        val root = JSONObject()
        for (m in WrapperDynamicHudController.HudMode.values()) {
            val arr = JSONArray()
            for (p in getModeLayout(context, m)) {
                arr.put(JSONObject().apply {
                    put("kind", p.kind.name)
                    put("cx", p.cxRatio.toDouble())
                    put("cy", p.cyRatio.toDouble())
                    put("sizeH", p.sizeH.toDouble())
                })
            }
            root.put(m.name, arr)
        }
        return root.toString(2)
    }

    fun importAllLayoutsJson(context: Context, jsonStr: String): Boolean {
        return runCatching {
            val root = JSONObject(jsonStr)
            for (m in WrapperDynamicHudController.HudMode.values()) {
                if (!root.has(m.name)) continue
                val arr = root.getJSONArray(m.name)
                val list = mutableListOf<ControlPlacement>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        ControlPlacement(
                            ControlKind.valueOf(obj.getString("kind")),
                            obj.getDouble("cx").toFloat(),
                            obj.getDouble("cy").toFloat(),
                            obj.getDouble("sizeH").toFloat()
                        )
                    )
                }
                saveModeLayout(context, m, list)
            }
            true
        }.getOrDefault(false)
    }
}
