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

    private val stickDef = R.drawable.gcwii_joystick_range
    private val stickPrs = R.drawable.gcwii_joystick_pressed

    val catalog: List<CatalogEntry> = listOf(
        CatalogEntry(ControlKind.MAIN_STICK, "Nunchuk Stick (Move)", "", 0.28f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.CAMERA_DPAD, "Wiimote D-Pad (Camera/Menu)", "CAM", 0.24f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.JUMP_A, "A - Jump / Boost", "JUMP", 0.14f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.ATTACK_B, "B - Melee Attack", "ATK", 0.15f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.WEB_SWING, "Swing Down - Web-Swing", "SWING", 0.16f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.WEB_STRIKE, "Swing Left - Web-Strike", "STRIKE", 0.15f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.SHAKE_X, "Shake - Break Grab", "SHAKE", 0.13f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.WEB_SHOOT_Z, "Z - Web-Shoot / Grab", "WEB", 0.13f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.WALL_CRAWL_C, "C - Wall Crawl / Sprint", "WALL", 0.13f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.LOCK_ON, "Nunchuk Down - Lock-On", "LOCK", 0.12f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.SUIT_SWAP, "Nunchuk Left - Suit Swap", "SUIT", 0.12f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.PLUS_PAUSE, "+ Pause / Map", "+", 0.09f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.MINUS_SENSE, "- Spider-Sense", "-", 0.09f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.BTN_1, "1 - Start / Confirm", "1", 0.09f, 1f, stickDef, stickPrs),
        CatalogEntry(ControlKind.BTN_2, "2 - Extra", "2", 0.09f, 1f, stickDef, stickPrs)
    )

    fun entryFor(kind: ControlKind): CatalogEntry =
        catalog.first { it.kind == kind }

    fun defaultLayoutForMode(mode: WrapperDynamicHudController.HudMode): List<ControlPlacement> {
        return when (mode) {
            WrapperDynamicHudController.HudMode.FREE_ROAM -> listOf(
                ControlPlacement(ControlKind.MAIN_STICK, 0.14f, 0.72f, 0.28f),
                ControlPlacement(ControlKind.CAMERA_DPAD, 0.14f, 0.34f, 0.22f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.36f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.64f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.BTN_1, 0.45f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.BTN_2, 0.55f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.WEB_SWING, 0.86f, 0.68f, 0.17f),
                ControlPlacement(ControlKind.JUMP_A, 0.73f, 0.78f, 0.14f),
                ControlPlacement(ControlKind.WALL_CRAWL_C, 0.88f, 0.45f, 0.13f),
                ControlPlacement(ControlKind.SUIT_SWAP, 0.76f, 0.56f, 0.12f)
            )
            WrapperDynamicHudController.HudMode.COMBAT,
            WrapperDynamicHudController.HudMode.STATIC -> listOf(
                ControlPlacement(ControlKind.MAIN_STICK, 0.14f, 0.72f, 0.28f),
                ControlPlacement(ControlKind.CAMERA_DPAD, 0.14f, 0.34f, 0.22f),
                ControlPlacement(ControlKind.LOCK_ON, 0.26f, 0.50f, 0.12f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.36f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.64f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.BTN_1, 0.45f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.BTN_2, 0.55f, 0.12f, 0.09f),
                ControlPlacement(ControlKind.ATTACK_B, 0.87f, 0.70f, 0.16f),
                ControlPlacement(ControlKind.JUMP_A, 0.74f, 0.80f, 0.14f),
                ControlPlacement(ControlKind.WEB_STRIKE, 0.74f, 0.58f, 0.15f),
                ControlPlacement(ControlKind.WEB_SHOOT_Z, 0.88f, 0.48f, 0.13f),
                ControlPlacement(ControlKind.WEB_SWING, 0.63f, 0.70f, 0.13f),
                ControlPlacement(ControlKind.WALL_CRAWL_C, 0.75f, 0.38f, 0.12f),
                ControlPlacement(ControlKind.SUIT_SWAP, 0.89f, 0.28f, 0.12f),
                ControlPlacement(ControlKind.SHAKE_X, 0.62f, 0.45f, 0.12f)
            )
            WrapperDynamicHudController.HudMode.MENU -> listOf(
                ControlPlacement(ControlKind.MAIN_STICK, 0.15f, 0.72f, 0.26f),
                ControlPlacement(ControlKind.CAMERA_DPAD, 0.15f, 0.35f, 0.24f),
                ControlPlacement(ControlKind.JUMP_A, 0.85f, 0.72f, 0.15f),
                ControlPlacement(ControlKind.ATTACK_B, 0.72f, 0.78f, 0.14f),
                ControlPlacement(ControlKind.WEB_SHOOT_Z, 0.86f, 0.50f, 0.13f),
                ControlPlacement(ControlKind.WALL_CRAWL_C, 0.73f, 0.54f, 0.13f),
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.64f, 0.12f, 0.10f),
                ControlPlacement(ControlKind.MINUS_SENSE, 0.36f, 0.12f, 0.10f)
            )
            WrapperDynamicHudController.HudMode.CUTSCENE -> listOf(
                ControlPlacement(ControlKind.PLUS_PAUSE, 0.90f, 0.12f, 0.10f)
            )
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("spidey_hud_layouts", Context.MODE_PRIVATE)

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
