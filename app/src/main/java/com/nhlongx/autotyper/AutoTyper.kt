package com.nhlongx.autotyper

import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

class AutoTyper(
    private val lines: List<String>,
    private val charDelayMs: Long,
    private val lineDelayMs: Long
) {

    private val handler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)

    private var lineIndex = 0
    private var charIndex = 0
    private var currentBuffer = StringBuilder()

    fun start() {
        if (lines.isEmpty()) return
        if (!running.compareAndSet(false, true)) return
        lineIndex = 0
        charIndex = 0
        currentBuffer = StringBuilder()
        tick()
    }

    fun stop() {
        running.set(false)
        handler.removeCallbacksAndMessages(null)
    }

    private fun tick() {
        if (!running.get()) return

        val svc = TyperAccessibilityService.instance
        if (svc == null) { schedule(charDelayMs); return }

        val node = svc.focusedEditable()
        if (node == null) {
            schedule(300)
            return
        }

        val line = lines[lineIndex]

        if (charIndex < line.length) {
            currentBuffer.append(line[charIndex])
            svc.typeChar(node, currentBuffer.toString())
            charIndex++
            schedule(charDelayMs)
        } else {
            svc.pressEnter(node)
            currentBuffer = StringBuilder()
            charIndex = 0
            lineIndex++
            if (lineIndex >= lines.size) lineIndex = 0
            schedule(lineDelayMs)
        }
    }

    private fun schedule(delay: Long) {
        handler.postDelayed({ tick() }, delay.coerceAtLeast(10))
    }
}
