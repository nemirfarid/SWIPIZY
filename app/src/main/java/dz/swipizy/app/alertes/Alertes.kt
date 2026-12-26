package dz.swipizy.app.alertes

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dz.swipizy.app.MainActivity
import dz.swipizy.app.R
import dz.swipizy.app.data.ErreurSwipizy
import dz.swipizy.app.data.Stockage
import dz.swipizy.app.data.SwipizyApi
import dz.swipizy.core.Dinars
import dz.swipizy.core.StatutCommande
import java.util.concurrent.TimeUnit

/**
 * Alertes de SWIPIZY, sans Firebase ni service étranger : le téléphone interroge lui-même le
 * serveur SWIPIZY (en Algérie) toutes les 6 heures environ, et affiche une notification locale
 * quand une commande avance, quand un favori baisse de prix ou revient en stock.
 */
object Alertes {
    private const val CANAL = "swipizy_alertes"
    private const val TRAVAIL = "swipizy_alertes"

    /** Données mobiles (facturées) : l'économie de données coupe la lecture automatique. */
    fun reseauFacture(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return cm.isActiveNetworkMetered
    }

    fun programmer(context: Context) {
        val requete = PeriodicWorkRequestBuilder<AlertesWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(TRAVAIL, ExistingPeriodicWorkPolicy.KEEP, requete)
    }

    fun autorisees(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun montrer(context: Context, id: Int, titre: String, texte: String) {
        if (!autorisees(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(CANAL, "Commandes et favoris", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val ouvrir = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(titre)
            .setContentText(texte)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texte))
            .setContentIntent(ouvrir)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
        }
    }
}

class AlertesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val stockage = Stockage(applicationContext)
        val adresse = stockage.adresseServeur
        if (adresse.isBlank()) return Result.success()
        val api = SwipizyApi({ adresse }, { null })
        val arabe = stockage.langue == "ar"

        // Commandes : prévenir quand le statut change.
        val vus = stockage.derniersStatuts.toMutableMap()
        for (c in stockage.commandes.take(20)) {
            val suivi = try { api.suivi(c.code, c.telephone) } catch (_: ErreurSwipizy) { continue }
            val statut = suivi.statut ?: continue
            val avant = vus[c.code]
            if (avant != null && avant != statut.name) {
                val titre = if (arabe) "طلبك: ${statut.libelleAr}" else "Votre commande : ${statut.libelle}"
                val texte = (if (arabe) statut.explicationAr else statut.explication) + " (" + c.titre + ")"
                Alertes.montrer(applicationContext, c.code.hashCode(), titre, texte)
            }
            vus[c.code] = statut.name
        }
        stockage.derniersStatuts = vus

        // Favoris : baisse de prix ou retour en stock.
        val anciens = stockage.favoris
        val nouveaux = anciens.map { f ->
            val p = try { api.produit(f.id) } catch (_: ErreurSwipizy) { return@map f.copy(stock = 0) }
            if (p.prixDetailDzd in 1 until f.prixDetailDzd) {
                val titre = if (arabe) "انخفض السعر!" else "Baisse de prix !"
                val texte = p.titreEn(arabe) + " : " + Dinars.format(p.prixDetailDzd) +
                    (if (arabe) " بدلا من " else " au lieu de ") + Dinars.format(f.prixDetailDzd)
                Alertes.montrer(applicationContext, ("p" + p.id).hashCode(), titre, texte)
            } else if (f.stock <= 0 && p.stock > 0) {
                val titre = if (arabe) "عاد إلى المخزون" else "De retour en stock"
                Alertes.montrer(applicationContext, ("s" + p.id).hashCode(), titre, p.titreEn(arabe))
            }
            p
        }
        stockage.favoris = nouveaux
        return Result.success()
    }
}
