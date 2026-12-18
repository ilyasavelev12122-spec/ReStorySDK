package com.restory.lite

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GameView(this))
    }
}

class GameView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 28f
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.rgb(18, 20, 26))

        // Стол (нижняя часть)
        paint.color = Color.rgb(64, 51, 38)
        canvas.drawRect(0f, h * 0.62f, w, h, paint)

        // Верхняя часть — верстак/зона сборки
        paint.color = Color.rgb(28, 31, 40)
        canvas.drawRect(w * 0.02f, h * 0.04f, w * 0.68f, h * 0.58f, paint)

        // Панель деталей справа
        paint.color = Color.rgb(38, 42, 55)
        canvas.drawRect(w * 0.70f, h * 0.04f, w * 0.98f, h * 0.96f, paint)

        // Надписи
        paint.color = Color.WHITE
        paint.textSize = h * 0.055f

        canvas.drawText("СТОЛ", w * 0.04f, h * 0.96f, paint)
        canvas.drawText("ДЕТАЛИ", w * 0.72f, h * 0.10f, paint)

        // Список деталей
        val parts = listOf("КОРПУС", "ПЛАТА", "ПРОВОДА")
        paint.textSize = h * 0.045f
        for ((i, name) in parts.withIndex()) {
            val y = h * (0.20f + i * 0.12f)
            paint.color = Color.rgb(58, 64, 82)
            canvas.drawRect(w * 0.72f, y - h * 0.035f, w * 0.96f, y + h * 0.035f, paint)
            paint.color = Color.WHITE
            canvas.drawText(name, w * 0.74f, y + h * 0.015f, paint)
        }

        // Подсказка
        paint.color = Color.rgb(180, 190, 210)
        paint.textSize = h * 0.04f
        canvas.drawText("Демка: собери PortableStation", w * 0.04f, h * 0.12f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return true
    }
}
