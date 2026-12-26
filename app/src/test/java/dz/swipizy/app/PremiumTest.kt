package dz.swipizy.app

import dz.swipizy.app.data.Json
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.Traduction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fonctions premium : lecture des réponses du serveur (copiées de swipizy_contract.mjs) et traduction. */
class PremiumTest {
    @Test fun produitAvecVendeurNoteEtArabe() {
        val p = Json.produitPublic(
            JSONObject(
                """{"id":"p1","titre":"Pèse-personne","titreAr":"ميزان ذكي","description":"Bluetooth","categorie":"MAISON","video":"v.mp4",
                "affiche":"","stock":10,"prixDetailDzd":2750,"grossiste":"g1","vendeurNom":"Commerce grossiste","vendeurVerifie":true,
                "noteX10":40,"nbAvis":1}""",
            ),
        )
        assertEquals("ميزان ذكي", p.titreEn(true))
        assertEquals("Pèse-personne", p.titreEn(false))
        assertEquals("Bluetooth", p.descriptionEn(true))
        assertTrue(p.vendeurVerifie)
        assertEquals(40, p.noteX10)
        // Un favori gardé sur le téléphone se relit à l'identique.
        assertEquals(p, Json.produitPublic(Json.versJson(p)))
    }

    @Test fun suiviAvecGarantie() {
        val s = Json.suivi(
            JSONObject(
                """{"code":"ABCD2345","titreProduit":"X","quantite":1,"totalDzd":3350,"modeLivraison":"DOMICILE","statut":"LIVREE",
                "peutDonnerAvis":false,"peutReclamer":false,"delaiReclamationJours":3,
                "reclamation":{"statut":"ACCEPTEE","reponse":"Échange gratuit envoyé"}}""",
            ),
        )
        assertEquals("ACCEPTEE", s.reclamationStatut)
        assertEquals("Échange gratuit envoyé", s.reclamationReponse)
        val sans = Json.suivi(JSONObject("""{"code":"ABCD2345","statut":"NOUVELLE","reclamation":null}"""))
        assertEquals("", sans.reclamationStatut)
    }

    @Test fun avisEtVitrine() {
        val a = Json.avisProduit(JSONObject("""{"noteX10":40,"nbAvis":1,"items":[{"id":"a1","prenom":"Amina","note":4,"texte":"Conforme","photo":"c.png"}]}"""))
        assertEquals("Amina", a.items.single().prenom)
        val v = Json.vitrine(JSONObject("""{"id":"g1","nom":"Commerce","verifie":true,"wilayaCode":16,"noteX10":0,"nbAvis":0,"ventes":3,"produits":[{"id":"p1","titre":"X","prixDetailDzd":100}]}"""))
        assertTrue(v.verifie)
        assertEquals(1, v.produits.size)
        assertNull(Json.stats(null))
    }

    @Test fun commandeGerantAvecHistorique() {
        val c = Json.commandeGerant(
            JSONObject("""{"id":"c1","code":"ABCD2345","statut":"NOUVELLE","tentativesAppel":2,"historique":{"livrees":1,"retournees":2,"annulees":0},"aRisque":true}"""),
        )
        assertEquals(2, c.tentativesAppel)
        assertEquals(2, c.historique.retournees)
        assertTrue(c.aRisque)
    }

    @Test fun traductionDesMessages() {
        assertEquals("أدخل البلدية.", Traduction.message("Indiquez votre commune.", Langue.AR))
        assertEquals("Indiquez votre commune.", Traduction.message("Indiquez votre commune.", Langue.FR))
        assertEquals("بقيت 2 قطعة فقط.", Traduction.message("Il ne reste que 2 pièce(s).", Langue.AR))
        // Un message inconnu reste en français plutôt que d'être mal traduit.
        assertEquals("Message inconnu.", Traduction.message("Message inconnu.", Langue.AR))
    }
}
