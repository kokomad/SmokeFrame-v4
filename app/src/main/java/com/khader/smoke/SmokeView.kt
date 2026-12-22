package com.khader.smoke

import android.content.Context
import android.graphics.*
import android.hardware.*
import android.view.Display
import android.view.View
import java.io.File
import kotlin.math.*
import kotlin.random.Random

val PICS = intArrayOf(R.drawable.p01, R.drawable.p02, R.drawable.p03, R.drawable.p04, R.drawable.p05, R.drawable.p06, R.drawable.p07, R.drawable.p08, R.drawable.p09, R.drawable.p10, R.drawable.p11, R.drawable.p12, R.drawable.p13)

class SmokeView(c: Context) : View(c), SensorEventListener {
  private val sensors = c.getSystemService(SensorManager::class.java)
  private var listening = false
  private val fast = FloatArray(3); private val slow = FloatArray(3)
  private var shake = 0f; private var sx = 0f; private var sy = 0f
  private val prefs = c.getSharedPreferences("s", 0)
  private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
  private val cols = 16; private val rows = 28
  private val verts = FloatArray((cols + 1) * (rows + 1) * 2)
  private var bmp: Bitmap? = null
  private var t = 0f
  private var fx = 0f; private var fy = 0f
  private var pressed = false; private var power = 0f; private var spin = 0f
  private var tint = Color.WHITE
  private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

  fun touch(rawX: Float, rawY: Float) {
    val o = IntArray(2); getLocationOnScreen(o)
    fx = rawX - o[0]; fy = rawY - o[1]; pressed = true
  }
  fun release() { pressed = false }

  fun reload() {
    val w = 540; val h = 1100
    val shape = prefs.getInt("shape", 0)
    val custom = File(context.filesDir, "custom")
    val src = when {
      shape >= 4 -> BitmapFactory.decodeResource(resources, PICS.getOrElse(shape - 4) { R.drawable.smoke })
      shape == 0 -> BitmapFactory.decodeResource(resources, R.drawable.smoke)
      shape == 3 && custom.exists() -> decode(custom)
      else -> draw(w, h, shape == 2)
    } ?: BitmapFactory.decodeResource(resources, R.drawable.smoke)
    val px = IntArray(w * h)
    Bitmap.createScaledBitmap(src, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
    val thick = prefs.getInt("thick", 30) / 100f
    val solid = shape == 5 || shape == 15 || shape == 16
    for (i in px.indices) {
      val x = i % w; val y = i / w
      val r = Color.red(px[i]); val g = Color.green(px[i]); val b = Color.blue(px[i])
      val l = maxOf(r, g, b)
      val d = minOf(x, w - 1 - x, y, h - 1 - y) / w.toFloat()
      val m = ((1 - d / thick) * 2).coerceIn(0f, 1f)
      px[i] = if (solid) Color.argb((255 * m).toInt(), r, g, b) else if (l == 0) 0 else Color.argb((l * m).toInt(), r * 255 / l, g * 255 / l, b * 255 / l)
    }
    var sr = 0L; var sg = 0L; var sb = 0L; var n = 0L
    for (c in px) if (Color.alpha(c) > 80) { sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); n++ }
    if (n > 0) tint = Color.rgb((sr / n).toInt(), (sg / n).toInt(), (sb / n).toInt())
    bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    paint.colorFilter = ColorMatrixColorFilter(hue(prefs.getInt("hue", 0).toFloat()))
    invalidate()
  }

