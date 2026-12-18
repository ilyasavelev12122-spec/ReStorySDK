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
    var x: Float,
    var y: Float,
    val w: Float,
    val h: Float,
    var placed: Boolean = false
)

class GameView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private var stage = Stage.BACK_COVER_DRAG
    private val parts = mutableListOf<DragPart>()
    private var dragIndex = -1
    private var dragDx = 0f
    private var dragDy = 0f

    // мини-игры
    private var screwsDone = 0
    private val screwCount = 4
    private var solderDone = 0
    private val solderCount = 3
    private var flashCount = 0
    private val flashNeed = 3
    private var wireDone = 0
    private val wireCount = 3
    private var activeWire = -1
    private var lastX = 0f
    private var lastY = 0f
    private var cableConnected = false
    private var latchesDone = 0
    private val latchCount = 2

    // позиции для мини-игр (заполняются в layout)
    private val screwPoints = mutableListOf<Pair<Float, Float>>()
    private val solderPoints = mutableListOf<Pair<Float, Float>>()
    private val wirePoints = mutableListOf<Pair<Pair<Float, Float>, Pair<Float, Float>>>()

    init {
        parts.add(DragPart("back", "ЗАДНЯЯ КРЫШКА", 0f, 0f, 160f, 90f))
        parts.add(DragPart("board", "ПЛАТА", 0f, 0f, 150f, 90f))
        parts.add(DragPart("battery", "БАТАРЕЯ", 0f, 0f, 110f, 50f))
        parts.add(DragPart("screen", "ЭКРАН", 0f, 0f, 130f, 80f))
        parts.add(DragPart("cross", "КРЕСТОВИНА", 0f, 0f, 70f, 70f))
        parts.add(DragPart("stick", "СТИК", 0f, 0f, 60f, 60f))
        parts.add(DragPart("trigger1", "ТРИГГЕР 1", 0f, 0f, 70f, 40f))
        parts.add(DragPart("trigger2", "ТРИГГЕР 2", 0f, 0f, 70f, 40f))
        parts.add(DragPart("cross2", "КРЕСТОВИНА 2", 0f, 0f, 70f, 70f))
        parts.add(DragPart("top", "КРЫШКА", 0f, 0f, 180f, 80f))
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
        Stage.BACK_COVER_DRAG -> "1. Перетащи ЗАДНЮЮ КРЫШКУ на стол"
        Stage.BOARD_DRAG -> "2. Установи ПЛАТУ"
        Stage.BOARD_SCREW -> "2. Прикрути плату: тапай по винтам ($screwsDone/$screwCount)"
        Stage.SOLDER -> "3. Паяй: веди пальцем по контактам ($solderDone/$solderCount)"
        Stage.FLASH -> "4. Прошей плату: тапай ПРОШИТЬ ($flashCount/$flashNeed)"
        Stage.BATTERY_DRAG -> "5. Поставь БАТАРЕЮ"
        Stage.WIRES -> "6. Проведи провода между точками ($wireDone/$wireCount)"
        Stage.SCREEN_DRAG -> "7. Установи ЭКРАН"
        Stage.SCREEN_CABLE -> "7. Соедини шлейф с платой"
        Stage.BUTTONS -> "8. Установи кнопки (крестовины, стик, триггеры)"
        Stage.TOP_COVER_DRAG -> "9. Поставь верхнюю КРЫШКУ"
        Stage.TOP_COVER_LATCH -> "9. Закрепи крышку: тапни по 2 защёлкам ($latchesDone/$latchCount)"
        Stage.DONE -> "Готово! PortableStation собрана"
    }

    private fun layoutParts() {
        val w = width.toFloat()
        val h = height.toFloat()
        val panelLeft = w * 0.72f
        val startY = h * 0.20f
        val gap = h * 0.12f

        val ids = currentDragIds(stage)
        val list = parts.filter { it.id in ids && !it.placed }
        for ((i, p) in list.withIndex()) {
            p.x = panelLeft + w * 0.02f
            p.y = startY + i * gap
        }
    }

    private fun layoutMini() {
        val w = width.toFloat()
        val h = height.toFloat()
        screwPoints.clear()
        solderPoints.clear()
        wirePoints.clear()
        val bx = w * 0.34f
        val by = h * 0.30f
        for (i in 0 until screwCount) {
            screwPoints.add(Pair(bx + (i % 2) * 120f, by + (i / 2) * 80f))
        }
        for (i in 0 until solderCount) {
            solderPoints.add(Pair(bx + 40f + i * 50f, by + 120f))
        }
        for (i in 0 until wireCount) {
            wirePoints.add(
                Pair(
                    Pair(bx + 20f, by + 140f + i * 30f),
                    Pair(bx + 180f, by + 150f + i * 30f)
                )
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutParts()
        layoutMini()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.rgb(18, 20, 26))

        // стол
        paint.color = Color.rgb(64, 51, 38)
        canvas.drawRect(0f, h * 0.62f, w, h, paint)

        // верстак
        paint.color = Color.rgb(28, 31, 40)
        canvas.drawRect(w * 0.02f, h * 0.04f, w * 0.68f, h * 0.58f, paint)

        // панель
        paint.color = Color.rgb(38, 42, 55)
        canvas.drawRect(w * 0.70f, h * 0.04f, w * 0.98f, h * 0.96f, paint)

        paint.color = Color.WHITE
        paint.textSize = h * 0.055f
        canvas.drawText("СТОЛ", w * 0.04f, h * 0.96f, paint)
        canvas.drawText("ДЕТАЛИ", w * 0.72f, h * 0.10f, paint)

        paint.color = Color.rgb(180, 190, 210)
        paint.textSize = h * 0.04f
        canvas.drawText(hintText(), w * 0.04f, h * 0.12f, paint)

        // базовый корпус (виден всегда после старта)
        drawBaseCase(canvas, w, h)

        // размещённые детали
        for (p in parts) if (p.placed) drawPlaced(canvas, p, w, h)

        // мини-игры
        when (stage) {
            Stage.BOARD_SCREW -> drawScrews(canvas)
            Stage.SOLDER -> drawSolder(canvas)
            Stage.FLASH -> drawFlash(canvas, w, h)
            Stage.WIRES -> drawWires(canvas)
            Stage.SCREEN_CABLE -> drawCable(canvas, w, h)
            Stage.TOP_COVER_LATCH -> drawLatches(canvas, w, h)
            else -> {}
        }

        // перетаскиваемые детали
        for (p in parts) {
            if (!p.placed && p.id in currentDragIds(stage)) drawPart(canvas, p)
        }
    }

    private fun drawBaseCase(canvas: Canvas, w: Float, h: Float) {
        // корпус PortableStation — как на фото
        val left = w * 0.12f
        val top = h * 0.20f
        val right = w * 0.60f
        val bottom = h * 0.58f
        paint.color = Color.rgb(35, 38, 45)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 20f, 20f, paint)
        paint.color = Color.rgb(70, 74, 86)
        canvas.drawRoundRect(RectF(left + 10f, top + 10f, right - 10f, bottom - 10f), 14f, 14f, stroke)
        // вырез экрана
        paint.color = Color.rgb(15, 20, 30)
        canvas.drawRect(left + 30f, top + 30f, right - 30f, bottom - 30f, paint)
    }

    private fun drawPlaced(canvas: Canvas, p: DragPart, w: Float, h: Float) {
        val cx = w * 0.36f
        val cy = h * 0.40f
        when (p.id) {
            "back" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(RectF(cx - 140f, cy - 80f, cx + 140f, cy + 80f), 12f, 12f, paint)
                paint.color = Color.rgb(90, 94, 110)
                canvas.drawRoundRect(RectF(cx - 130f, cy - 70f, cx + 130f, cy + 70f), 8f, 8f, stroke)
            }
            "board" -> {
                paint.color = Color.rgb(20, 90, 40)
                canvas.drawRoundRect(RectF(cx - 110f, cy - 60f, cx + 110f, cy + 60f), 6f, 6f, paint)
                paint.color = Color.rgb(200, 200, 80)
                canvas.drawRect(cx - 90f, cy - 40f, cx - 60f, cy - 10f, paint)
                canvas.drawRect(cx + 60f, cy - 40f, cx + 90f, cy - 10f, paint)
                paint.color = Color.rgb(80, 80, 90)
                canvas.drawCircle(cx, cy + 35f, 10f, paint)
            }
            "battery" -> {
                paint.color = Color.rgb(40, 40, 120)
                canvas.drawRoundRect(RectF(cx - 90f, cy - 20f, cx + 90f, cy + 20f), 6f, 6f, paint)
                paint.color = Color.rgb(200, 200, 200)
                canvas.drawRect(cx + 90f, cy - 10f, cx + 100f, cy + 10f, paint)
            }
            "screen" -> {
                paint.color = Color.rgb(10, 20, 35)
                canvas.drawRoundRect(RectF(cx - 120f, cy - 70f, cx + 120f, cy + 70f), 8f, 8f, paint)
                paint.color = Color.rgb(60, 90, 120)
                canvas.drawRoundRect(RectF(cx - 112f, cy - 62f, cx + 112f, cy + 62f), 6f, 6f, stroke)
            }
            "cross" -> drawCross(canvas, cx - 150f, cy + 80f)
            "cross2" -> drawCross(canvas, cx + 150f, cy + 80f)
            "stick" -> {
                paint.color = Color.rgb(30, 30, 35)
                canvas.drawCircle(cx - 150f, cy + 140f, 24f, paint)
            }
            "trigger1" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(RectF(cx - 150f, cy - 110f, cx - 80f, cy - 80f), 6f, 6f, paint)
            }
            "trigger2" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(RectF(cx + 80f, cy - 110f, cx + 150f, cy - 80f), 6f, 6f, paint)
            }
            "top" -> {
                paint.color = Color.rgb(55, 59, 72)
                canvas.drawRoundRect(RectF(cx - 150f, cy - 85f, cx + 150f, cy + 85f), 14f, 14f, paint)
                paint.color = Color.rgb(95, 99, 115)
                canvas.drawRoundRect(RectF(cx - 140f, cy - 75f, cx + 140f, cy + 75f), 10f, 10f, stroke)
            }
        }
    }

    private fun drawCross(canvas: Canvas, cx: Float, cy: Float) {
        paint.color = Color.rgb(30, 30, 35)
        canvas.drawRoundRect(RectF(cx - 28f, cy - 28f, cx + 28f, cy + 28f), 6f, 6f, paint)
        paint.color = Color.rgb(90, 90, 100)
        canvas.drawRect(cx - 10f, cy - 22f, cx + 10f, cy + 22f, paint)
        canvas.drawRect(cx - 22f, cy - 10f, cx + 22f, cy + 10f, paint)
    }

    private fun drawPart(canvas: Canvas, p: DragPart) {
        val r = RectF(p.x, p.y, p.x + p.w, p.y + p.h)
        when (p.id) {
            "back" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(r, 8f, 8f, paint)
            }
            "board" -> {
                paint.color = Color.rgb(20, 90, 40)
                canvas.drawRoundRect(r, 4f, 4f, paint)
            }
            "battery" -> {
                paint.color = Color.rgb(40, 40, 120)
                canvas.drawRoundRect(r, 4f, 4f, paint)
            }
            "screen" -> {
                paint.color = Color.rgb(10, 20, 35)
                canvas.drawRoundRect(r, 6f, 6f, paint)
            }
            "cross", "cross2" -> drawCross(canvas, r.centerX(), r.centerY())
            "stick" -> {
                paint.color = Color.rgb(30, 30, 35)
                canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2, paint)
            }
            "trigger1", "trigger2" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(r, 4f, 4f, paint)
            }
            "top" -> {
                paint.color = Color.rgb(55, 59, 72)
                canvas.drawRoundRect(r, 10f, 10f, paint)
            }
        }
        paint.color = Color.WHITE
        paint.textSize = 18f
        canvas.drawText(p.name, r.left + 4f, r.top - 4f, paint)
    }

    private fun drawScrews(canvas: Canvas) {
        for (i in screwPoints.indices) {
            val (x, y) = screwPoints[i]
            paint.color = if (i < screwsDone) Color.rgb(38, 38, 46) else Color.rgb(191, 191, 204)
            canvas.drawCircle(x, y, 16f, paint)
            if (i >= screwsDone) {
                paint.color = Color.rgb(76, 76, 89)
                canvas.drawLine(x - 8f, y, x + 8f, y, stroke)
                canvas.drawLine(x, y - 8f, x, y + 8f, stroke)
            }
        }
    }

    private fun drawSolder(canvas: Canvas) {
        for (i in solderPoints.indices) {
            val (x, y) = solderPoints[i]
            paint.color = if (i < solderDone) Color.rgb(200, 160, 60) else Color.rgb(120, 120, 130)
            canvas.drawCircle(x, y, 10f, paint)
        }
    }

    private fun drawFlash(canvas: Canvas, w: Float, h: Float) {
        paint.color = Color.rgb(20, 90, 40)
        canvas.drawRoundRect(RectF(w * 0.20f, h * 0.20f, w * 0.55f, h * 0.55f), 8f, 8f, paint)
        paint.color = Color.WHITE
        paint.textSize = h * 0.05f
        canvas.drawText("ПРОШИТЬ ($flashCount/$flashNeed)", w * 0.22f, h * 0.65f, paint)
    }

    private fun drawWires(canvas: Canvas) {
        for (i in wirePoints.indices) {
            val (a, b) = wirePoints[i]
            paint.color = Color.rgb(120, 120, 130)
            canvas.drawCircle(a.first, a.second, 8f, paint)
            canvas.drawCircle(b.first, b.second, 8f, paint)
            if (i < wireDone) {
                paint.color = Color.rgb(200, 60, 60)
                canvas.drawLine(a.first, a.second, b.first, b.second, stroke)
            }
        }
    }

    private fun drawCable(canvas: Canvas, w: Float, h: Float) {
        val ax = w * 0.30f; val ay = h * 0.35f
        val bx = w * 0.48f; val by = h * 0.45f
        paint.color = Color.rgb(120, 120, 130)
        canvas.drawCircle(ax, ay, 10f, paint)
        canvas.drawCircle(bx, by, 10f, paint)
        if (cableConnected) {
            paint.color = Color.rgb(60, 160, 200)
            canvas.drawLine(ax, ay, bx, by, stroke)
        }
    }

    private fun drawLatches(canvas: Canvas, w: Float, h: Float) {
        val pts = listOf(
            Pair(w * 0.26f, h * 0.30f),
            Pair(w * 0.46f, h * 0.30f)
        )
        for (i in 0 until latchCount) {
            paint.color = if (i < latchesDone) Color.rgb(80, 200, 100) else Color.rgb(200, 160, 60)
            canvas.drawCircle(pts[i].first, pts[i].second, 16f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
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
                lastX = x; lastY = y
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
                lastX = x; lastY = y
            }
            MotionEvent.ACTION_UP -> {
                if (dragIndex >= 0) {
                    val p = parts[dragIndex]
                    tryPlace(p)
                    dragIndex = -1
                } else {
                    handleMiniUp(x, y)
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
                    if (hypot(x - sx, y - sy) < 24f) {
                        screwsDone++
                        if (screwsDone >= screwCount) stage = Stage.SOLDER
                        invalidate()
                    }
                }
            }
            Stage.FLASH -> {
                if (x in width * 0.20f..width * 0.55f && y in height * 0.60f..height * 0.72f) {
                    flashCount++
                    if (flashCount >= flashNeed) stage = Stage.BATTERY_DRAG
                    invalidate()
                }
            }
            Stage.SCREEN_CABLE -> {
                val ax = width * 0.30f; val ay = height * 0.35f
                if (hypot(x - ax, y - ay) < 24f) {
                    cableConnected = true
                    stage = Stage.BUTTONS
                    invalidate()
                }
            }
            Stage.TOP_COVER_LATCH -> {
                val pts = listOf(
                    Pair(width * 0.26f, height * 0.30f),
                    Pair(width * 0.46f, height * 0.30f)
                )
                for (i in 0 until latchCount) {
                    if (hypot(x - pts[i].first, y - pts[i].second) < 24f) {
                        latchesDone++
                        if (latchesDone >= latchCount) stage = Stage.DONE
                        invalidate()
                    }
                }
            }
            Stage.WIRES -> {
                for (i in wirePoints.indices) {
                    if (i < wireDone) continue
                    val (a, _) = wirePoints[i]
                    if (hypot(x - a.first, y - a.second) < 24f) {
                        activeWire = i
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
                    if (hypot(x - sx, y - sy) < 24f) {
                        solderDone++
                        if (solderDone >= solderCount) stage = Stage.FLASH
                        invalidate()
                    }
                }
            }
            Stage.WIRES -> {
                if (activeWire >= 0) {
                    val (_, b) = wirePoints[activeWire]
                    if (hypot(x - b.first, y - b.second) < 24f) {
                        wireDone++
                        activeWire = -1
                        if (wireDone >= wireCount) stage = Stage.SCREEN_DRAG
                        invalidate()
                    }
                }
            }
            else -> {}
        }
    }

    private fun handleMiniUp(x: Float, y: Float) {
        activeWire = -1
    }

    private fun tryPlace(p: DragPart) {
        val w = width.toFloat()
        val h = height.toFloat()
        val target = RectF(w * 0.12f, h * 0.20f, w * 0.60f, h * 0.58f)
        if (p.x + p.w / 2 in target.left..target.right && p.y + p.h / 2 in target.top..target.bottom) {
            val ids = currentDragIds(stage)
            p.placed = true
            val remaining = parts.filter { it.id in ids && !it.placed }
            if (remaining.isEmpty()) {
                when (stage) {
                    Stage.BACK_COVER_DRAG -> stage = Stage.BOARD_DRAG
                    Stage.BOARD_DRAG -> stage = Stage.BOARD_SCREW
                    Stage.BATTERY_DRAG -> stage = Stage.WIRES
                    Stage.SCREEN_DRAG -> stage = Stage.SCREEN_CABLE
                    Stage.BUTTONS -> stage = Stage.TOP_COVER_DRAG
                    Stage.TOP_COVER_DRAG -> stage = Stage.TOP_COVER_LATCH
                    else -> {}
                }
            }
        }
        layoutParts()
    }
}
