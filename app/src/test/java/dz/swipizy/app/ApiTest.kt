package dz.swipizy.app

import dz.swipizy.app.data.DemandeCommande
import dz.swipizy.app.data.ErreurSwipizy
import dz.swipizy.app.data.FichierLocal
import dz.swipizy.app.data.SwipizyApi
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** Ce que l'appli envoie au serveur, vérifié sur un faux serveur local. */
class ApiTest {
    private lateinit var serveur: MockWebServer
    private var jeton: String? = null
    private lateinit var api: SwipizyApi

    @Before fun demarrer() {
        serveur = MockWebServer()
        serveur.start()
        api = SwipizyApi({ serveur.url("/").toString().trimEnd('/') }, { jeton })
    }

    @After fun arreter() { serveur.shutdown() }

    @Test fun leFilNeDemandeQueLesProduitsPublies() = runBlocking {
        serveur.enqueue(MockResponse().setBody("""{"items":[]}"""))
        api.fil("BEAUTE")
        val r = serveur.takeRequest()
        val url = r.requestUrl!!
        assertEquals("/api/collections/produits/records", url.encodedPath)
        assertEquals("statut = 'PUBLIE' && stock > 0 && categorie = 'BEAUTE'", url.queryParameter("filter"))
        assertEquals("-publieLe", url.queryParameter("sort"))
        assertTrue(url.queryParameter("fields")!!.contains("prixDetailDzd"))
        assertNull(r.getHeader("Authorization"))
    }

    @Test fun commandeSansCompte() = runBlocking {
        serveur.enqueue(MockResponse().setBody("""{"code":"ABCD2345","titreProduit":"T","quantite":2,"prixUnitaireDzd":2750,"livraisonDzd":600,"totalDzd":6100}"""))
        val c = api.commander(DemandeCommande("p1", 2, "Amina", "0661234567", 27, "Mostaganem", "Cité 500", "DOMICILE", ""))
        assertEquals("ABCD2345", c.code)
        val r = serveur.takeRequest()
        assertEquals("POST", r.method)
        assertEquals("/api/swipizy/commander", r.path)
        val corps = JSONObject(r.body.readUtf8())
        assertEquals("p1", corps.getString("produit"))
        assertEquals(2, corps.getInt("quantite"))
        assertEquals(27, corps.getInt("wilayaCode"))
        assertTrue("l'appli n'envoie jamais de prix", !corps.has("totalDzd") && !corps.has("prixUnitaireDzd"))
    }

    @Test fun erreurDuServeurEnFrancais() = runBlocking {
        serveur.enqueue(MockResponse().setResponseCode(400).setBody("""{"data":{},"message":"Ce produit n'est plus en vente.","status":400}"""))
        try {
            api.commander(DemandeCommande("p1", 1, "A", "0661234567", 27, "M", "", "RELAIS", ""))
            fail("une erreur était attendue")
        } catch (e: ErreurSwipizy) {
            assertEquals("Ce produit n'est plus en vente.", e.message)
            assertEquals(400, e.statut)
        }
    }

    @Test fun depotDuProduitAvecPrixDeGrosConfidentiel() = runBlocking {
        jeton = "jeton-grossiste"
        serveur.enqueue(MockResponse().setBody("""{"id":"p9","titre":"T","statut":"A_PRIXER"}"""))
        val video = FichierLocal("ma video.mp4", "video/mp4", 4) { "abcd".byteInputStream() }
        val p = api.deposerProduit("u1", "Lampe solaire", "Forme caméra", "MAISON", 750, 20, video, null)
        assertEquals("p9", p.id)
        val r = serveur.takeRequest()
        assertEquals("jeton-grossiste", r.getHeader("Authorization"))
        assertTrue(r.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        val corps = r.body.readUtf8()
        assertTrue(corps.contains("name=\"prixGros\"") && corps.contains("750"))
        assertTrue(corps.contains("name=\"grossiste\""))
        assertTrue(corps.contains("filename=\"ma_video.mp4\""))
    }

    @Test fun adresseDesFichiers() {
        val u = api.fichier("p1", "video_1.mp4")
        assertTrue(u.endsWith("/api/files/produits/p1/video_1.mp4"))
        assertTrue(api.fichier("p1", "a.jpg", "400x0").endsWith("a.jpg?thumb=400x0"))
        assertEquals("", api.fichier("p1", ""))
    }

    @Test fun sansServeurMessageClair() = runBlocking {
        val sans = SwipizyApi({ "" }, { null })
        try {
            sans.fil()
            fail("une erreur était attendue")
        } catch (e: ErreurSwipizy) {
            assertTrue(e.message!!.contains("serveur", ignoreCase = true))
        }
    }
}
