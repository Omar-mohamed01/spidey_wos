package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import org.dolphinemu.dolphinemu.R
import org.dolphinemu.dolphinemu.features.input.model.InputOverrider
import org.dolphinemu.dolphinemu.features.input.model.InputOverrider.ControlId
import org.dolphinemu.dolphinemu.wrapper.WrapperHudLayoutStore.ControlKind
import kotlin.math.abs
import kotlin.math.hypot

object WrapperMgsHudOverlay {
    private data class LiveButton(
        val kind: ControlKind,
        val label: String,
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

    private val bitmapCache = HashMap<Int, Bitmap>()
    private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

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
            val entry = WrapperHudLayoutStore.entryFor(p.kind)
            when (p.kind) {
                ControlKind.MAIN_STICK -> stick = LiveStick(p.cxRatio, p.cyRatio, p.sizeH / 2f)
                ControlKind.CAMERA_DPAD -> dpad = LiveDpad(p.cxRatio, p.cyRatio, p.sizeH)
                else -> btns.add(LiveButton(p.kind, entry.shortText, p.cxRatio, p.cyRatio, p.sizeH))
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
            canvas.drawBitmap(bmp(context, R.drawable.gcwii_joystick_range), null, rangeRect, imgPaint)
            val thumbR = st.radius * 0.45f
            val tx = st.cx + st.xVal * st.radius * 0.72f
            val ty = st.cy - st.yVal * st.radius * 0.72f
            val thumbRect = RectF(tx - thumbR, ty - thumbR, tx + thumbR, ty + thumbR)
            val thumbRes = if (st.pointerId != -1) R.drawable.gcwii_joystick_pressed else R.drawable.gcwii_joystick
            canvas.drawBitmap(bmp(context, thumbRes), null, thumbRect, imgPaint)
        }

        activeDpad?.let { dp ->
            val half = (dp.sizeH * h) / 2f
            val cx = dp.cxRatio * w
            val cy = dp.cyRatio * h
            dp.rect.set(cx - half, cy - half, cx + half, cy + half)
            fillPaint.color = if (dp.pointerId != -1) Color.argb(140, 220, 220, 220) else Color.argb(90, 30, 30, 35)
            strokePaint.color = if (blackSuit) Color.argb(180, 230, 230, 230) else Color.argb(180, 220, 45, 45)
            canvas.drawCircle(cx, cy, half, fillPaint)
            canvas.drawCircle(cx, cy, half, strokePaint)
            textPaint.textSize = half * 0.34f
            canvas.drawText(if (dp.activeDir.isEmpty()) "CAM" else dp.activeDir, cx, cy + textPaint.textSize * 0.35f, textPaint)
        }

        for (btn in activeButtons) {
            val sz = btn.sizeH * h
            val cx = btn.cxRatio * w
            val cy = btn.cyRatio * h
            val r = sz / 2f
            btn.rect.set(cx - r, cy - r, cx + r, cy + r)
            val pressed = btn.pointerId != -1
            fillPaint.color = when {
                pressed && blackSuit -> Color.argb(210, 235, 235, 235)
                pressed -> Color.argb(210, 230, 50, 50)
                blackSuit -> Color.argb(150, 18, 18, 22)
                else -> Color.argb(150, 145, 20, 28)
            }
            strokePaint.color = when {
                blackSuit -> Color.argb(220, 240, 240, 240)
                else -> Color.argb(220, 70, 150, 255)
            }
            canvas.drawCircle(cx, cy, r, fillPaint)
            canvas.drawCircle(cx, cy, r, strokePaint)
            textPaint.color = if (pressed && blackSuit) Color.BLACK else Color.WHITE
            textPaint.textSize = sz * 0.26f
            canvas.drawText(btn.label, cx, cy + textPaint.textSize * 0.35f, textPaint)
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
            else -> return
        }
        InputOverrider.setControlState(0, controlId, v)
    }
}
