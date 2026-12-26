package dz.swipizy.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaisieTest {
    @Test fun mobilesAlgeriens() {
        assertEquals("0555123456", Saisie.telephoneMobile("0555 12 34 56"))
        assertEquals("0661234567", Saisie.telephoneMobile("+213 661-23-45-67"))
        assertEquals("0770123456", Saisie.telephoneMobile("00213770123456"))
        assertEquals("0770123456", Saisie.telephoneMobile("213770123456"))
        assertNull(Saisie.telephoneMobile("041234567"))
        assertNull(Saisie.telephoneMobile("0455123456"))
        assertNull(Saisie.telephoneMobile(""))
    }

    @Test fun formulaireDeCommande() {
        assertNotNull(Saisie.erreurNom("A"))
        assertNull(Saisie.erreurNom("Amina B."))
        assertNotNull(Saisie.erreurAdresse("", ModeLivraison.DOMICILE))
        assertNull(Saisie.erreurAdresse("", ModeLivraison.RELAIS))
        assertNull(Saisie.erreurAdresse("Cité 500 logements", ModeLivraison.DOMICILE))
        assertNotNull(Saisie.erreurQuantite(0, 10))
        assertNotNull(Saisie.erreurQuantite(6, 10))
        assertEquals("Il ne reste que 2 pièce(s).", Saisie.erreurQuantite(3, 2))
        assertEquals("Rupture de stock.", Saisie.erreurQuantite(1, 0))
        assertNull(Saisie.erreurQuantite(2, 10))
    }

    @Test fun compteGrossiste() {
        assertNull(Saisie.erreurEmail("grossiste@exemple.dz"))
        assertNotNull(Saisie.erreurEmail("pas-un-email"))
        assertNotNull(Saisie.erreurEmail("a@b"))
        assertNotNull(Saisie.erreurMotDePasse("court"))
        assertNull(Saisie.erreurMotDePasse("assez-long"))
    }

    @Test fun montantsTapes() {
        assertEquals(2750, Saisie.montant("2 750"))
        assertEquals(2750, Saisie.montant("2750 DA"))
        assertEquals(2750, Saisie.montant("2.750"))
        assertNull(Saisie.montant("deux mille"))
        assertNull(Saisie.montant(""))
        assertNull(Saisie.montant("12,5"))
        assertNotNull(Saisie.erreurPrix("0"))
        assertNull(Saisie.erreurPrix("1300"))
    }

    @Test fun totalCommeLeServeur() {
        // Même exemple que tests/prix_test.mjs : 2 × 2 750 + 600.
        assertEquals(6100, Total.de(2750, 2, ModeLivraison.DOMICILE, 600, 400).totalDzd)
        assertEquals(3150, Total.de(2750, 1, ModeLivraison.RELAIS, 600, 400).totalDzd)
    }
}

class DinarsTest {
    @Test fun ecritureAlgerienne() {
        assertEquals("2\u202F750\u00A0DA", Dinars.format(2750))
        assertEquals("600\u00A0DA", Dinars.format(600))
        assertEquals("1\u202F250\u202F000\u00A0DA", Dinars.format(1250000))
        assertEquals("-500\u00A0DA", Dinars.format(-500))
        assertEquals("0\u00A0DA", Dinars.format(0))
    }
}

class ServeurAdresseTest {
    @Test fun serveurDeTestSurLeWifi() {
        assertEquals("http://192.168.1.15:8095", ServeurAdresse.normaliser("192.168.1.15"))
        assertEquals("http://192.168.1.15:8090", ServeurAdresse.normaliser("http://192.168.1.15:8090/"))
        assertEquals("http://10.0.0.2:8095", ServeurAdresse.normaliser(" 10.0.0.2:8095 "))
        assertEquals("https://api.swipizy.dz", ServeurAdresse.normaliser("https://api.swipizy.dz"))
    }

    @Test fun httpSimpleRefuseHorsReseauPrive() {
        assertNull(ServeurAdresse.normaliser("8.8.8.8"))
        assertNull(ServeurAdresse.normaliser("http://swipizy.dz"))
        assertNull(ServeurAdresse.normaliser("192.168.1.15/chemin"))
        assertNull(ServeurAdresse.normaliser("ftp://192.168.1.15"))
        assertNull(ServeurAdresse.normaliser(""))
        assertNull(ServeurAdresse.normaliser("192.168.1.300"))
        assertNull(ServeurAdresse.normaliser("http://user@192.168.1.15"))
        assertTrue(ServeurAdresse.estIpv4Privee("172.20.1.1"))
        assertFalse(ServeurAdresse.estIpv4Privee("172.32.1.1"))
    }
}

class StatutsTest {
    @Test fun etapesDuGerantCommeLeServeur() {
        assertEquals(listOf(StatutCommande.CONFIRMEE, StatutCommande.ANNULEE), StatutCommande.NOUVELLE.suivantesGerant)
        assertEquals(listOf(StatutCommande.TRANSMISE, StatutCommande.ANNULEE), StatutCommande.CONFIRMEE.suivantesGerant)
        assertEquals(listOf(StatutCommande.LIVREE, StatutCommande.RETOURNEE), StatutCommande.EXPEDIEE.suivantesGerant)
        assertTrue(StatutCommande.LIVREE.suivantesGerant.isEmpty())
        assertTrue(StatutCommande.ANNULEE.terminee)
        assertEquals(-1, StatutCommande.RETOURNEE.etape)
        assertEquals(StatutCommande.EXPEDIEE, StatutCommande.de("EXPEDIEE"))
        assertNull(StatutCommande.de("INCONNU"))
    }

    @Test fun codesConnusDuServeur() {
        assertEquals(StatutProduit.MARGE_TROP_FAIBLE, StatutProduit.de("MARGE_TROP_FAIBLE"))
        assertEquals(9, Categorie.entries.size)
        assertEquals(Categorie.ELECTRONIQUE, Categorie.de("ELECTRONIQUE"))
        assertEquals(StatutGrossiste.VALIDE, StatutGrossiste.de("VALIDE"))
    }
}

class WilayasTest {
    @Test fun les58Wilayas() {
        assertEquals(58, Wilayas.toutes.size)
        assertEquals((1..58).toList(), Wilayas.toutes.map { it.code })
        assertEquals("27 - Mostaganem", Wilayas.parCode(27)?.libelle)
        assertEquals("31 - Oran", Wilayas.parCode(31)?.libelle)
        assertNull(Wilayas.parCode(0))
    }
}

class PremiumTest {
    @Test fun notesEnTexte() {
        assertEquals("4,6", Notes.texte(46))
        assertEquals("5,0", Notes.texte(50))
        assertEquals("0,0", Notes.texte(-3))
    }

    @Test fun lienWhatsAppVersUnMobileAlgerien() {
        assertEquals("https://wa.me/213555123456?text=Bonjour%20SWIPIZY", Notes.lienWhatsApp("0555 12 34 56", "Bonjour SWIPIZY"))
        assertNull(Notes.lienWhatsApp("021123456", "x"))
    }

    @Test fun chaqueStatutEtCategorieAUnTexteArabe() {
        StatutCommande.entries.forEach { assertTrue(it.libelleAr.isNotBlank() && it.explicationAr.isNotBlank()) }
        Categorie.entries.forEach { assertTrue(it.libelleAr.isNotBlank()) }
        MotifReclamation.entries.forEach { assertTrue(it.libelleAr.isNotBlank()) }
    }
}
