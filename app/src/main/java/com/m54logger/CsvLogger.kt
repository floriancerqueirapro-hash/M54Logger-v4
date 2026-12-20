package com.m54logger

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class CsvLogger(ctx: Context, private val keys: List<String>, private val labels: List<String>) {
    val file: File
    private val w: java.io.BufferedWriter
    private val t0 = System.currentTimeMillis()

    init {
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val name = "log_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".csv"
        file = File(dir, name)
        w = file.bufferedWriter()
        w.write("t_ms," + keys.joinToString(",") + ",nm_est,ch_est\n")
    }
    fun write(v: Map<String, Double>, nm: Double?, ch: Double?) {
        val row = keys.joinToString(",") { v[it]?.let { x -> "%.2f".format(Locale.US, x) } ?: "" }
        val n = nm?.let { "%.1f".format(Locale.US, it) } ?: ""
        val c = ch?.let { "%.1f".format(Locale.US, it) } ?: ""
        w.write("${System.currentTimeMillis() - t0},$row,$n,$c\n")
    }
    fun close() { try { w.flush(); w.close() } catch (_: Exception) {} }
}
