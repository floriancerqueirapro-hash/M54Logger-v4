package com.m54logger

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class ElmClient(private val dev: BluetoothDevice) {
    private var sock: BluetoothSocket? = null
    private var inp: InputStream? = null
    private var out: OutputStream? = null

    @SuppressLint("MissingPermission")
    fun connect() {
        val s = dev.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"))
        s.connect()
        sock = s; inp = s.inputStream; out = s.outputStream
        cmd("ATZ", 3000)
        for (c in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")) cmd(c, 1500)
        cmd("0100", 8000)
    }

    fun cmd(c: String, timeoutMs: Long = 1000): String {
        val o = out ?: throw IllegalStateException("non connecté")
        val i = inp ?: throw IllegalStateException("non connecté")
        while (i.available() > 0) i.read()
        o.write((c + "\r").toByteArray()); o.flush()
        val sb = StringBuilder()
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (i.available() > 0) {
                val ch = i.read().toChar()
                if (ch == '>') break
                sb.append(ch)
            } else Thread.sleep(5)
        }
        return sb.toString().replace("\r", " ").replace("\n", " ").trim()
    }

    fun close() { try { sock?.close() } catch (_: Exception) {} }
}
