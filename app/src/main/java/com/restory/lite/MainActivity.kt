package com.restory.lite

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GameView(this))
    }
}

data class Part(
    val id: String,
    val name: String,
    var x: Float,
    var y: Float,
    val w: Float,
    val h: Float,
    var placed: Boolean = false,
    var dragging: Boolean = false
)

class GameView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val parts = mutableListOf<Part>()
    private var currentStep = 0
    private val stepOrder = listOf("case", "screen", "board", "wires", "cover")
    private var dragIndex = -1
    private var dragDx = 0f
    private var dragDy = 0f

    private val stepsText = listOf(
        "Шаг 1: Перетащи КОРПУС на стол",
        "Шаг 2: Установи ЭКРАН в корпус",
        "Шаг 3: Положи ПЛАТУ внутрь",
        "Шаг 4: Подключи ПРОВОДА",
        "Шаг 5: Закрой КРЫШКОЙ"
    )

    init {
        // Детали в панели справа (будут перемещены при drag)
        parts.add(Part("case", "КОРПУС", 0f, 0f, 180f, 100f))
        parts.add(Part("screen", "ЭКРАН", 0f, 0f, 120f, 70f))
        parts.add(Part("board", "ПЛАТА", 0f, 0f, 130f, 80f))
        parts.add(Part("wires", "ПРОВОДА", 0f, 0f, 100f, 40f))
        parts.add(Part("cover", "КРЫШКА", 0f, 0f, 180f, 60f))
    }

    private fun layoutParts() {
        val w = width.toFloat()
        val h = height.toFloat()
        val panelLeft = w * 0.72f
        val startY = h * 0.20f
        val gap = h * 0.13f

        val unplaced = parts.filter { !it.placed }
        for ((i, p) in unplaced.withIndex()) {
            p.x = panelLeft + (w * 0.02f)
            p.y = startY + i * gap
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutParts()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.rgb(18, 20, 26))

        // Стол
        paint.color = Color.rgb(64, 51, 38)
        canvas.drawRect(0f, h * 0.62f, w, h, paint)

        // Верстак (зона сборки)
        paint.color = Color.rgb(28, 31, 40)
        canvas.drawRect(w * 0.02f, h * 0.04f, w * 0.68f, h * 0.58f, paint)

        // Панель деталей
        paint.color = Color.rgb(38, 42, 55)
        canvas.drawRect(w * 0.70f, h * 0.04f, w * 0.98f, h * 0.96f, paint)

        // Надписи
        paint.color = Color.WHITE
        paint.textSize = h * 0.055f
        canvas.drawText("СТОЛ", w * 0.04f, h * 0.96f, paint)
        canvas.drawText("ДЕТАЛИ", w * 0.72f, h * 0.10f, paint)

        // Подсказка шага
        paint.color = Color.rgb(180, 190, 210)
        paint.textSize = h * 0.04f
        canvas.drawText(stepsText[currentStep], w * 0.04f, h * 0.12f, paint)

        // Рисуем детали: сначала неразмещённые, потом размещённые
        for (p in parts) {
            if (!p.placed) drawPart(canvas, p)
        }
        for (p in parts) {
            if (p.placed) drawPart(canvas, p)
        }
    }

    private fun drawPart(canvas: Canvas, p: Part) {
        val rect = RectF(p.x, p.y, p.x + p.w, p.y + p.h)
        when (p.id) {
            "case" -> {
                paint.color = Color.rgb(70, 74, 86)
                canvas.drawRoundRect(rect, 10f, 10f, paint)
                paint.color = Color.rgb(35, 38, 45)
                canvas.drawRoundRect(RectF(rect.left + 8f, rect.top + 8f, rect.right - 8f, rect.bottom - 8f), 6f, 6f, paint)
                if (p.placed) {
                    // экран-заглушка
                    paint.color = Color.rgb(15, 20, 30)
                    canvas.drawRect(rect.left + 20f, rect.top + 15f, rect.right - 20f, rect.bottom - 25f, paint)
                    // кнопки-подсказки
                    paint.color = Color.rgb(90, 90, 100)
                    canvas.drawCircle(rect.left + 25f, rect.bottom - 18f, 8f, paint)
                    canvas.drawCircle(rect.right - 25f, rect.bottom - 18f, 8f, paint)
                }
            }
            "screen" -> {
                paint.color = Color.rgb(10, 20, 35)
                canvas.drawRoundRect(rect, 6f, 6f, paint)
                paint.color = Color.rgb(60, 90, 120)
                canvas.drawRoundRect(RectF(rect.left + 4f, rect.top + 4f, rect.right - 4f, rect.bottom - 4f), 4f, 4f, stroke)
            }
            "board" -> {
                paint.color = Color.rgb(20, 90, 40)
                canvas.drawRoundRect(rect, 4f, 4f, paint)
                paint.color = Color.rgb(200, 200, 80)
                canvas.drawRect(rect.left + 10f, rect.top + 10f, rect.left + 30f, rect.top + 30f, paint)
                canvas.drawRect(rect.right - 30f, rect.top + 10f, rect.right - 10f, rect.top + 30f, paint)
                paint.color = Color.rgb(80, 80, 90)
                canvas.drawCircle(rect.centerX(), rect.bottom - 12f, 8f, paint)
            }
            "wires" -> {
                paint.color = Color.rgb(200, 60, 60)
                canvas.drawLine(rect.left, rect.top + 10f, rect.right, rect.top + 10f, stroke)
                paint.color = Color.rgb(60, 160, 200)
                canvas.drawLine(rect.left, rect.top + 20f, rect.right, rect.top + 20f, stroke)
                paint.color = Color.rgb(220, 200, 60)
                canvas.drawLine(rect.left, rect.top + 30f, rect.right, rect.top + 30f, stroke)
            }
            "cover" -> {
                paint.color = Color.rgb(50, 54, 66)
                canvas.drawRoundRect(rect, 8f, 8f, paint)
                paint.color = Color.rgb(90, 94, 110)
                canvas.drawRoundRect(RectF(rect.left + 6f, rect.top + 6f, rect.right - 6f, rect.bottom - 6f), 4f, 4f, stroke)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                for (i in parts.indices.reversed()) {
                    val p = parts[i]
                    if (p.placed) continue
                    if (x >= p.x && x <= p.x + p.w && y >= p.y && y <= p.y + p.h) {
                        dragIndex = i
                        dragDx = x - p.x
                        dragDy = y - p.y
                        break
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragIndex >= 0) {
                    val p = parts[dragIndex]
                    p.x = x - dragDx
                    p.y = y - dragDy
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragIndex >= 0) {
                    val p = parts[dragIndex]
                    tryPlace(p)
                    dragIndex = -1
                    invalidate()
                }
            }
        }
        return true
    }

    private fun tryPlace(p: Part) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Целевая зона — стол слева
        if (p.x < w * 0.6f && p.y > h * 0.2f) {
            if (stepOrder.getOrNull(currentStep) == p.id) {
                p.placed = true
                currentStep++
                layoutParts()
                if (currentStep >= stepOrder.size) currentStep = stepOrder.size - 1
            } else {
                layoutParts() // вернуть на место, если не тот шаг
            }
        } else {
            layoutParts()
        }
    }
}
