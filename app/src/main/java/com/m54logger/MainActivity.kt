package com.m54logger

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var hud: LinearLayout
    private lateinit var e85Bar: TextView
    private lateinit var est: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnLog: Button
    private lateinit var btnMode: Button
    private lateinit var btnShare: Button
    private lateinit var btnDiag: Button
    private lateinit var warn: TextView

    private val cards = HashMap<String, Pair<TextView, TextView>>()
    @Volatile private var running = false
    @Volatile private var logging = false
    @Volatile private var mode = 0 // 0 basique, 1 E85, 2 étendu
    @Volatile private var lastFile: File? = null
    @Volatile private var dtcCount = -1
    private var worker: Thread? = null

    private val modes = listOf("Basique", "E85", "Étendu")
    private fun pids() = when (mode) { 1 -> Pids.E85; 2 -> Pids.EXTENDED; else -> Pids.BASIC }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestPermissions(arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION), 1)
        setContentView(buildUi())
    }

    // ---------- UI ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun card(key: String, label: String, unit: String): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(0xFF13161A.toInt())
                setStroke(dp(1), 0xFF2A3038.toInt())
            }
        }
        val v = TextView(this).apply {
            text = "--"; setTextColor(Color.WHITE); textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val l = TextView(this).apply {
            text = label; setTextColor(0xFF8A939E.toInt()); textSize = 11f
            gravity = Gravity.CENTER; letterSpacing = 0.08f
        }
        val u = TextView(this).apply {
            text = unit; setTextColor(0xFF5C6672.toInt()); textSize = 10f; gravity = Gravity.CENTER
        }
        box.addView(v); box.addView(l); box.addView(u)
        cards[key] = v to l
        return box
    }

    private fun tile(text: String, bg: Int, fg: Int, size: Float = 15f): Button =
        Button(this).apply {
            this.text = text
            setTextColor(fg); textSize = size
            isAllCaps = false
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(bg) }
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0A0C0F.toInt())
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        // barre d'état
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        status = TextView(this).apply {
            text = "Déconnecté"; setTextColor(0xFF8A939E.toInt()); textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        top.addView(status, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val logo = TextView(this).apply {
            text = "M54"; setTextColor(0xFFFF6D00.toInt()); textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.1f
        }
        top.addView(logo)
        root.addView(top)

        warn = TextView(this).apply {
            text = ""; setTextColor(0xFFFF5252.toInt()); textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            visibility = View.GONE; setPadding(0, dp(4), 0, dp(4))
        }
        root.addView(warn)

        // rangée des cartes
        hud = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(hud, LinearLayout.LayoutParams(-1, 0, 1f))

        // bandeau adaptations
        e85Bar = TextView(this).apply {
            text = "Adaptations : --"; setTextColor(0xFF8A939E.toInt()); textSize = 14f
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(0xFF13161A.toInt()) }
        }
        root.addView(e85Bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        est = TextView(this).apply {
            text = "ESTIMATION  -- Nm   -- ch   (modèle, non mesuré)"
            setTextColor(0xFFFFB300.toInt()); textSize = 15f
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(6))
        }
        root.addView(est)

        // barre de commandes
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        btnConnect = tile("Connecter", 0xFFFF6D00.toInt(), Color.BLACK, 16f)
        btnLog     = tile("Log OFF",  0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        btnMode    = tile("Mode : Basique", 0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        btnShare   = tile("Envoyer le log", 0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        btnDiag    = tile("Diagnostic", 0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        for (v in listOf(btnConnect, btnLog, btnMode, btnDiag, btnShare))
            bar.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        root.addView(bar)

        btnConnect.setOnClickListener { if (running) stop() else pickDevice() }
        btnLog.setOnClickListener {
            logging = !logging
            btnLog.text = if (logging) "Log ON" else "Log OFF"
            btnLog.setBackgroundColorCompat(if (logging) 0xFFD32F2F.toInt() else 0xFF1E2429.toInt())
        }
        btnMode.setOnClickListener {
            mode = (mode + 1) % 3
            btnMode.text = "Mode : ${modes[mode]}"
        }
        btnShare.setOnClickListener { shareLast() }
        btnDiag.setOnClickListener {
            if (!running) { Toast.makeText(this, "Connecte-toi d'abord", Toast.LENGTH_SHORT).show() }
            else startActivity(Intent(this, DiagActivity::class.java))
        }
        return root
    }

    private fun Button.setBackgroundColorCompat(c: Int) {
        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(c) }
    }

    private fun rebuildCards() {
        hud.removeAllViews(); cards.clear()
        for (p in pids()) hud.addView(card(p.key, p.label, p.unit),
            LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(6) })
        ui { e85Bar.visibility = if (mode == 1 || mode == 2) View.VISIBLE else View.GONE }
    }

    // ---------- partage du log ----------
    private fun shareLast() {
        val f = lastFile
        if (f == null || !f.exists()) {
            Toast.makeText(this, "Aucun log enregistré pour l'instant", Toast.LENGTH_LONG).show(); return
        }
        try {
            val uri: Uri = FileProvider.getUriForFile(this, "com.m54logger.fileprovider", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "Log M54 - ${f.name}")
                putExtra(Intent.EXTRA_TEXT, "Log de roulage M54 Logger.\nRégime, charge, adaptations lambda, températures.")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "Envoyer le log via"))
        } catch (e: Exception) {
            Toast.makeText(this, "Partage impossible : ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ---------- connexion ----------
    private fun pickDevice() {
        val ad = BluetoothAdapter.getDefaultAdapter()
        if (ad == null || !ad.isEnabled) { status.text = "Active le Bluetooth"; return }
        val devs = try { ad.bondedDevices.toList() } catch (e: SecurityException) {
            status.text = "Permission Bluetooth refusée"; return
        }
        if (devs.isEmpty()) {
            status.text = "Appaire d'abord l'ELM327 (code 1234 ou 0000) dans les réglages Bluetooth"
            return
        }
        val names = devs.map { (it.name ?: "?") + "   " + it.address }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choisis l'ELM327").setItems(names) { _, i -> start(devs[i]) }.show()
    }

    private fun start(d: BluetoothDevice) {
        running = true
        btnConnect.text = "Déconnecter"
        worker = Thread { loop(d) }.also { it.start() }
    }

    private fun stop() {
        running = false
        btnConnect.text = "Connecter"
    }

    private fun ui(f: () -> Unit) = runOnUiThread(f)

    // ---------- boucle principale ----------
    private fun loop(d: BluetoothDevice) {
        var attempt = 0
        while (running) {
            val elm = ElmClient(d)
            var csv: CsvLogger? = null
            try {
                ui { status.text = "Connexion à l'ELM327..." }
                elm.connect()
                attempt = 0
                DiagActivity.device = d
                ui { status.text = "Connecté" }
                try { dtcCount = Dtc.parse(elm.cmd("03", 3000)).size } catch (_: Exception) {}

                var curMode = -1
                val last = HashMap<String, Double>()
                var fails = 0; var idx = 0; var count = 0
                var t0 = System.currentTimeMillis(); var hz = 0.0

                while (running) {
                    if (curMode != mode || csv == null) {
                        csv?.close()
                        curMode = mode
                        rebuildCards()
                        csv = CsvLogger(this, pids().map { it.key }, pids().map { it.label })
                        lastFile = csv.file
                        idx = 0
                    }
                    val list = pids()
                    val p = list[idx % list.size]; idx++
                    val v = Pids.parse(p, elm.cmd(p.cmd, 600))
                    if (v != null) { last[p.key] = v; fails = 0 }
                    else if (++fails > 12) throw RuntimeException("Trop d'échecs de lecture")

                    count++
                    if (idx % list.size == 0) {
                        val rpm = last["rpm"]; val ld = last["load"]
                        var nm: Double? = null; var ch: Double? = null
                        if (rpm != null && ld != null) {
                            nm = TorqueModel.nm(rpm, ld); ch = TorqueModel.ch(rpm, nm)
                        }
                        if (logging) csv.write(last, nm, ch)

                        val now = System.currentTimeMillis()
                        if (now - t0 > 2000) { hz = count * 1000.0 / (now - t0); count = 0; t0 = now }

                        val ltft = last["ltft"]
                        val (msg, col) = E85.verdict(ltft)
                        val stft = last["stft"]; val lamb = last["lamb"]
                        val barTxt = buildString {
                            append("STFT ")
                            append(stft?.let { "%+.1f%%".format(it) } ?: "--")
                            append("   LTFT ")
                            append(ltft?.let { "%+.1f%%".format(it) } ?: "--")
                            if (lamb != null) append("   λ %.3f".format(lamb))
                            append("   ·   ").append(msg)
                        }
                        val vals = HashMap(last)
                        val nmV = nm; val chV = ch
                        ui {
                            for (pk in pids()) {
                                val c = cards[pk.key] ?: continue
                                c.first.text = vals[pk.key]?.let { "%.1f".format(it) } ?: "--"
                            }
                            e85Bar.text = barTxt
                            e85Bar.setTextColor(col)
                            if (ltft != null && ltft > 32) {
                                warn.visibility = View.VISIBLE
                                warn.text = "⚠ LTFT > +32 % : la correction sature, mélange non compensé"
                            } else warn.visibility = View.GONE
                            est.text = if (nmV != null && chV != null)
                                "ESTIMATION  %.0f Nm   %.0f ch   (modèle, non mesuré)".format(nmV, chV)
                            else "ESTIMATION  -- Nm   -- ch   (modèle, non mesuré)"
                            status.text = "Connecté · %.1f req/s".format(hz) +
                                (if (logging) "  ·  ● REC  ${lastFile?.name ?: ""}" else "")
                        }
                    }
                }
            } catch (e: Exception) {
                attempt++
                val wait = minOf(10, 2 * attempt)
                val m = e.message ?: "erreur inconnue"
                ui { status.text = "Erreur : $m — nouvelle tentative dans ${wait}s" }
                try { Thread.sleep(wait * 1000L) } catch (_: InterruptedException) {}
            } finally { csv?.close(); elm.close() }
        }
        ui { status.text = "Déconnecté" }
    }
}

private fun TextView.setTextColor(c: Int) = this.setTextColor(c)
