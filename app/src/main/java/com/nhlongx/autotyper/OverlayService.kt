package com.nhlongx.autotyper

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*
import android.view.WindowManager

class OverlayService : Service() {

    companion object {
        @Volatile var instance: OverlayService? = null
    }

    private lateinit var wm: WindowManager
    private lateinit var menuView: View
    private lateinit var collapsedView: View
    private var collapsed = false
    private var typer: AutoTyper? = null

    private var charDelay = 40L
    private var lineDelay = 800L
    private var lines: List<String> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        buildMenu()
    }

    private fun startForegroundNotification() {
        val ch = NotificationChannel(
            "overlay_ch", "overlay", NotificationManager.IMPORTANCE_LOW
        )
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(ch)

        val notif = Notification.Builder(this, "overlay_ch")
            .setContentTitle("Nhlongx 751")
            .setContentText("đang chạy")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notif, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notif)
        }
    }

    private fun overlayParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 120
            flags = flags or WindowManager.LayoutParams.FLAG_SECURE
        }
    }

    private fun buildMenu() {
        try {
            menuView = LayoutInflater.from(this).inflate(R.layout.overlay_menu, null)
            wm.addView(menuView, overlayParams())
            makeDraggable(menuView)
            wireMenu()
        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi tạo menu: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun wireMenu() {
        val pickBtn = menuView.findViewById<Button>(R.id.pickFileBtn)
        val delayBtn = menuView.findViewById<Button>(R.id.delayBtn)
        val delayLabel = menuView.findViewById<TextView>(R.id.delayLabel)
        val startBtn = menuView.findViewById<Button>(R.id.startBtn)
        val stopBtn = menuView.findViewById<Button>(R.id.stopBtn)
        val closeBtn = menuView.findViewById<Button>(R.id.closeBtn)

        pickBtn.setOnClickListener {
            val i = Intent(this, MainActivity::class.java).apply {
                action = "PICK_TXT"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(i)
        }

        delayBtn.setOnClickListener { showDelayDialog(delayLabel) }

        startBtn.setOnClickListener {
            if (lines.isEmpty()) {
                Toast.makeText(this, "chưa có file, bro", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            typer?.stop()
            typer = AutoTyper(lines, charDelay, lineDelay)
            typer?.start()
            Toast.makeText(this, "gõ...", Toast.LENGTH_SHORT).show()
        }

        stopBtn.setOnClickListener {
            typer?.stop()
            Toast.makeText(this, "dừng", Toast.LENGTH_SHORT).show()
        }

        closeBtn.setOnClickListener { collapse() }
    }

    private fun showDelayDialog(label: TextView) {
        val ctx = this
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 30, 40, 10)
        }
        val charInput = EditText(ctx).apply {
            hint = "delay ký tự (ms)"
            setText(charDelay.toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        val lineInput = EditText(ctx).apply {
            hint = "delay câu (ms)"
            setText(lineDelay.toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        layout.addView(charInput)
        layout.addView(lineInput)

        AlertDialog.Builder(ctx)
            .setTitle("Delay")
            .setView(layout)
            .setPositiveButton("ok") { _, _ ->
                charDelay = charInput.text.toString().toLongOrNull()?.coerceAtLeast(10) ?: 40
                lineDelay = lineInput.text.toString().toLongOrNull()?.coerceAtLeast(100) ?: 800
                label.text = "char: ${charDelay}ms | câu: ${lineDelay}ms"
            }
            .setNegativeButton("hủy", null)
            .show()
    }

    private fun collapse() {
        if (collapsed) return
        wm.removeView(menuView)
        collapsedView = LayoutInflater.from(this).inflate(R.layout.overlay_collapsed, null)
        collapsedView.setOnClickListener { expand() }
        wm.addView(collapsedView, overlayParams())
        makeDraggable(collapsedView)
        collapsed = true
    }

    private fun expand() {
        if (!collapsed) return
        wm.removeView(collapsedView)
        wm.addView(menuView, overlayParams())
        collapsed = false
    }

    fun loadLines(newLines: List<String>, name: String) {
        lines = newLines
        val fileLabel = menuView.findViewById<TextView>(R.id.fileNameLabel)
        fileLabel.text = "$name (${lines.size} câu)"
    }

    private fun makeDraggable(view: View) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragging = false
                    val p = v.layoutParams as WindowManager.LayoutParams
                    initialX = p.x
                    initialY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (dx > 12 || dy > 12) dragging = true
                    if (dragging) {
                        val p = v.layoutParams as WindowManager.LayoutParams
                        p.x = initialX + dx.toInt()
                        p.y = initialY + dy.toInt()
                        wm.updateViewLayout(v, p)
                        true
                    } else false
                }
                MotionEvent.ACTION_UP -> dragging
                else -> false
            }
        }
    }

    override fun onDestroy() {
        typer?.stop()
        instance = null
        if (::menuView.isInitialized) runCatching { wm.removeView(menuView) }
        if (::collapsedView.isInitialized) runCatching { wm.removeView(collapsedView) }
        super.onDestroy()
    }
}
