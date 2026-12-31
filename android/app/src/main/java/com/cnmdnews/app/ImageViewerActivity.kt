package com.cnmdnews.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Matrix
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.ImageView
import android.widget.Toast

/** 图片放大查看: 双指缩放、双击放大/还原、单击关闭。 */
class ImageViewerActivity : Activity() {
    private lateinit var iv: ImageView
    private val matrix = Matrix()
    private var scale = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        iv = ImageView(this).apply {
            setBackgroundColor(Color.BLACK)
            scaleType = ImageView.ScaleType.MATRIX
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        }
        setContentView(iv)
        val url = intent.getStringExtra("url") ?: ""
        if (url.isEmpty()) { finish(); return }
        // 用户主动点开查看, 不受无图模式限制
        ImageLoader.fetch(url) { bmp ->
            if (bmp == null) {
                Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                iv.setImageBitmap(bmp)
                fitCenter(bmp.width, bmp.height)
            }
        }
        val scaleDetector = ScaleGestureDetector(this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    val factor = d.scaleFactor
                    val newScale = (scale * factor).coerceIn(0.5f, 5f)
                    val applied = newScale / scale
                    scale = newScale
                    matrix.postScale(applied, applied, d.focusX, d.focusY)
                    iv.imageMatrix = matrix
                    return true
                }
            })
        val gesture = GestureDetector(this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    finish(); return true
                }
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val target = if (scale > 1.2f) 1f else 2.5f
                    val factor = target / scale
                    scale = target
                    matrix.postScale(factor, factor, e.x, e.y)
                    iv.imageMatrix = matrix
                    return true
                }
                override fun onScroll(e1: MotionEvent?, e2: MotionEvent,
                                      dx: Float, dy: Float): Boolean {
                    if (scale > 1f) {
                        matrix.postTranslate(-dx, -dy)
                        iv.imageMatrix = matrix
                    }
                    return true
                }
            })
        iv.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            gesture.onTouchEvent(event)
            true
        }
    }

    private fun fitCenter(bmpW: Int, bmpH: Int) {
        iv.post {
            val vw = iv.width.toFloat(); val vh = iv.height.toFloat()
            if (vw == 0f || vh == 0f) return@post
            val s = minOf(vw / bmpW, vh / bmpH)
            matrix.reset()
            matrix.postScale(s, s)
            matrix.postTranslate((vw - bmpW * s) / 2, (vh - bmpH * s) / 2)
            scale = 1f
            iv.imageMatrix = matrix
        }
    }
}
