package dz.swipizy.core

/** Montants en dinars, écrits comme en Algérie : « 2 750 DA » (espace fine insécable entre les milliers). */
object Dinars {
    private const val ESPACE = '\u202F'

    fun format(dzd: Int): String {
        val negatif = dzd < 0
        val chiffres = kotlin.math.abs(dzd.toLong()).toString()
        val groupes = chiffres.reversed().chunked(3).joinToString(ESPACE.toString()).reversed()
        return (if (negatif) "-" else "") + groupes + "\u00A0DA"
    }
}
