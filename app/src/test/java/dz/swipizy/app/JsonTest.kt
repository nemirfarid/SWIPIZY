package dz.swipizy.app

import dz.swipizy.app.data.Json
import dz.swipizy.core.Categorie
import dz.swipizy.core.StatutCommande
import dz.swipizy.core.StatutGrossiste
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lecture des réponses du serveur, avec des réponses copiées de tests/swipizy_contract.mjs. */
class JsonTest {
    @Test fun filDesProduits() {
        val o = JSONObject(
            """{"page":1,"perPage":40,"items":[{"id":"p1","titre":"Pèse-personne","description":"Bluetooth","categorie":"MAISON",
            "video":"produit_ab12.mp4","affiche":"","stock":10,"prixDetailDzd":2750}]}""",
        )
        val p = Json.produitsPublics(o).single()
        assertEquals("p1", p.id)
        assertEquals(Categorie.MAISON, p.categorie)
        assertEquals(2750, p.prixDetailDzd)
        assertEquals("produit_ab12.mp4", p.video)
    }

    @Test fun sessionEtRole() {
        val s = Json.session(JSONObject("""{"token":"abc","record":{"id":"u1","email":"g@x.dz","name":"G","entreprise":"Gros Oran","role":"GROSSISTE","statutGrossiste":"VALIDE"}}"""))
        assertEquals("abc", s.jeton)
        assertTrue(s.utilisateur.estGrossisteValide)
        assertFalse(s.utilisateur.estGerant)
        val attente = Json.utilisateur(JSONObject("""{"id":"u2","role":"","statutGrossiste":"EN_ATTENTE"}"""))
        assertEquals(StatutGrossiste.EN_ATTENTE, attente.statutGrossiste)
        assertFalse(attente.estGrossisteValide)
    }

    @Test fun commandeEtSuivi() {
        val c = Json.commandeConfirmee(JSONObject("""{"code":"FQXFBVVA","titreProduit":"Pèse","quantite":2,"prixUnitaireDzd":2750,"livraisonDzd":600,"totalDzd":6100,"statut":"NOUVELLE"}"""))
        assertEquals(6100, c.totalDzd)
        val s = Json.suivi(JSONObject("""{"code":"FQXFBVVA","statut":"EXPEDIEE","totalDzd":6100}"""))
        assertEquals(StatutCommande.EXPEDIEE, s.statut)
    }

    @Test fun produitDuGerant() {
        val p = Json.produitGerant(JSONObject("""{"id":"p1","titre":"T","prixGrosDzd":1300,"prixMarche":[2800,3100,2990],"prixDetailDzd":2750,"margeDzd":1350,"statut":"PUBLIE","grossisteNom":"Gros Oran"}"""))
        assertEquals(listOf(2800, 3100, 2990), p.prixMarche)
        assertEquals(1300, p.base.prixGrosDzd)
        assertEquals(1350, p.margeDzd)
    }

    @Test fun messagesErreur() {
        assertEquals("Indiquez votre prix de gros.", Json.messageErreur(400, """{"data":{},"message":"Indiquez votre prix de gros.","status":400}"""))
        assertEquals("E-mail ou mot de passe incorrect.", Json.messageErreur(400, """{"data":{},"message":"Failed to authenticate.","status":400}"""))
        assertEquals("Cet e-mail a déjà un compte. Connectez-vous.", Json.messageErreur(400, """{"data":{"email":{"code":"validation_not_unique","message":"Value must be unique."}},"message":"Failed to create record.","status":400}"""))
        assertEquals("Réservé au gérant de SWIPIZY.", Json.messageErreur(403, """{"data":{},"message":"Réservé au gérant de SWIPIZY.","status":403}"""))
        assertEquals("Introuvable.", Json.messageErreur(404, """{"data":{},"message":"The requested resource wasn't found.","status":404}"""))
        assertEquals("Le serveur a un souci. Réessayez dans un instant.", Json.messageErreur(500, "pas du json"))
    }
}
