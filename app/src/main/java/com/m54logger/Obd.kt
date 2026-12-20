package com.m54logger

class Pid(val key: String, val cmd: String, val label: String, val unit: String, val dec: (IntArray) -> Double)

object Pids {
    val RPM  = Pid("rpm",  "010C", "Régime",   "tr/min") { (it[0] * 256 + it[1]) / 4.0 }
    val LOAD = Pid("load", "0104", "Charge",   "%")      { it[0] * 100.0 / 255 }
    val IAT  = Pid("iat",  "010F", "IAT",      "°C")     { it[0] - 40.0 }
    val ECT  = Pid("ect",  "0105", "ECT",      "°C")     { it[0] - 40.0 }
    val MAF  = Pid("maf",  "0110", "MAF",      "g/s")    { (it[0] * 256 + it[1]) / 100.0 }
    val TPS  = Pid("tps",  "0111", "Papillon", "%")      { it[0] * 100.0 / 255 }
    val ADV  = Pid("adv",  "010E", "Avance",   "°")      { it[0] / 2.0 - 64 }
    val SPD  = Pid("spd",  "010D", "Vitesse",  "km/h")   { it[0].toDouble() }
    // Adaptations carburant : le coeur du suivi E85
    val STFT = Pid("stft", "0106", "STFT",     "%")      { (it[0] - 128) * 100.0 / 128 }
    val LTFT = Pid("ltft", "0107", "LTFT",     "%")      { (it[0] - 128) * 100.0 / 128 }
    val LAMB = Pid("lamb", "0124", "Lambda",   "λ")      { (it[0] * 256 + it[1]) / 32768.0 }
    val EQV  = Pid("eqv",  "0144", "Consigne λ","λ")     { (it[0] * 256 + it[1]) / 32768.0 }

    val BASIC    = listOf(RPM, LOAD, ECT, IAT)
    val E85      = listOf(RPM, LOAD, STFT, LTFT, LAMB, ECT)
    val EXTENDED = listOf(RPM, LOAD, MAF, TPS, ADV, SPD, STFT, LTFT, IAT, ECT)

    fun parse(p: Pid, raw: String): Double? {
        val s = raw.replace(" ", "").uppercase()
        val head = "41" + p.cmd.substring(2)
        val i = s.indexOf(head)
        if (i < 0) return null
        val hex = s.substring(i + 4)
        val n = when (p.cmd) { "010C", "0110", "0124", "0144" -> 2; else -> 1 }
        if (hex.length < n * 2) return null
        return try { p.dec(IntArray(n) { hex.substring(it * 2, it * 2 + 2).toInt(16) }) } catch (e: Exception) { null }
    }
}

/** ESTIMATION du couple : charge x courbe pleine charge. Pas une mesure. */
object TorqueModel {
    var curve = mutableListOf(
        1000 to 220.0, 1500 to 260.0, 2000 to 285.0, 3000 to 295.0, 3500 to 300.0,
        4500 to 300.0, 5500 to 285.0, 6000 to 270.0, 6500 to 245.0
    )
    fun fullLoad(rpm: Double): Double {
        if (rpm <= curve.first().first) return curve.first().second
        if (rpm >= curve.last().first)  return curve.last().second
        for (i in 0 until curve.size - 1) {
            val (r0, t0) = curve[i]; val (r1, t1) = curve[i + 1]
            if (rpm >= r0 && rpm <= r1) return t0 + (t1 - t0) * (rpm - r0) / (r1 - r0)
        }
        return curve.last().second
    }
    fun nm(rpm: Double, loadPct: Double) = fullLoad(rpm) * (loadPct / 100.0)
    fun ch(rpm: Double, nm: Double) = nm * rpm / 7121.0
}

/** Interprétation des adaptations pour le suivi E85. */
object E85 {
    fun verdict(ltft: Double?): Pair<String, Int> {
        if (ltft == null) return "adaptations indisponibles" to 0xFF9E9E9E.toInt()
        return when {
            ltft > 32  -> "SATURATION : mélange trop pauvre, E85 non compensé" to 0xFFFF5252.toInt()
            ltft > 25  -> "Riche en E85 : proche de la limite de correction"   to 0xFFFFB300.toInt()
            ltft > 12  -> "Compensation E85 en cours"                          to 0xFF4CAF50.toInt()
            ltft > -8  -> "Mélange nominal (essence)"                          to 0xFF8BC34A.toInt()
            else       -> "Correction négative : mélange riche"                to 0xFF29B6F6.toInt()
        }
    }
}
