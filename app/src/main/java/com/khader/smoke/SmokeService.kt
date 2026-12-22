package com.khader.smoke

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.hypot
import android.view.WindowManager.LayoutParams as LP

class SmokeService : Service() {
  private var view: SmokeView? = null
  override fun onBind(i: Intent?) = null

  override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel("s", "Smoke", NotificationManager.IMPORTANCE_LOW))
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    startForeground(1, Notification.Builder(this, "s").setSmallIcon(android.R.drawable.star_on)
      .setContentTitle("إطار الدخان يعمل").setContentIntent(open).build())
    val wm = getSystemService(WindowManager::class.java)
    val lp = LP(LP.MATCH_PARENT, LP.MATCH_PARENT, LP.TYPE_APPLICATION_OVERLAY,
      LP.FLAG_NOT_FOCUSABLE or LP.FLAG_NOT_TOUCHABLE or LP.FLAG_LAYOUT_IN_SCREEN or LP.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT)
    lp.alpha = getSharedPreferences("s", 0).getInt("alpha", 70).coerceAtMost(80) / 100f
    if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = LP.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    if (Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
    val v = view
    if (v == null) view = SmokeView(this).also { it.reload(); wm.addView(it, lp) }
    else { v.reload(); wm.updateViewLayout(v, lp) }
    addBubble(wm)
    return START_STICKY
  }

  private var bubble: TextView? = null

  private fun addBubble(wm: WindowManager) {
    if (bubble != null) {
      // يبقى الزر فوق طبقة الدخان
      return
    }
    val d = resources.displayMetrics.density
    val lp = LP((56 * d).toInt(), (56 * d).toInt(), LP.TYPE_APPLICATION_OVERLAY, LP.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
    lp.gravity = Gravity.TOP or Gravity.LEFT
    lp.x = (8 * d).toInt(); lp.y = (220 * d).toInt()
    val b = TextView(this).apply { text = "🌀"; textSize = 28f; gravity = Gravity.CENTER; alpha = .75f }
    var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
    var storm = false; var moved = false
    val hold = Runnable { storm = true; view?.touch(dx, dy) }
    b.setOnTouchListener { _, e ->
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          dx = e.rawX; dy = e.rawY; sx = lp.x; sy = lp.y; storm = false; moved = false
          b.postDelayed(hold, 350)
        }
        MotionEvent.ACTION_MOVE ->
          if (storm) view?.touch(e.rawX, e.rawY)
          else if (moved || hypot(e.rawX - dx, e.rawY - dy) > 12 * d) {
            moved = true; b.removeCallbacks(hold)
            lp.x = sx + (e.rawX - dx).toInt(); lp.y = sy + (e.rawY - dy).toInt()
            wm.updateViewLayout(b, lp)
          }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { b.removeCallbacks(hold); view?.release() }
      }
      true
    }
    wm.addView(b, lp); bubble = b
  }

  override fun onDestroy() {
    bubble?.let { getSystemService(WindowManager::class.java).removeView(it) }
    bubble = null
    view?.let { getSystemService(WindowManager::class.java).removeView(it) }
    view = null
  }
}
