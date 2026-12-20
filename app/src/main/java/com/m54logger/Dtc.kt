package com.m54logger

/** Codes défaut : lecture, effacement, traduction. */
object Dtc {

    /** Réponse mode 03/07 -> liste de codes type "P0171". */
    fun parse(raw: String): List<String> {
        val s = raw.replace(" ", "").uppercase()
        val i = maxOf(s.indexOf("43"), s.indexOf("47"))
        if (i < 0) return emptyList()
        val hex = s.substring(i + 2)
        val out = ArrayList<String>()
        var k = 0
        while (k + 4 <= hex.length) {
            val chunk = hex.substring(k, k + 4)
            k += 4
            if (chunk == "0000" || !chunk.all { it.isDigit() || it in 'A'..'F' }) continue
            val a = chunk[0].digitToIntOrNull(16) ?: continue
            val b = chunk[1].digitToIntOrNull(16) ?: continue
            val c = chunk[2].digitToIntOrNull(16) ?: continue
            val d = chunk[3].digitToIntOrNull(16) ?: continue
            val letter = when (a shr 2) { 0 -> "P"; 1 -> "C"; 2 -> "B"; 3 -> "U"; else -> "P" }
            val code = "%s%X%X%X%X".format(letter, a and 3, b, c, d)
            if (code !in out) out.add(code)
        }
        return out
    }

    /** Nombre de défauts annoncé par le calculateur (premier octet = compte). */
    fun count(raw: String): Int? {
        val s = raw.replace(" ", "").uppercase()
        val i = maxOf(s.indexOf("43"), s.indexOf("47"))
        if (i < 0) return null
        val hex = s.substring(i + 2)
        if (hex.length < 2) return null
        return hex.substring(0, 2).toIntOrNull(16)
    }

    fun isMilOn(raw: String): Boolean? {
        val s = raw.replace(" ", "").uppercase()
        val i = s.indexOf("4101")
        if (i < 0 || s.length < i + 6) return null
        val a = s.substring(i + 4, i + 6).toIntOrNull(16) ?: return null
        return (a and 0x80) != 0
    }

