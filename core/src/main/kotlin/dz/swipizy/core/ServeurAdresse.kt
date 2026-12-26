package dz.swipizy.core

import java.net.URI

/**
 * Adresse du serveur SWIPIZY. Le serveur de test tourne sur l'ordinateur du gérant (port 8095,
 * même Wi-Fi) ; plus tard le serveur ICOSNET en HTTPS. HTTP simple n'est accepté que pour une
 * adresse privée du réseau de la maison (10.x, 172.16-31.x, 192.168.x).
 */
object ServeurAdresse {
    const val PORT_PAR_DEFAUT = 8095

    /** "192.168.1.15:8095", "192.168.1.15" ou "http://192.168.1.15:8095/" → "http://192.168.1.15:8095" ; null si inutilisable. */
    fun normaliser(brut: String): String? {
        val texte = brut.trim().trimEnd('/')
        if (texte.isEmpty() || texte.length > 200 || texte.any { it.isWhitespace() }) return null
        val avecSchema = if (texte.contains("://")) texte else "http://$texte"
        val uri = try { URI(avecSchema) } catch (_: Exception) { return null }
        val schema = uri.scheme?.lowercase() ?: return null
        val hote = uri.host?.lowercase() ?: return null
        if (uri.rawUserInfo != null || !uri.rawPath.isNullOrEmpty() || uri.rawQuery != null || uri.rawFragment != null) return null
        val port = when {
            uri.port in 1..65535 -> uri.port
            uri.port == -1 && schema == "http" -> PORT_PAR_DEFAUT
            uri.port == -1 && schema == "https" -> -1
            else -> return null
        }
        return when (schema) {
            "http" -> if (estIpv4Privee(hote)) "http://$hote:$port" else null
            "https" -> if (port == -1) "https://$hote" else "https://$hote:$port"
            else -> null
        }
    }

    fun estIpv4Privee(hote: String): Boolean {
        val parties = hote.split('.')
        if (parties.size != 4) return false
        val n = parties.map { p -> if (p.isEmpty() || p.length > 3 || p.any { !it.isDigit() }) return false else p.toInt() }
        if (n.any { it > 255 }) return false
        return n[0] == 10 || (n[0] == 172 && n[1] in 16..31) || (n[0] == 192 && n[1] == 168)
    }
}
