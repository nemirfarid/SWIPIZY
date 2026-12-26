package dz.swipizy.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ce que le téléphone garde, sur le téléphone seulement : l'adresse du serveur, la session du
 * grossiste ou du gérant, et les commandes de la cliente (pour les suivre sans compte).
 * Exclu des sauvegardes Google (data_extraction_rules.xml).
 */
class Stockage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("swipizy", Context.MODE_PRIVATE)

    var adresseServeur: String
        get() = prefs.getString("serveur", "") ?: ""
        set(v) = prefs.edit().putString("serveur", v).apply()

    var jeton: String?
        get() = prefs.getString("jeton", null)
        set(v) = prefs.edit().putString("jeton", v).apply()

    var utilisateur: Utilisateur?
        get() = prefs.getString("utilisateur", null)?.let { runCatching { Json.utilisateur(JSONObject(it)) }.getOrNull() }
        set(u) {
            val o = u?.let {
                JSONObject().put("id", it.id).put("email", it.email).put("name", it.nom).put("entreprise", it.entreprise)
                    .put("role", it.role).put("statutGrossiste", it.statutGrossiste?.name ?: "").put("motifRefus", it.motifRefus)
            }
            prefs.edit().putString("utilisateur", o?.toString()).apply()
        }

    var commandes: List<CommandeLocale>
        get() = lireCommandes(prefs.getString("commandes", null))
        set(v) = prefs.edit().putString("commandes", ecrireCommandes(v)).apply()

    /** Coordonnées de la dernière commande, pour ne pas les retaper. */
    var dernierContact: Map<String, String>
        get() {
            val o = prefs.getString("contact", null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptyMap()
            return o.keys().asSequence().associateWith { o.optString(it, "") }
        }
        set(v) = prefs.edit().putString("contact", JSONObject(v).toString()).apply()

    fun deconnecter() {
        prefs.edit().remove("jeton").remove("utilisateur").apply()
    }

    companion object {
        fun lireCommandes(texte: String?): List<CommandeLocale> {
            if (texte.isNullOrBlank()) return emptyList()
            val a = runCatching { JSONArray(texte) }.getOrNull() ?: return emptyList()
            return (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                CommandeLocale(
                    code = o.optString("code"), telephone = o.optString("telephone"), titre = o.optString("titre"),
                    totalDzd = o.optInt("totalDzd"), creeeLe = o.optLong("creeeLe"),
                )
            }
        }

        fun ecrireCommandes(liste: List<CommandeLocale>): String {
            val a = JSONArray()
            liste.take(50).forEach {
                a.put(JSONObject().put("code", it.code).put("telephone", it.telephone).put("titre", it.titre).put("totalDzd", it.totalDzd).put("creeeLe", it.creeeLe))
            }
            return a.toString()
        }
    }
}
