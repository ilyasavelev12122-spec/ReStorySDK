package com.restory.lite

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.random.Random

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GameView(this))
    }
}

enum class Stage {
    BACK_COVER_DRAG,
    BOARD_DRAG,
    BOARD_SCREW,
    SOLDER,
    FLASH,
    BATTERY_DRAG,
    WIRES,
    SCREEN_DRAG,
    SCREEN_CABLE,
    BUTTONS,
    TOP_COVER_DRAG,
    TOP_COVER_LATCH,
    DONE
}

data class DragPart(
    val id: String,
    val name: String,
    var x: Float = 0f,
    var y: Float = 0f,
    val w: Float,
    val h: Float,
    var placed: Boolean = false
)

data class WirePair(
    val ax: Float, val ay: Float,
    val bx: Float, val by: Float,
    var color: Int,
    var done: Boolean = false
)

class GameView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 0, 0, 0)
        style = Paint.Style.FILL
    }

    private var stage = Stage.BACK_COVER_DRAG
    private val parts = mutableListOf<DragPart>()
    private var dragIndex = -1
    private var dragDx = 0f
    private var dragDy = 0f

    private var screwsDone = 0
    private val screwCount = 4
    private var solderDone = 0
    private val solderCount = 4
    private var flashProgress = 0
    private val flashNeed = 8
    private val flashSymbols = mutableListOf<Pair<Char, Boolean>>()
    private var flashTargetIndex = -1
    private var wireDone = 0
    private val wireCount = 3
    private val wires = mutableListOf<WirePair>()
    private var activeWire = -1
    private var curX = 0f
    private var curY = 0f
    private var cableConnected = false
    private var latchesDone = 0
    private val latchCount = 2
    private val rnd = Random(System.currentTimeMillis())

    private var caseRect = RectF()
    private var panelRect = RectF()
    private var tableRect = RectF()
    private val screwPoints = mutableListOf<Pair<Float, Float>>()
    private val solderPoints = mutableListOf<Pair<Float, Float>>()
    private val latchPoints = mutableListOf<Pair<Float, Float>>()

    private var camToMonitor = 0f

    init {
        parts.add(DragPart("back", "ЗАДНЯЯ КРЫШКА", w = 150f, h = 80f))
        parts.add(DragPart("board", "ПЛАТА", w = 140f, h = 80f))
        parts.add(DragPart("battery", "БАТАРЕЯ", w = 100f, h = 44f))
        parts.add(DragPart("screen", "ЭКРАН", w = 140f, h = 80f))
        parts.add(DragPart("cross", "D-PAD", w = 56f, h = 56f))
        parts.add(DragPart("stick", "СТИК", w = 46f, h = 46f))
        parts.add(DragPart("trigger1", "L", w = 54f, h = 30f))
        parts.add(DragPart("trigger2", "R", w = 54f, h = 30f))
        parts.add(DragPart("cross2", "КНОПКИ", w = 56f, h = 56f))
        parts.add(DragPart("top", "КРЫШКА", w = 170f, h = 76f))
    }

    private fun isDragStage(s: Stage): Boolean = when (s) {
        Stage.BACK_COVER_DRAG, Stage.BOARD_DRAG, Stage.BATTERY_DRAG,
        Stage.SCREEN_DRAG, Stage.BUTTONS, Stage.TOP_COVER_DRAG -> true
        else -> false
    }

    private fun currentDragIds(s: Stage): List<String> = when (s) {
        Stage.BACK_COVER_DRAG -> listOf("back")
        Stage.BOARD_DRAG -> listOf("board")
        Stage.BATTERY_DRAG -> listOf("battery")
        Stage.SCREEN_DRAG -> listOf("screen")
        Stage.BUTTONS -> listOf("cross", "stick", "trigger1", "trigger2", "cross2")
        Stage.TOP_COVER_DRAG -> listOf("top")
        else -> emptyList()
    }

    private fun hintText(): String = when (stage) {
        Stage.BACK_COVER_DRAG -> "1. Перетащи ЗАДНЮЮ КРЫШКУ на консоль"
        Stage.BOARD_DRAG -> "2. Установи ПЛАТУ в корпус"
        Stage.BOARD_SCREW -> "2. Прикрути плату: тапай винты ($screwsDone/$screwCount)"
        Stage.SOLDER -> "3. Паяй: веди пальцем по контактам ($solderDone/$solderCount)"
        Stage.FLASH -> "4. Прошивка: жми на подсвеченные символы ($flashProgress/$flashNeed)"
        Stage.BATTERY_DRAG -> "5. Поставь БАТАРЕЮ"
        Stage.WIRES -> "6. Соедини провода ($wireDone/$wireCount)"
        Stage.SCREEN_DRAG -> "7. Установи ЭКРАН"
        Stage.SCREEN_CABLE -> "7. Соедини шлейф экрана с платой"
        Stage.BUTTONS -> "8. Установи кнопки (D-pad, стик, L/R, кнопки)"
        Stage.TOP_COVER_DRAG -> "9. Поставь верхнюю КРЫШКУ"
        Stage.TOP_COVER_LATCH -> "9. Закрепи крышку: тапни защёлки ($latchesDone/$latchCount)"
        Stage.DONE -> "Готово! PortableStation собрана"
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        panelRect = RectF(w * 0.70f, h * 0.04f, w * 0.98f, h * 0.96f)
        tableRect = RectF(0f, h * 0.66f, w, h)
        caseRect = RectF(w * 0.05f, h * 0.14f, w * 0.68f, h * 0.60f)
        layoutParts()
        layoutMinis()
    }

    private fun layoutParts() {
        val w = width.toFloat()
        val h = height.toFloat()
        val ids = currentDragIds(stage)
        val list = parts.filter { it.id in ids && !it.placed }
        val startY = h * 0.17f
        val gap = h * 0.11f
        for ((i, p) in list.withIndex()) {
            p.x = w * 0.72f
            p.y = startY + i * gap
        }
    }

    private fun layoutMinis() {
        screwPoints.clear()
        solderPoints.clear()
        latchPoints.clear()
        wires.clear()

        val c = caseRect
        val bw: Float = c.width() * 0.55f
        val bh: Float = c.height() * 0.40f
        val bx: Float = c.centerX() - bw / 2f
        val by: Float = c.centerY() - bh / 2f

        screwPoints.add(Pair(bx + 20f, by + 20f))
        screwPoints.add(Pair(bx + bw - 20f, by + 20f))
        screwPoints.add(Pair(bx + 20f, by + bh - 20f))
        screwPoints.add(Pair(bx + bw - 20f, by + bh - 20f))

        val solderStep: Float = (bw - 80f) / (solderCount - 1).toFloat()
        for (i in 0 until solderCount) {
            val px: Float = bx + 40f + i * solderStep
            val py: Float = by + bh * 0.7f
            solderPoints.add(Pair(px, py))
        }

        latchPoints.add(Pair(c.left + c.width() * 0.2f, c.top + c.height() * 0.35f))
        latchPoints.add(Pair(c.left + c.width() * 0.8f, c.top + c.height() * 0.35f))

        val colors = intArrayOf(
            Color.rgb(220, 70, 70),
            Color.rgb(70, 170, 220),
            Color.rgb(230, 200, 70)
        )
        for (i in 0 until wireCount) {
            val ax: Float = c.left + c.width() * (0.25f + rnd.nextFloat() * 0.5f)
            val ay: Float = c.top + c.height() * (0.55f + rnd.nextFloat() * 0.3f)
            val bx2: Float = c.left + c.width() * (0.25f + rnd.nextFloat() * 0.5f)
            val by2: Float = c.top + c.height() * (0.55f + rnd.nextFloat() * 0.3f)
            wires.add(WirePair(ax, ay, bx2, by2, colors[i]))
        }

        generateFlashGrid()
    }

    private fun generateFlashGrid() {
        flashSymbols.clear()
        val chars = "ABCDEF0123456789"
        for (i in 0 until 12) {
            flashSymbols.add(Pair(chars[rnd.nextInt(chars.length)], false))
        }
        flashTargetIndex = rnd.nextInt(flashSymbols.size)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        if (stage == Stage.FLASH && camToMonitor < 1f) {
            camToMonitor += 0.04f
            if (camToMonitor > 1f) camToMonitor = 1f
            postInvalidateOnAnimation()
        } else if (stage != Stage.FLASH && camToMonitor > 0f) {
            camToMonitor -= 0.04f
            if (camToMonitor < 0f) camToMonitor = 0f
            postInvalidateOnAnimation()
        }

        canvas.drawColor(Color.rgb(14, 16, 22))

        // стол
        paint.color = Color.rgb(52, 42, 32)
        canvas.drawRect(tableRect, paint)
        paint.color = Color.rgb(70, 56, 42)
        canvas.drawRect(0f, h * 0.66f, w, h * 0.68f, paint)
        shadow.color = Color.argb(70, 0, 0, 0)
        canvas.drawRect(0f, h * 0.68f, w, h * 0.70f, shadow)

        // верстак
        paint.color = Color.rgb(24, 27, 35)
        canvas.drawRect(0f, 0f, w * 0.69f, h * 0.66f, paint)

        // панель деталей
        paint.color = Color.rgb(32, 36, 48)
        canvas.drawRect(panelRect, paint)
        paint.color = Color.rgb(50, 56, 74)
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 4f, paint)

        paint.color = Color.WHITE
        paint.textSize = h * 0.055f
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.07f, paint)
        canvas.drawText("СТОЛ", 18f, h * 0.95f, paint)

        // подсказка с лёгким свечением
        paint.color = Color.argb(35, 120, 180, 255)
        canvas.drawRect(10f, h * 0.045f, w * 0.68f, h * 0.10f, paint)
        paint.color = Color.rgb(190, 200, 220)
        paint.textSize = h * 0.038f
        canvas.drawText(hintText(), 18f, h * 0.08f, paint)

        drawConsoleBody(canvas, caseRect)

        for (p in parts) if (p.placed) drawPlaced(canvas, p)

        when (stage) {
            Stage.BOARD_SCREW -> drawScrews(canvas)
            Stage.SOLDER -> drawSolder(canvas)
            Stage.WIRES -> drawWires(canvas)
            Stage.SCREEN_CABLE -> drawCable(canvas)
            Stage.TOP_COVER_LATCH -> drawLatches(canvas)
            else -> {}
        }

        for (p in parts) if (!p.placed && p.id in currentDragIds(stage)) drawDraggable(canvas, p)

        if (camToMonitor > 0.01f) {
            drawFlashOverlay(canvas, w, h, camToMonitor)
        }
    }

    private fun drawConsoleBody(canvas: Canvas, r: RectF) {
        shadow.color = Color.argb(100, 0, 0, 0)
        canvas.drawRoundRect(RectF(r.left + 8f, r.top + 10f, r.right + 8f, r.bottom + 10f), 30f, 30f, shadow)

        val p = Path()
        p.addRoundRect(RectF(r.left + r.width() * 0.10f, r.top + r.height() * 0.08f, r.right - r.width() * 0.10f, r.bottom - r.height() * 0.08f), 40f, 40f, Path.Direction.CW)
        p.addRoundRect(RectF(r.left, r.top + r.height() * 0.15f, r.left + r.width() * 0.18f, r.bottom - r.height() * 0.15f), 30f, 30f, Path.Direction.CW)
        p.addRoundRect(RectF(r.right - r.width() * 0.18f, r.top + r.height() * 0.15f, r.right, r.bottom - r.height() * 0.15f), 30f, 30f, Path.Direction.CW)
        paint.color = Color.rgb(28, 30, 36)
        canvas.drawPath(p, paint)

        val inner = RectF(r.left + r.width() * 0.05f, r.top + r.height() * 0.10f, r.right - r.width() * 0.05f, r.bottom - r.height() * 0.10f)
        paint.color = Color.rgb(42, 45, 53)
        canvas.drawRoundRect(inner, 30f, 30f, paint)

        paint.color = Color.rgb(70, 74, 86)
        canvas.drawRoundRect(RectF(inner.left + 10f, inner.top + 6f, inner.right - 10f, inner.top + 16f), 6f, 6f, paint)
        paint.color = Color.argb(40, 255, 255, 255)
        canvas.drawRoundRect(RectF(inner.left + 20f, inner.top + 18f, inner.right - 20f, inner.top + 24f), 4f, 4f, paint)
    }

    private fun drawPlaced(canvas: Canvas, p: DragPart) {
        val c = caseRect
        val cx = c.centerX()
        val cy = c.centerY()
        val bw = c.width() * 0.55f
        val bh = c.height() * 0.40f

        when (p.id) {
            "back" -> {
                paint.color = Color.rgb(38, 41, 49)
                canvas.drawRoundRect(RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2), 10f, 10f, paint)
                paint.color = Color.rgb(70, 74, 86)
                canvas.drawRoundRect(RectF(cx - bw / 2 + 8f, cy - bh / 2 + 8f, cx + bw / 2 - 8f, cy + bh / 2 - 8f), 8f, 8f, stroke)
            }
            "board" -> {
                val br = RectF(cx - bw * 0.42f, cy - bh * 0.30f, cx + bw * 0.42f, cy + bh * 0.30f)
                paint.color = Color.rgb(22, 90, 45)
                canvas.drawRoundRect(br, 6f, 6f, paint)
                paint.color = Color.rgb(190, 190, 80)
                canvas.drawRect(br.left + 12f, br.top + 10f, br.left + 36f, br.top + 34f, paint)
                canvas.drawRect(br.right - 36f, br.top + 10f, br.right - 12f, br.top + 34f, paint)
                paint.color = Color.rgb(80, 80, 90)
                canvas.drawCircle(br.centerX(), br.bottom - 12f, 8f, paint)
            }
            "battery" -> {
                val br = RectF(cx - bw * 0.35f, cy + bh * 0.35f, cx + bw * 0.35f, cy + bh * 0.55f)
                paint.color = Color.rgb(36, 36, 110)
                canvas.drawRoundRect(br, 6f, 6f, paint)
                paint.color = Color.rgb(210, 210, 210)
                canvas.drawRect(br.right, br.centerY() - 6f, br.right + 8f, br.centerY() + 6f, paint)
            }
            "screen" -> {
                val sr = RectF(cx - bw * 0.55f, cy - bh * 0.50f, cx + bw * 0.55f, cy + bh * 0.50f)
                paint.color = Color.rgb(10, 18, 30)
                canvas.drawRoundRect(sr, 8f, 8f, paint)
                paint.color = Color.rgb(70, 100, 130)
                canvas.drawRoundRect(RectF(sr.left + 6f, sr.top + 6f, sr.right - 6f, sr.bottom - 6f), 6f, 6f, stroke)
            }
            "cross" -> drawDpad(canvas, cx - bw * 0.55f, cy - bh * 0.10f)
            "cross2" -> drawFaceButtons(canvas, cx + bw * 0.55f, cy - bh * 0.10f)
            "stick" -> {
                val x = cx - bw * 0.55f
                val y = cy + bh * 0.55f
                paint.color = Color.rgb(28, 28, 34)
                canvas.drawCircle(x, y, 18f, paint)
                paint.color = Color.rgb(80, 80, 95)
                canvas.drawCircle(x, y, 8f, paint)
            }
            "trigger1" -> {
                paint.color = Color.rgb(55, 59, 72)
                canvas.drawRoundRect(RectF(c.left + c.width() * 0.16f, c.top + 6f, c.left + c.width() * 0.28f, c.top + 26f), 6f, 6f, paint)
            }
            "trigger2" -> {
                paint.color = Color.rgb(55, 59, 72)
                canvas.drawRoundRect(RectF(c.right - c.width() * 0.28f, c.top + 6f, c.right - c.width() * 0.16f, c.top + 26f), 6f, 6f, paint)
            }
            "top" -> {
                paint.color = Color.rgb(44, 47, 56)
                canvas.drawRoundRect(RectF(cx - bw * 0.55f, cy - bh * 0.55f, cx + bw * 0.55f, cy + bh * 0.55f), 12f, 12f, paint)
                paint.color = Color.rgb(90, 94, 110)
                canvas.drawRoundRect(RectF(cx - bw * 0.55f + 8f, cy - bh * 0.55f + 8f, cx + bw * 0.55f - 8f, cy + bh * 0.55f - 8f), 10f, 10f, stroke)
            }
        }
    }

    private fun drawDpad(canvas: Canvas, cx: Float, cy: Float) {
        paint.color = Color.rgb(24, 24, 30)
        canvas.drawRoundRect(RectF(cx - 22f, cy - 22f, cx + 22f, cy + 22f), 6f, 6f, paint)
        paint.color = Color.rgb(95, 95, 108)
        canvas.drawRect(cx - 8f, cy - 18f, cx + 8f, cy + 18f, paint)
        canvas.drawRect(cx - 18f, cy - 8f, cx + 18f, cy + 8f, paint)
    }

    private fun drawFaceButtons(canvas: Canvas, cx: Float, cy: Float) {
        paint.color = Color.rgb(24, 24, 30)
        canvas.drawRoundRect(RectF(cx - 22f, cy - 22f, cx + 22f, cy + 22f), 6f, 6f, paint)
        paint.color = Color.rgb(120, 120, 140)
        canvas.drawCircle(cx, cy - 12f, 6f, paint)
        canvas.drawCircle(cx, cy + 12f, 6f, paint)
        canvas.drawCircle(cx - 12f, cy, 6f, paint)
        canvas.drawCircle(cx + 12f, cy, 6f, paint)
    }

    private fun drawDraggable(canvas: Canvas, p: DragPart) {
        val r = RectF(p.x, p.y, p.x + p.w, p.y + p.h)
        shadow.color = Color.argb(80, 0, 0, 0)
        canvas.drawRoundRect(RectF(r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f), 8f, 8f, shadow)
        paint.color = Color.rgb(45, 50, 64)
        canvas.drawRoundRect(r, 8f, 8f, paint)
        when (p.id) {
            "back" -> {
                paint.color = Color.rgb(42, 45, 54)
                canvas.drawRoundRect(RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 6f, 6f, paint)
                paint.color = Color.rgb(75, 79, 94)
                canvas.drawRoundRect(RectF(r.left + 10f, r.top + 10f, r.right - 10f, r.bottom - 10f), 4f, 4f, stroke)
            }
            "board" -> {
                paint.color = Color.rgb(22, 90, 45)
                canvas.drawRoundRect(RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 4f, 4f, paint)
                paint.color = Color.rgb(190, 190, 80)
                canvas.drawRect(r.left + 12f, r.top + 12f, r.left + 30f, r.top + 30f, paint)
            }
            "battery" -> {
                paint.color = Color.rgb(36, 36, 110)
                canvas.drawRoundRect(RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 4f, 4f, paint)
            }
            "screen" -> {
                paint.color = Color.rgb(10, 18, 30)
                canvas.drawRoundRect(RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint)
                paint.color = Color.rgb(70, 100, 130)
                canvas.drawRoundRect(RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f), 4f, 4f, stroke)
            }
            "cross" -> drawDpad(canvas, r.centerX(), r.centerY())
            "cross2" -> drawFaceButtons(canvas, r.centerX(), r.centerY())
            "stick" -> {
                paint.color = Color.rgb(28, 28, 34)
                canvas.drawCircle(r.centerX(), r.centerY(), 20f, paint)
            }
            "trigger1", "trigger2" -> {
                paint.color = Color.rgb(55, 59, 72)
                canvas.drawRoundRect(RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 6f, 6f, paint)
            }
            "top" -> {
                paint.color = Color.rgb(44, 47, 56)
                canvas.drawRoundRect(RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 8f, 8f, paint)
                paint.color = Color.rgb(90, 94, 110)
                canvas.drawRoundRect(RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f), 6f, 6f, stroke)
            }
        }
        paint.color = Color.WHITE
        paint.textSize = 14f
        canvas.drawText(p.name, r.left, r.top - 6f, paint)
    }

    private fun drawScrews(canvas: Canvas) {
        for (i in screwPoints.indices) {
            val (x, y) = screwPoints[i]
            paint.color = if (i < screwsDone) Color.rgb(35, 35, 42) else Color.rgb(200, 200, 215)
            canvas.drawCircle(x, y, 14f, paint)
            if (i >= screwsDone) {
                paint.color = Color.rgb(70, 70, 85)
                canvas.drawLine(x - 7f, y, x + 7f, y, stroke)
                canvas.drawLine(x, y - 7f, x, y + 7f, stroke)
            }
        }
    }

    private fun drawSolder(canvas: Canvas) {
        for (i in solderPoints.indices) {
            val (x, y) = solderPoints[i]
            paint.color = if (i < solderDone) Color.rgb(230, 190, 70) else Color.rgb(120, 124, 138)
            canvas.drawCircle(x, y, 9f, paint)
        }
    }

    private fun drawWires(canvas: Canvas) {
        for (w in wires) {
            if (w.done) {
                paint.color = w.color
                canvas.drawLine(w.ax, w.ay, w.bx, w.by, stroke)
            }
            paint.color = Color.rgb(210, 210, 220)
            canvas.drawCircle(w.ax, w.ay, 8f, paint)
            canvas.drawCircle(w.bx, w.by, 8f, paint)
        }
        if (activeWire >= 0) {
            val w = wires[activeWire]
            paint.color = w.color
            canvas.drawLine(w.ax, w.ay, curX, curY, stroke)
        }
    }

    private fun drawCable(canvas: Canvas) {
        val c = caseRect
        val ax = c.centerX() - c.width() * 0.25f
        val ay = c.centerY() + c.height() * 0.10f
        val bx = c.centerX() + c.width() * 0.20f
        val by = c.centerY() - c.height() * 0.10f
        paint.color = Color.rgb(210, 210, 220)
        canvas.drawCircle(ax, ay, 9f, paint)
        canvas.drawCircle(bx, by, 9f, paint)
        if (cableConnected) {
            paint.color = Color.rgb(80, 170, 220)
            canvas.drawLine(ax, ay, bx, by, stroke)
        }
    }

    private fun drawLatches(canvas: Canvas) {
        for (i in latchPoints.indices) {
            val (x, y) = latchPoints[i]
            paint.color = if (i < latchesDone) Color.rgb(80, 200, 110) else Color.rgb(220, 170, 60)
            canvas.drawCircle(x, y, 14f, paint)
        }
    }

    private fun drawFlashOverlay(canvas: Canvas, w: Float, h: Float, t: Float) {
        val alpha = (t * 255).toInt()
        paint.color = Color.argb((alpha * 0.55f).toInt(), 0, 0, 0)
        canvas.drawRect(0f, 0f, w, h, paint)

        val winW = w * 0.62f
        val winH = h * 0.70f
        val left = (w - winW) / 2f
        val top = (h - winH) / 2f + (1f - t) * h * 0.3f
        val right = left + winW
        val bottom = top + winH

        paint.color = Color.argb(120, 0, 0, 0)
        canvas.drawRoundRect(RectF(left + 8f, top + 10f, right + 8f, bottom + 10f), 12f, 12f, paint)

        paint.color = Color.rgb(30, 80, 140)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 12f, 12f, paint)
        paint.color = Color.rgb(160, 205, 245)
        canvas.drawRoundRect(RectF(left + 4f, top + 4f, right - 4f, bottom - 4f), 10f, 10f, stroke)

        paint.color = Color.rgb(50, 110, 180)
        canvas.drawRoundRect(RectF(left + 8f, top + 8f, right - 8f, top + h * 0.11f), 8f, 8f, paint)

        paint.color = Color.WHITE
        paint.textSize = h * 0.05f
        canvas.drawText("PortableStation Flash Utility — Windows 7", left + 24f, top + h * 0.085f, paint)

        val client = RectF(left + 12f, top + h * 0.13f, right - 12f, bottom - 12f)
        paint.color = Color.rgb(245, 248, 252)
        canvas.drawRoundRect(client, 8f, 8f, paint)

        val cols = 4
        val rows = 3
        val cw = client.width() * 0.16f
        val ch = client.height() * 0.16f
        val startX = client.centerX() - (cols * cw) / 2f
        val startY = client.centerY() - (rows * ch) / 2f - client.height() * 0.08f

        for (i in flashSymbols.indices) {
            val row = i / cols
            val col = i % cols
            val x = startX + col * cw
            val y = startY + row * ch
            val r = RectF(x + 4f, y + 4f, x + cw - 4f, y + ch - 4f)
            paint.color = if (i == flashTargetIndex) Color.rgb(110, 170, 240) else Color.rgb(225, 232, 242)
            canvas.drawRoundRect(r, 8f, 8f, paint)
            paint.color = Color.rgb(30, 50, 90)
            paint.textSize = ch * 0.45f
            canvas.drawText(flashSymbols[i].first.toString(), x + cw / 2f - 8f, y + ch / 2f + 6f, paint)
        }

        val pbLeft = client.left + client.width() * 0.12f
        val pbRight = client.right - client.width() * 0.12f
        val pbTop = client.bottom - client.height() * 0.16f
        val pbBottom = pbTop + client.height() * 0.06f
        paint.color = Color.rgb(200, 210, 225)
        canvas.drawRoundRect(RectF(pbLeft, pbTop, pbRight, pbBottom), 6f, 6f, paint)
        paint.color = Color.rgb(60, 150, 70)
        val fillW = (pbRight - pbLeft) * (flashProgress.toFloat() / flashNeed.toFloat())
        canvas.drawRoundRect(RectF(pbLeft, pbTop, pbLeft + fillW, pbBottom), 6f, 6f, paint)

        paint.color = Color.rgb(40, 60, 90)
        paint.textSize = h * 0.04f
        canvas.drawText("Прошивка: $flashProgress/$flashNeed", pbLeft, pbTop - 10f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        curX = x; curY = y
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (isDragStage(stage)) {
                    for (i in parts.indices.reversed()) {
                        val p = parts[i]
                        if (p.placed || p.id !in currentDragIds(stage)) continue
                        if (x in p.x..(p.x + p.w) && y in p.y..(p.y + p.h)) {
                            dragIndex = i
                            dragDx = x - p.x
                            dragDy = y - p.y
                            break
                        }
                    }
                } else {
                    handleMiniDown(x, y)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragIndex >= 0) {
                    val p = parts[dragIndex]
                    p.x = x - dragDx
                    p.y = y - dragDy
                    invalidate()
                } else {
                    handleMiniMove(x, y)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragIndex >= 0) {
                    val p = parts[dragIndex]
                    tryPlace(p)
                    dragIndex = -1
                } else {
                    handleMiniUp()
                }
                invalidate()
            }
        }
        return true
    }

    private fun handleMiniDown(x: Float, y: Float) {
        when (stage) {
            Stage.BOARD_SCREW -> {
                for (i in screwPoints.indices) {
                    if (i < screwsDone) continue
                    val (sx, sy) = screwPoints[i]
                    if (hypot(x - sx, y - sy) < 26f) {
                        screwsDone++
                        if (screwsDone >= screwCount) stage = Stage.SOLDER
                        invalidate()
                    }
                }
            }
            Stage.FLASH -> {
                val w = width.toFloat()
                val h = height.toFloat()
                val winW = w * 0.62f
                val winH = h * 0.70f
                val left = (w - winW) / 2f
                val top = (h - winH) / 2f
                val right = left + winW
                val bottom = top + winH
                val client = RectF(left + 12f, top + h * 0.13f, right - 12f, bottom - 12f)
                val cols = 4
                val rows = 3
                val cw = client.width() * 0.16f
                val ch = client.height() * 0.16f
                val startX = client.centerX() - (cols * cw) / 2f
                val startY = client.centerY() - (rows * ch) / 2f - client.height() * 0.08f
                val col = ((x - startX) / cw).toInt()
                val row = ((y - startY) / ch).toInt()
                if (col in 0 until cols && row in 0 until rows) {
                    val idx = row * cols + col
                    if (idx == flashTargetIndex) {
                        flashProgress++
                        if (flashProgress >= flashNeed) {
                            stage = Stage.BATTERY_DRAG
                        } else {
                            generateFlashGrid()
                        }
                        invalidate()
                    }
                }
            }
            Stage.SCREEN_CABLE -> {
                val c = caseRect
                val ax = c.centerX() - c.width() * 0.25f
                val ay = c.centerY() + c.height() * 0.10f
                if (hypot(x - ax, y - ay) < 28f) {
                    cableConnected = true
                    stage = Stage.BUTTONS
                    invalidate()
                }
            }
            Stage.TOP_COVER_LATCH -> {
                for (i in latchPoints.indices) {
                    if (i < latchesDone) continue
                    val (lx, ly) = latchPoints[i]
                    if (hypot(x - lx, y - ly) < 28f) {
                        latchesDone++
                        if (latchesDone >= latchCount) stage = Stage.DONE
                        invalidate()
                    }
                }
            }
            Stage.WIRES -> {
                for (i in wires.indices) {
                    val w = wires[i]
                    if (w.done) continue
                    if (hypot(x - w.ax, y - w.ay) < 28f) {
                        activeWire = i
                        break
                    }
                }
            }
            else -> {}
        }
    }

    private fun handleMiniMove(x: Float, y: Float) {
        when (stage) {
            Stage.SOLDER -> {
                for (i in solderPoints.indices) {
                    if (i < solderDone) continue
                    val (sx, sy) = solderPoints[i]
                    if (hypot(x - sx, y - sy) < 26f) {
                        solderDone++
                        if (solderDone >= solderCount) stage = Stage.FLASH
                        invalidate()
                    }
                }
            }
            Stage.WIRES -> {
                if (activeWire >= 0) {
                    val w = wires[activeWire]
                    if (hypot(x - w.bx, y - w.by) < 28f) {
                        w.done = true
                        wireDone++
                        activeWire = -1
                        if (wireDone >= wireCount) {
                            stage = Stage.SCREEN_DRAG
                        }
                        invalidate()
                    }
                }
            }
            else -> {}
        }
        if (activeWire >= 0) invalidate()
    }

    private fun handleMiniUp() {
        activeWire = -1
        invalidate()
    }

    private fun tryPlace(p: DragPart) {
        val c = caseRect
        val px = p.x + p.w / 2
        val py = p.y + p.h / 2
        if (px in c.left..c.right && py in c.top..c.bottom) {
            p.placed = true
            val ids = currentDragIds(stage)
            val remaining = parts.filter { it.id in ids && !it.placed }
            if (remaining.isEmpty()) {
                stage = when (stage) {
                    Stage.BACK_COVER_DRAG -> Stage.BOARD_DRAG
                    Stage.BOARD_DRAG -> Stage.BOARD_SCREW
                    Stage.BATTERY_DRAG -> Stage.WIRES
                    Stage.SCREEN_DRAG -> Stage.SCREEN_CABLE
                    Stage.BUTTONS -> Stage.TOP_COVER_DRAG
                    Stage.TOP_COVER_DRAG -> Stage.TOP_COVER_LATCH
                    else -> stage
                }
            }
        }
        layoutParts()
    }
}