  private fun decode(f: File): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, o)
    o.inSampleSize = maxOf(1, o.outWidth / 1080); o.inJustDecodeBounds = false
    return BitmapFactory.decodeFile(f.path, o)
  }

  // أشكال مولّدة: خيوط دخان أو سحب ناعمة على الحواف
  private fun draw(w: Int, h: Int, clouds: Boolean): Bitmap {
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b); cv.drawColor(Color.BLACK)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.maskFilter = BlurMaskFilter(if (clouds) 28f else 5f, BlurMaskFilter.Blur.NORMAL)
    val rnd = Random(7)
    repeat(if (clouds) 110 else 170) { i ->
      var x = rnd.nextFloat() * w; var y = rnd.nextFloat() * h
      when (i % 4) { 0 -> x = 0f; 1 -> x = w.toFloat(); 2 -> y = 0f; else -> y = h.toFloat() }
      p.color = if (rnd.nextBoolean()) Color.rgb(30, 170, 230) else Color.rgb(255, 130, 20)
      p.alpha = if (clouds) 90 else 130
      if (clouds) cv.drawCircle(x, y, 25f + rnd.nextFloat() * 60, p) else {
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f + rnd.nextFloat() * 6
        fun j() = rnd.nextFloat() * 240 - 120
        cv.drawPath(Path().apply { moveTo(x, y); cubicTo(x + j(), y + j(), x + j(), y + j(), x + j(), y + j()) }, p)
      }
    }
    return b
  }

  private fun hue(deg: Float): ColorMatrix {
    val a = Math.toRadians(deg.toDouble()); val c = cos(a).toFloat(); val s = sin(a).toFloat()
    val r = .213f; val g = .715f; val b = .072f
    return ColorMatrix(floatArrayOf(
      r + c * (1 - r) - s * r, g - c * g - s * g, b - c * b + s * (1 - b), 0f, 0f,
      r - c * r + s * .143f, g + c * (1 - g) + s * .14f, b - c * b - s * .283f, 0f, 0f,
      r - c * r - s * (1 - r), g - c * g + s * g, b + c * (1 - b) + s * b, 0f, 0f,
      0f, 0f, 0f, 1f, 0f))
  }

  override fun onDraw(canvas: Canvas) {
    val b = bmp ?: return
    val k = prefs.getInt("motion", 60) / 100f
    val amp = width * .035f * (1 + 2.5f * shake * k)
    var tx = fast[0] - slow[0]; var ty = slow[1] - fast[1]
    when (display?.rotation) {
      1 -> { val o = tx; tx = ty; ty = -o }
      2 -> { tx = -tx; ty = -ty }
      3 -> { val o = tx; tx = -ty; ty = o }
    }
    sx += ((tx * width * .025f * k).coerceIn(-width * .12f, width * .12f) - sx) * .12f
    sy += ((ty * width * .025f * k).coerceIn(-width * .12f, width * .12f) - sy) * .12f
    for (layer in 0..1) {
      var i = 0
      for (y in 0..rows) for (x in 0..cols) {
        val ph = t + layer * 2.6f
        verts[i++] = -amp + (width + 2 * amp) * x / cols + amp * sin(ph + y * .55f + x * .3f) + if (x == 0 || x == cols) 0f else sx * (1 + .4f * layer)
        verts[i++] = -amp + (height + 2 * amp) * y / rows + amp * cos(ph * .8f + x * .7f + y * .4f) + if (y == 0 || y == rows) 0f else sy * (1 + .4f * layer)
      }
      // انجذاب الدخان ودورانه حول الإصبع
      if (power > 0f) for (v in verts.indices step 2) {
        val dx = verts[v] - fx; val dy = verts[v + 1] - fy
        val f = power * exp(-hypot(dx, dy) / (width * .6f))
        val a = f * 2.2f
        verts[v] = fx + (dx * cos(a) - dy * sin(a)) * (1 - .6f * f)
        verts[v + 1] = fy + (dx * sin(a) + dy * cos(a)) * (1 - .6f * f)
      }
      paint.alpha = if (layer == 0) 255 else 130
      canvas.drawBitmapMesh(b, cols, rows, verts, 0, null, 0, paint)
    }
    if (power > 0f) tornado(canvas)
  }

  private fun tornado(cv: Canvas) {
    line.colorFilter = paint.colorFilter
    val u = width * power
    for (i in 0 until 36) {
      val k = i / 35f
      val r = u * (.04f + .22f * k)
      val x = fx + sin(spin * .4f + k * 6) * u * .05f * k
      val y = fy + u * .12f - k * u * .7f
      val start = (spin * (170 - 80 * k) + i * 67) % 360
      for (glow in 0..1) {
        line.color = tint
        line.strokeWidth = width * if (glow == 0) .04f else .008f
        line.alpha = ((if (glow == 0) 60 else 220) * power).toInt()
        cv.drawArc(x - r, y - r * .3f, x + r, y + r * .3f, start, 150f + 80 * k, false, line)
      }
    }
  }

  private fun listen(on: Boolean) {
    if (on == listening) return
    val a = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
    if (on) sensors.registerListener(this, a, SensorManager.SENSOR_DELAY_GAME) else {
      sensors.unregisterListener(this); fast.fill(0f); slow.fill(0f); shake = 0f
    }
    listening = on
  }

  override fun onAccuracyChanged(s: Sensor?, a: Int) {}
  override fun onSensorChanged(e: SensorEvent) {
    if (slow.all { it == 0f }) { e.values.copyInto(fast); e.values.copyInto(slow) }
    var jolt = 0f
    for (i in 0..2) {
      jolt += kotlin.math.abs(e.values[i] - fast[i])
      fast[i] += (e.values[i] - fast[i]) * .15f
      slow[i] += (fast[i] - slow[i]) * .02f
    }
    shake = maxOf(shake, ((jolt - 1.5f) / 15f).coerceIn(0f, 1f))
  }

  private val tick = object : Runnable {
    override fun run() {
      val on = display?.state != Display.STATE_OFF
      if (on) { t += prefs.getInt("speed", 40) / 500f * (1 + 3 * shake); shake *= .94f
        power = (power + if (pressed) .04f else -.03f).coerceIn(0f, 1f); spin += .25f; invalidate() }
      listen(on && prefs.getInt("motion", 60) > 0)
      postDelayed(this, if (on) 33 else 1000)
    }
  }
  override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
  override fun onDetachedFromWindow() { removeCallbacks(tick); listen(false); super.onDetachedFromWindow() }
}
