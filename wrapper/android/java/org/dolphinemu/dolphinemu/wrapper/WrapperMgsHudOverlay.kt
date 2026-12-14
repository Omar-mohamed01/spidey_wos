package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.features.input.model.InputOverrider
import org.dolphinemu.dolphinemu.features.input.model.InputOverrider.ControlId
import org.dolphinemu.dolphinemu.wrapper.WrapperHudLayoutStore.ControlKind
import kotlin.math.abs
import kotlin.math.hypot

object WrapperMgsHudOverlay {
    private data class DrawableSet(
        val redNormal: Int,
        val redPressed: Int,
        val blackNormal: Int,
        val blackPressed: Int
    ) {
        fun pick(blackSuit: Boolean, pressed: Boolean): Int = when {
            blackSuit && pressed -> blackPressed
            blackSuit -> blackNormal
            pressed -> redPressed
            else -> redNormal
        }
    }

    private data class LiveButton(
        val kind: ControlKind,
        val drawables: DrawableSet,
        val cxRatio: Float,
        val cyRatio: Float,
        val sizeH: Float
    ) {
        val rect = RectF()
        var pointerId: Int = -1
    }

    private data class LiveStick(
        val cxRatio: Float,
        val cyRatio: Float,
        val radiusH: Float
    ) {
        var cx = 0f
        var cy = 0f
        var radius = 0f
        var xVal = 0f
        var yVal = 0f
        var pointerId = -1
    }

    private data class LiveDpad(
        val cxRatio: Float,
        val cyRatio: Float,
        val sizeH: Float
    ) {
        val rect = RectF()
        var pointerId = -1
        var activeDir = ""
    }

    private val stickRangeSet = DrawableSet(
        R.drawable.spidey_main_stick_range_red_normal,
        R.drawable.spidey_main_stick_range_red_pressed,
        R.drawable.spidey_main_stick_range_black_normal,
        R.drawable.spidey_main_stick_range_black_pressed
    )
    private val stickThumbSet = DrawableSet(
        R.drawable.spidey_main_stick_thumb_red_normal,
        R.drawable.spidey_main_stick_thumb_red_pressed,
        R.drawable.spidey_main_stick_thumb_black_normal,
        R.drawable.spidey_main_stick_thumb_black_pressed
    )
    private val dpadSet = DrawableSet(
        R.drawable.spidey_camera_dpad_red_normal,
        R.drawable.spidey_camera_dpad_red_pressed,
        R.drawable.spidey_camera_dpad_black_normal,
        R.drawable.spidey_camera_dpad_black_pressed
    )

