package nl.drinkplas

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.launch

private const val KANAAL = "tellers"
private const val MELDING_ID = 1

/** De vaste melding met de tellers in het meldingenscherm. */
object Melding {
    fun maakKanaal(c: Context) = NotificationManagerCompat.from(c).createNotificationChannel(
        // Lage prioriteit: wel zichtbaar, geen geluid of trilling.
        NotificationChannel(KANAAL, "Tellers in het meldingenscherm", NotificationManager.IMPORTANCE_LOW)
            .apply { setShowBadge(false) }
    )

    fun toegestaan(c: Context) = NotificationManagerCompat.from(c).run {
        areNotificationsEnabled() && getNotificationChannel(KANAAL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission") // toegestaan() controleert dit
    fun toon(c: Context, periode: Periode, t: Totaal) {
        if (!toegestaan(c)) return
        val vlaggen = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val start = periode.start.lokaal()
        NotificationManagerCompat.from(c).notify(MELDING_ID, NotificationCompat.Builder(c, KANAAL)
            .setSmallIcon(R.drawable.ic_melding)
            .setColor(LICHT.gedronken)
            .setContentTitle("Gedronken ${t.gedronken.clTekst()} cl · Geplast ${t.geplast.clTekst()} cl")
            .setContentText("Sinds ${start.toLocalDate().kort()} ${start.tijdTekst()}")
            .setContentIntent(PendingIntent.getActivity(c, 0, open, vlaggen))
            .setOngoing(true)
            // Vanaf Android 14 is ook een vaste melding weg te vegen; dan zetten we hem meteen terug.
            .setDeleteIntent(PendingIntent.getBroadcast(c, 0, Intent(c, MeldingOntvanger::class.java), vlaggen))
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build())
    }

    fun stop(c: Context) = NotificationManagerCompat.from(c).cancel(MELDING_ID)
}

/** Zet de melding terug na wegvegen, een herstart van het toestel of een update van de app. */
class MeldingOntvanger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val klaar = goAsync()
        app.scope.launch { try { app.werkMeldingBij() } finally { klaar.finish() } }
    }
}
