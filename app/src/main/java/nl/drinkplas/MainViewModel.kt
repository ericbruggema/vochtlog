package nl.drinkplas

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

data class Gegevens(val dranken: List<Drank>, val periodes: List<Periode>, val metingen: List<Meting>) {
    val actief = periodes.firstOrNull { it.einde == null }
    val drankOpId = dranken.associateBy { it.id }
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = (app as App).db.dao()

    /** null zolang de database nog laadt. */
    val gegevens: StateFlow<Gegevens?> = combine(dao.dranken(), dao.periodes(), dao.metingen(), ::Gegevens)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Springt vanzelf om na middernacht. */
    val vandaag: StateFlow<LocalDate> = flow { while (true) { emit(LocalDate.now()); delay(20_000) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LocalDate.now())

    /** Wacht op de bestandskiezer. */
    var teBewaren: ByteArray? = null

    fun nieuwePeriode() = viewModelScope.launch { dao.nieuwePeriode(System.currentTimeMillis()) }

    fun drink(drank: Drank, cl: Double, klaar: (Long) -> Unit) = viewModelScope.launch {
        val p = dao.actief() ?: return@launch
        klaar(dao.voegToe(Meting(periodeId = p.id, tijd = System.currentTimeMillis(), soort = Soort.DRINKEN,
            cl = cl, drankId = drank.id, dranknaam = drank.naam)))
    }

    fun bewaar(m: Meting) = viewModelScope.launch { if (m.id == 0L) dao.voegToe(m) else dao.wijzig(m) }
    fun zetTerug(m: Meting) = viewModelScope.launch { dao.voegToe(m) }
    fun verwijderMeting(id: Long) = viewModelScope.launch { dao.verwijderMeting(id) }

    fun bewaar(drank: Drank, nieuweFoto: Bitmap?, oud: Drank?) = viewModelScope.launch {
        val foto = if (nieuweFoto == null) drank.foto else withContext(Dispatchers.IO) {
            UUID.randomUUID().toString().plus(".jpg").also { naam ->
                fotoBestand(app, naam).outputStream().use { nieuweFoto.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            }
        }
        dao.bewaar(drank.copy(foto = foto))
        oud?.foto?.takeIf { it != foto }?.let { fotoBestand(app, it).delete() }
    }

    fun verwijder(drank: Drank) = viewModelScope.launch {
        dao.verwijder(drank)
        drank.foto?.let { fotoBestand(app, it).delete() }
    }

    fun leesFoto(uri: Uri, klaar: (Bitmap?) -> Unit) = viewModelScope.launch {
        klaar(withContext(Dispatchers.IO) { runCatching { kleineFoto(uri) }.getOrNull() })
    }

    private fun kleineFoto(uri: Uri): Bitmap {
        val doel = 320
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { d, info, _ ->
                val f = doel.toFloat() / minOf(info.size.width, info.size.height)
                if (f < 1) d.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o) }
        val schaal = BitmapFactory.Options().apply { inSampleSize = (minOf(o.outWidth, o.outHeight) / doel).coerceAtLeast(1) }
        return app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, schaal)!! }
    }
}