    /** Traduction française des codes génériques les plus courants. */
    private val dict = mapOf(
        "P0100" to "Débitmètre d'air — circuit défaillant",
        "P0101" to "Débitmètre d'air — plage/performance",
        "P0102" to "Débitmètre d'air — signal trop faible",
        "P0103" to "Débitmètre d'air — signal trop élevé",
        "P0110" to "Capteur de température d'air — circuit",
        "P0115" to "Capteur de température liquide — circuit",
        "P0116" to "Température liquide — plage/performance",
        "P0117" to "Température liquide — signal trop faible",
        "P0118" to "Température liquide — signal trop élevé",
        "P0120" to "Capteur de position papillon — circuit",
        "P0121" to "Position papillon — plage/performance",
        "P0125" to "Température insuffisante pour la régulation en boucle fermée",
        "P0130" to "Sonde O2 banc 1 amont — circuit",
        "P0131" to "Sonde O2 banc 1 amont — tension basse",
        "P0132" to "Sonde O2 banc 1 amont — tension haute",
        "P0133" to "Sonde O2 banc 1 amont — réponse lente",
        "P0135" to "Chauffage sonde O2 banc 1 amont — circuit",
        "P0136" to "Sonde O2 banc 1 aval — circuit",
        "P0141" to "Chauffage sonde O2 banc 1 aval — circuit",
        "P0150" to "Sonde O2 banc 2 amont — circuit",
        "P0151" to "Sonde O2 banc 2 amont — tension basse",
        "P0153" to "Sonde O2 banc 2 amont — réponse lente",
        "P0155" to "Chauffage sonde O2 banc 2 amont — circuit",
        "P0170" to "Correction carburant banc 1 — défaut",
        "P0171" to "Mélange trop pauvre — banc 1",
        "P0172" to "Mélange trop riche — banc 1",
        "P0174" to "Mélange trop pauvre — banc 2",
        "P0175" to "Mélange trop riche — banc 2",
        "P0201" to "Injecteur cylindre 1 — circuit",
        "P0202" to "Injecteur cylindre 2 — circuit",
        "P0203" to "Injecteur cylindre 3 — circuit",
        "P0204" to "Injecteur cylindre 4 — circuit",
        "P0205" to "Injecteur cylindre 5 — circuit",
        "P0206" to "Injecteur cylindre 6 — circuit",
        "P0300" to "Ratés d'allumage — plusieurs cylindres",
        "P0301" to "Ratés d'allumage — cylindre 1",
        "P0302" to "Ratés d'allumage — cylindre 2",
        "P0303" to "Ratés d'allumage — cylindre 3",
        "P0304" to "Ratés d'allumage — cylindre 4",
        "P0305" to "Ratés d'allumage — cylindre 5",
        "P0306" to "Ratés d'allumage — cylindre 6",
        "P0325" to "Capteur de cliquetis banc 1 — circuit",
        "P0335" to "Capteur de position vilebrequin — circuit",
        "P0340" to "Capteur d'arbre à cames — circuit",
        "P0351" to "Bobine cylindre 1 — circuit primaire",
        "P0352" to "Bobine cylindre 2 — circuit primaire",
        "P0353" to "Bobine cylindre 3 — circuit primaire",
        "P0354" to "Bobine cylindre 4 — circuit primaire",
        "P0355" to "Bobine cylindre 5 — circuit primaire",
        "P0356" to "Bobine cylindre 6 — circuit primaire",
        "P0400" to "Recirculation des gaz d'échappement (EGR) — débit",
        "P0411" to "EGR — débit incorrect détecté",
        "P0420" to "Rendement du catalyseur banc 1 — sous le seuil",
        "P0430" to "Rendement du catalyseur banc 2 — sous le seuil",
        "P0440" to "Circuit de récupération des vapeurs — défaut",
        "P0442" to "Fuite vapeurs carburant — petite fuite",
        "P0444" to "Électrovanne canister — circuit ouvert",
        "P0455" to "Fuite vapeurs carburant — grosse fuite",
        "P0500" to "Capteur de vitesse véhicule — circuit",
        "P0505" to "Régulation de ralenti — défaut",
        "P0507" to "Ralenti trop élevé",
        "P0600" to "Liaison série — défaut",
        "P0601" to "Mémoire interne du calculateur — somme de contrôle",
        "P1128" to "Adaptation multiplicité banc 1 — limite atteinte (typique mélange pauvre/E85)",
        "P1130" to "Adaptation multiplicité banc 2 — limite atteinte",
        "P1136" to "Adaptation additive banc 1 — limite atteinte",
        "P1137" to "Adaptation additive banc 2 — limite atteinte",
        "P1188" to "Contrôle de richesse banc 1 — dérive",
        "P1189" to "Contrôle de richesse banc 2 — dérive",
        "P1190" to "Sonde O2 aval (diagnostic) — signal",
        "P1384" to "Ratés détectés par le capteur de vilebrequin",
        "P1421" to "Système d'air secondaire — banc 1",
        "P1423" to "Système d'air secondaire — banc 1 débit",
        "P1519" to "Commande d'arbre à cames (VANOS) — performance",
        "P1520" to "Commande VANOS — circuit",
        "P1523" to "VANOS — position de référence",
        "P1550" to "Régulateur de vitesse — défaut",
        "P1619" to "Ventilateur moteur 1 — circuit de commande",
        "P1620" to "Thermostat à commande cartographique — circuit",
        "P1624" to "Ventilateur moteur 2 — circuit de commande"
    )

    fun describe(code: String): String =
        dict[code] ?: when (code.firstOrNull()) {
            'P' -> "Code moteur/transmission — description constructeur non répertoriée"
            'C' -> "Code châssis (ABS, direction) — description constructeur non répertoriée"
            'B' -> "Code carrosserie (airbag, confort) — description constructeur non répertoriée"
            'U' -> "Code réseau de communication — description constructeur non répertoriée"
            else -> "Code non répertorié"
        }
}
