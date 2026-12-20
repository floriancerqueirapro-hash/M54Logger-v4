package com.m54logger

import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import android.app.AlertDialog

/** Ecran Diagnostic : lecture des DTC, effacement, traduction, copie. */
class DiagActivity : Activity() {

    companion object { var device: BluetoothDevice? = null }

    private lateinit var logView: TextView
    private lateinit var milView: TextView
    private lateinit var btnRead: Button
    private lateinit var btnClear: Button
    private lateinit var btnCopy: Button
    private val codesFound = ArrayList<String>()
    @Volatile private var busy = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(build())

        btnRead.setOnClickListener { run(false) }
        btnClear.setOnClickListener { confirmClear() }
        btnCopy.setOnClickListener { copyCodes() }
    }

    private fun tile(t: String, bg: Int, fg: Int): Button = Button(this).apply {
        text = t; setTextColor(fg); textSize = 16f; isAllCaps = false
        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(bg) }
        setPadding(dp(18), dp(10), dp(18), dp(10))
    }

    private fun build(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0A0C0F.toInt())
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        milView = TextView(this).apply {
            text = "Voyant moteur : --"; setTextColor(0xFF8A939E.toInt()); textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        root.addView(milView)

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRead  = tile("Lire les défauts", 0xFFFF6D00.toInt(), Color.BLACK)
        btnCopy  = tile("Copier les codes", 0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        btnClear = tile("Effacer", 0xFF1E2429.toInt(), 0xFFB8C1CC.toInt())
        for (v in listOf(btnRead, btnCopy, btnClear))
            bar.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        root.addView(bar)

        val sc = ScrollView(this).apply { setBackgroundColor(0xFF0A0C0F.toInt()) }
        logView = TextView(this).apply {
            setTextColor(0xFFCED6DF.toInt()); textSize = 15f
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(12), 0, 0)
            text = "Appuie sur « Lire les défauts ».\n\nMoteur tournant ou contact mis, ELM327 appairé."
        }
        sc.addView(logView)
        root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("Effacer les défauts ?")
            .setMessage("Efface les codes présents et en attente du calculateur moteur.\n\n" +
                "Note les codes avant : s'ils sont actifs, ils disparaîtront de l'affichage " +
                "et reviendront au prochain cycle de roulage.")
            .setPositiveButton("Effacer") { _, _ -> run(true) }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun copyCodes() {
        if (codesFound.isEmpty()) { Toast.makeText(this, "Aucun code à copier", Toast.LENGTH_SHORT).show(); return }
        val txt = codesFound.joinToString("\n") { "$it — ${Dtc.describe(it)}" }
        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("DTC M54", txt))
        Toast.makeText(this, "${codesFound.size} code(s) copié(s)", Toast.LENGTH_LONG).show()
    }

    private fun ui(f: () -> Unit) = runOnUiThread(f)

    private fun run(clear: Boolean) {
        val d = device
        if (d == null) { logView.text = "Reconnecte-toi depuis le tableau de bord d'abord."; return }
        if (busy) return
        busy = true
        btnRead.isEnabled = false; btnClear.isEnabled = false
        logView.text = if (clear) "Effacement en cours..." else "Lecture en cours..."

        Thread {
            val elm = ElmClient(d)
            val sb = StringBuilder()
            try {
                elm.connect()
                if (clear) {
                    val r = elm.cmd("04", 4000)
                    val ok = r.contains("44", ignoreCase = true) || r.contains("OK", ignoreCase = true)
                    sb.append(if (ok) "✔ Effacement demandé : le calculateur a confirmé.\n"
                              else "Réponse inattendue à l'effacement : $r\n")
                    Thread.sleep(1500)
                }

                val milRaw = elm.cmd("0101", 1200)
                val mil = Dtc.isMilOn(milRaw)
                ui {
                    milView.text = when (mil) {
                        true  -> "Voyant moteur : ALLUMÉ"
                        false -> "Voyant moteur : éteint"
                        null  -> "Voyant moteur : non lisible (${milRaw.take(24)})"
                    }
                    milView.setTextColor(if (mil == true) 0xFFFF5252.toInt() else 0xFF4CAF50.toInt())
                }

                val stored = Dtc.parse(elm.cmd("03", 3000))
                val pending = Dtc.parse(elm.cmd("07", 3000))

                codesFound.clear(); codesFound.addAll(stored)
                for (c in pending) if (c !in codesFound) codesFound.add(c)

                sb.append("── Défauts présents (mode 03) : ${stored.size} ──\n")
                if (stored.isEmpty()) sb.append("  aucun\n")
                else for (c in stored) sb.append("  $c\n      ${Dtc.describe(c)}\n")

                sb.append("\n── Défauts en attente (mode 07) : ${pending.size} ──\n")
                if (pending.isEmpty()) sb.append("  aucun\n")
                else for (c in pending) sb.append("  $c\n      ${Dtc.describe(c)}\n")

                sb.append("\nLe calculateur moteur (MS43) répond seul à ces requêtes.\n")
                sb.append("Les modules ABS, airbag, carrosserie et éclairage ne sont pas\n")
                sb.append("joignables via un ELM327 : leurs codes ne sortiront pas ici.")

                ui { logView.text = sb.toString() }
            } catch (e: Exception) {
                ui { logView.text = "Erreur : ${e.message}" }
            } finally {
                elm.close()
                busy = false
                ui { btnRead.isEnabled = true; btnClear.isEnabled = true }
            }
        }.start()
    }
}
