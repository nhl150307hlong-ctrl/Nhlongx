package com.nhlongx.autotyper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val pickRequest = 42
    private val notifRequest = 43

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Xin quyền thông báo cho Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), notifRequest)
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 80, 60, 60)
        }

        val overlayBtn = Button(this).apply {
            text = "bật overlay"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    ))
                } else {
                    try {
                        startService(Intent(this@MainActivity, OverlayService::class.java))
                        Toast.makeText(this@MainActivity, "overlay bật", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, "Lỗi bật overlay: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        val accBtn = Button(this).apply {
            text = "bật accessibility"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val pickBtn = Button(this).apply {
            text = "chọn file .txt"
            setOnClickListener {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                }
                startActivityForResult(i, pickRequest)
            }
        }

        root.addView(overlayBtn)
        root.addView(accBtn)
        root.addView(pickBtn)
        setContentView(root)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickRequest && resultCode == RESULT_OK) {
            data?.data?.let { uri -> readTxt(uri) }
        }
    }

    private fun readTxt(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                val lines = input.bufferedReader().readLines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                OverlayService.instance?.loadLines(lines, uri.lastPathSegment ?: "file.txt")
                Toast.makeText(this, "nạp ${lines.size} câu", Toast.LENGTH_SHORT).show()
            } ?: Toast.makeText(this, "đéo đọc được file", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