    private fun drawablesFor(kind: ControlKind): DrawableSet = when (kind) {
        ControlKind.JUMP_A -> DrawableSet(
            R.drawable.spidey_jump_a_red_normal, R.drawable.spidey_jump_a_red_pressed,
            R.drawable.spidey_jump_a_black_normal, R.drawable.spidey_jump_a_black_pressed
        )
        ControlKind.ATTACK_B -> DrawableSet(
            R.drawable.spidey_attack_b_red_normal, R.drawable.spidey_attack_b_red_pressed,
            R.drawable.spidey_attack_b_black_normal, R.drawable.spidey_attack_b_black_pressed
        )
        ControlKind.WEB_SWING -> DrawableSet(
            R.drawable.spidey_web_swing_red_normal, R.drawable.spidey_web_swing_red_pressed,
            R.drawable.spidey_web_swing_black_normal, R.drawable.spidey_web_swing_black_pressed
        )
        ControlKind.WEB_STRIKE -> DrawableSet(
            R.drawable.spidey_web_strike_red_normal, R.drawable.spidey_web_strike_red_pressed,
            R.drawable.spidey_web_strike_black_normal, R.drawable.spidey_web_strike_black_pressed
        )
        ControlKind.SHAKE_X -> DrawableSet(
            R.drawable.spidey_shake_x_red_normal, R.drawable.spidey_shake_x_red_pressed,
            R.drawable.spidey_shake_x_black_normal, R.drawable.spidey_shake_x_black_pressed
        )
        ControlKind.WEB_SHOOT_Z -> DrawableSet(
            R.drawable.spidey_web_shoot_z_red_normal, R.drawable.spidey_web_shoot_z_red_pressed,
            R.drawable.spidey_web_shoot_z_black_normal, R.drawable.spidey_web_shoot_z_black_pressed
        )
        ControlKind.WALL_CRAWL_C -> DrawableSet(
            R.drawable.spidey_wall_crawl_c_red_normal, R.drawable.spidey_wall_crawl_c_red_pressed,
            R.drawable.spidey_wall_crawl_c_black_normal, R.drawable.spidey_wall_crawl_c_black_pressed
        )
        ControlKind.LOCK_ON -> DrawableSet(
            R.drawable.spidey_lock_on_red_normal, R.drawable.spidey_lock_on_red_pressed,
            R.drawable.spidey_lock_on_black_normal, R.drawable.spidey_lock_on_black_pressed
        )
        ControlKind.SUIT_SWAP -> DrawableSet(
            R.drawable.spidey_suit_swap_red_normal, R.drawable.spidey_suit_swap_red_pressed,
            R.drawable.spidey_suit_swap_black_normal, R.drawable.spidey_suit_swap_black_pressed
        )
        ControlKind.PLUS_PAUSE -> DrawableSet(
            R.drawable.spidey_plus_pause_red_normal, R.drawable.spidey_plus_pause_red_pressed,
            R.drawable.spidey_plus_pause_black_normal, R.drawable.spidey_plus_pause_black_pressed
        )
        ControlKind.MINUS_SENSE -> DrawableSet(
            R.drawable.spidey_minus_sense_red_normal, R.drawable.spidey_minus_sense_red_pressed,
            R.drawable.spidey_minus_sense_black_normal, R.drawable.spidey_minus_sense_black_pressed
        )
        ControlKind.BTN_1 -> DrawableSet(
            R.drawable.spidey_btn_1_red_normal, R.drawable.spidey_btn_1_red_pressed,
            R.drawable.spidey_btn_1_black_normal, R.drawable.spidey_btn_1_black_pressed
        )
        ControlKind.BTN_2 -> DrawableSet(
            R.drawable.spidey_btn_2_red_normal, R.drawable.spidey_btn_2_red_pressed,
            R.drawable.spidey_btn_2_black_normal, R.drawable.spidey_btn_2_black_pressed
        )
        else -> dpadSet
    }

    private val bitmapCache = HashMap<Int, Bitmap>()
    private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private var lastMode: WrapperDynamicHudController.HudMode? = null
    private var activeButtons: List<LiveButton> = emptyList()
    private var activeStick: LiveStick? = null
    private var activeDpad: LiveDpad? = null

    fun invalidateLayout() {
        lastMode = null
        activeButtons = emptyList()
        activeStick = null
        activeDpad = null
    }

    private fun bmp(context: Context, resId: Int): Bitmap {
        return bitmapCache.getOrPut(resId) {
            BitmapFactory.decodeResource(context.resources, resId)
        }
    }

    private fun rebuildFromStore(context: Context, mode: WrapperDynamicHudController.HudMode) {
        val prevButtons = activeButtons.filter { it.pointerId != -1 }
        val prevStick = activeStick
        val prevDpad = activeDpad

        val placements = WrapperHudLayoutStore.getModeLayout(context, mode)
        val btns = mutableListOf<LiveButton>()
        var stick: LiveStick? = null
        var dpad: LiveDpad? = null

        for (p in placements) {
            when (p.kind) {
                ControlKind.MAIN_STICK -> stick = LiveStick(p.cxRatio, p.cyRatio, p.sizeH / 2f)
                ControlKind.CAMERA_DPAD -> dpad = LiveDpad(p.cxRatio, p.cyRatio, p.sizeH)
                else -> btns.add(LiveButton(p.kind, drawablesFor(p.kind), p.cxRatio, p.cyRatio, p.sizeH))
            }
        }

        for (oldBtn in prevButtons) {
            val matched = btns.firstOrNull { it.kind == oldBtn.kind && it.pointerId == -1 }
            if (matched != null) {
                matched.pointerId = oldBtn.pointerId
            } else {
                setButtonState(oldBtn.kind, false)
            }
        }

        if (prevStick != null && prevStick.pointerId != -1) {
            if (stick != null) {
                stick.pointerId = prevStick.pointerId
                stick.xVal = prevStick.xVal
                stick.yVal = prevStick.yVal
            } else {
                InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_X, 0.0)
                InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_Y, 0.0)
            }
        }

        if (prevDpad != null && prevDpad.pointerId != -1) {
            if (dpad != null) {
                dpad.pointerId = prevDpad.pointerId
                dpad.activeDir = prevDpad.activeDir
            } else {
                clearDpad(prevDpad)
            }
        }

        activeButtons = btns
        activeStick = stick
        activeDpad = dpad
    }

    fun onDraw(context: Context, canvas: Canvas, width: Int, height: Int) {
        WrapperDynamicHudController.tick(context)
        val mode = WrapperDynamicHudController.currentMode
        if (mode != lastMode || (activeButtons.isEmpty() && activeStick == null && activeDpad == null)) {
            lastMode = mode
            rebuildFromStore(context, mode)
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val blackSuit = WrapperDynamicHudController.suitIsBlack

        activeStick?.let { st ->
            st.cx = st.cxRatio * w
            st.cy = st.cyRatio * h
            st.radius = st.radiusH * h
            val rangeRect = RectF(st.cx - st.radius, st.cy - st.radius, st.cx + st.radius, st.cy + st.radius)
            canvas.drawBitmap(bmp(context, stickRangeSet.pick(blackSuit, false)), null, rangeRect, imgPaint)
            val thumbR = st.radius * 0.48f
            val tx = st.cx + st.xVal * st.radius * 0.65f
            val ty = st.cy - st.yVal * st.radius * 0.65f
            val thumbRect = RectF(tx - thumbR, ty - thumbR, tx + thumbR, ty + thumbR)
            canvas.drawBitmap(bmp(context, stickThumbSet.pick(blackSuit, st.pointerId != -1)), null, thumbRect, imgPaint)
        }

        activeDpad?.let { dp ->
            val half = (dp.sizeH * h) / 2f
            val cx = dp.cxRatio * w
            val cy = dp.cyRatio * h
            dp.rect.set(cx - half, cy - half, cx + half, cy + half)
            canvas.drawBitmap(bmp(context, dpadSet.pick(blackSuit, dp.pointerId != -1)), null, dp.rect, imgPaint)
        }

        for (btn in activeButtons) {
            val sz = btn.sizeH * h
            val cx = btn.cxRatio * w
            val cy = btn.cyRatio * h
            val r = sz / 2f
            btn.rect.set(cx - r, cy - r, cx + r, cy + r)
            val resId = btn.drawables.pick(blackSuit, btn.pointerId != -1)
            canvas.drawBitmap(bmp(context, resId), null, btn.rect, imgPaint)
        }
    }

    fun onTouch(context: Context, event: MotionEvent, controllerIndex: Int = 0, width: Int = 0, height: Int = 0): Boolean {
        val action = event.actionMasked
        val idx = event.actionIndex
        val pointerId = event.getPointerId(idx)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(idx)
                val y = event.getY(idx)
                activeStick?.let { st ->
                    if (st.pointerId == -1 && hypot(x - st.cx, y - st.cy) <= st.radius * 1.15f) {
                        st.pointerId = pointerId
                        updateStick(st, x, y)
                        return true
                    }
                }
                activeDpad?.let { dp ->
                    if (dp.pointerId == -1 && dp.rect.contains(x, y)) {
                        dp.pointerId = pointerId
                        updateDpad(dp, x, y)
                        return true
                    }
                }
                for (btn in activeButtons.asReversed()) {
                    if (btn.pointerId == -1 && btn.rect.contains(x, y)) {
                        btn.pointerId = pointerId
                        setButtonState(btn.kind, true)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                var handled = false
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    activeStick?.let { st ->
                        if (st.pointerId == pid) {
                            updateStick(st, x, y)
                            handled = true
                        }
                    }
                    activeDpad?.let { dp ->
                        if (dp.pointerId == pid) {
                            updateDpad(dp, x, y)
                            handled = true
                        }
                    }
                }
                if (handled) return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                activeStick?.let { st ->
                    if (st.pointerId == pointerId) {
                        st.pointerId = -1
                        st.xVal = 0f
                        st.yVal = 0f
                        InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_X, 0.0)
                        InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_Y, 0.0)
                        return true
                    }
                }
                activeDpad?.let { dp ->
                    if (dp.pointerId == pointerId) {
                        clearDpad(dp)
                        return true
                    }
                }
                for (btn in activeButtons) {
                    if (btn.pointerId == pointerId) {
                        btn.pointerId = -1
                        setButtonState(btn.kind, false)
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun updateStick(st: LiveStick, x: Float, y: Float) {
        val dx = x - st.cx
        val dy = st.cy - y
        val dist = hypot(dx, dy)
        val clamped = if (dist > st.radius && dist > 0f) st.radius / dist else 1f
        st.xVal = (dx * clamped) / st.radius
        st.yVal = (dy * clamped) / st.radius
        InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_X, st.xVal.toDouble())
        InputOverrider.setControlState(0, ControlId.NUNCHUK_STICK_Y, st.yVal.toDouble())
    }

    private fun updateDpad(dp: LiveDpad, x: Float, y: Float) {
        val dx = x - dp.rect.centerX()
        val dy = y - dp.rect.centerY()
        val dir = if (abs(dx) > abs(dy)) {
            if (dx > 0) "RIGHT" else "LEFT"
        } else {
            if (dy > 0) "DOWN" else "UP"
        }
        if (dir == dp.activeDir) return
        dp.activeDir = dir
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_UP, if (dir == "UP") 1.0 else 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_DOWN, if (dir == "DOWN") 1.0 else 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_LEFT, if (dir == "LEFT") 1.0 else 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_RIGHT, if (dir == "RIGHT") 1.0 else 0.0)
    }

    private fun clearDpad(dp: LiveDpad) {
        dp.pointerId = -1
        dp.activeDir = ""
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_UP, 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_DOWN, 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_LEFT, 0.0)
        InputOverrider.setControlState(0, ControlId.WIIMOTE_DPAD_RIGHT, 0.0)
    }

    private fun setButtonState(kind: ControlKind, pressed: Boolean) {
        val v = if (pressed) 1.0 else 0.0
        if (kind == ControlKind.WEB_SWING) {
            InputOverrider.setControlState(0, ControlId.WIIMOTE_SWING_DOWN, v)
            InputOverrider.setControlState(0, ControlId.WIIMOTE_SWING_FORWARD, if (pressed) 0.7 else 0.0)
            return
        }
        val controlId = when (kind) {
            ControlKind.JUMP_A -> ControlId.WIIMOTE_A_BUTTON
            ControlKind.ATTACK_B -> ControlId.WIIMOTE_B_BUTTON
            ControlKind.WEB_SWING -> ControlId.WIIMOTE_SWING_DOWN
            ControlKind.WEB_STRIKE -> ControlId.WIIMOTE_SWING_LEFT
            ControlKind.SHAKE_X -> ControlId.WIIMOTE_SHAKE_X
            ControlKind.WEB_SHOOT_Z -> ControlId.NUNCHUK_Z_BUTTON
            ControlKind.WALL_CRAWL_C -> ControlId.NUNCHUK_C_BUTTON
            ControlKind.LOCK_ON -> ControlId.NUNCHUK_SWING_DOWN
            ControlKind.SUIT_SWAP -> ControlId.NUNCHUK_SWING_LEFT
            ControlKind.PLUS_PAUSE -> ControlId.WIIMOTE_PLUS_BUTTON
            ControlKind.MINUS_SENSE -> ControlId.WIIMOTE_MINUS_BUTTON
            ControlKind.BTN_1 -> ControlId.WIIMOTE_ONE_BUTTON
            ControlKind.BTN_2 -> ControlId.WIIMOTE_TWO_BUTTON
            else -> return
        }
        InputOverrider.setControlState(0, controlId, v)
    }
}
