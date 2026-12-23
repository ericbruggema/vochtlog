package nl.drinkplas

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

enum class Formaat(val label: String, val mime: String, val extensie: String) {
    CSV("CSV", "text/csv", "csv"), AFBEELDING("Afbeelding", "image/png", "png")
}

private const val MAX_METINGEN = 150
private const val MAX_DAGEN = 120

fun exportNaam(f: Formaat) = "vochtlog-${LocalDate.now()}.${f.extensie}"

fun exportBytes(r: Rapport, f: Formaat): ByteArray = when (f) {
    Formaat.CSV -> maakCsv(r.metingen).toByteArray()
    Formaat.AFBEELDING -> {
        val b = maakAfbeelding(r)
        ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray().also { b.recycle() }
    }
}

fun deelIntent(context: Context, bytes: ByteArray, f: Formaat): Intent {
    val map = File(context.cacheDir, "export").apply { deleteRecursively(); mkdirs() }
    val bestand = File(map, exportNaam(f)).apply { writeBytes(bytes) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.bestanden", bestand)
    val stuur = Intent(Intent.ACTION_SEND).setType(f.mime).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    stuur.clipData = android.content.ClipData.newRawUri(null, uri)
    return Intent.createChooser(stuur, "Delen")
}

private class Regel(val tekst: String, val kop: Boolean, val rechts: String = "")

fun maakAfbeelding(r: Rapport): Bitmap {
    val k = LICHT
    val dagen = r.metingen.groupBy { it.dag() }.toSortedMap(reverseOrder())
    val volledig = r.metingen.size <= MAX_METINGEN
    val regels = buildList {
        dagen.entries.take(if (volledig) dagen.size else MAX_DAGEN).forEach { (dag, m) ->
            val t = m.totaal()
            add(Regel(dag.dagTekst(), true, "in ${t.gedronken.clTekst()} · uit ${t.geplast.clTekst()} cl" + if (t.poepen > 0) " · ${t.poepen}× poep" else ""))
            if (volledig) m.sortedBy { it.tijd }.forEach {
                add(Regel("${it.tijd.lokaal().tijdTekst()}   ${it.titel()}   ${it.details()}", false))
            }
        }
        if (!volledig) add(Regel("Alleen dagtotalen. Alle losse metingen staan in de CSV-export.", false))
        if (r.metingen.isEmpty()) add(Regel("Geen metingen in deze periode.", false))
    }
    val b = 1080
    val marge = 48f
    val regelHoogte = 46f
    val lijstTop = 860f
    val bitmap = Bitmap.createBitmap(b, (lijstTop + regels.size * regelHoogte + 60).toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(bitmap)
    c.drawColor(k.vlak)
    val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = k.tekst }
    fun tekst(s: String, x: Float, y: Float, maat: Float, vet: Boolean = false, breedte: Float = b - marge - x) {
        p.textSize = maat
        p.typeface = if (vet) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        c.drawText(TextUtils.ellipsize(s, p, breedte, TextUtils.TruncateAt.END).toString(), x, y, p)
    }
    tekst("VochtLog", marge, 80f, 44f, true)
    tekst(r.titel, marge, 128f, 32f)

    val t = r.metingen.totaal()
    val kolom = (b - 2 * marge) / 3
    listOf("Gedronken" to t.gedronken, "Geplast" to t.geplast, "Verschil" to t.verschil).forEachIndexed { i, (label, w) ->
        tekst(label, marge + i * kolom, 195f, 28f, breedte = kolom - 12)
        tekst("${w.clTekst()} cl", marge + i * kolom, 245f, 46f, true, kolom - 12)
    }
    tekst("Poepen: ${t.poepen}×, waarvan met bloed: ${t.metBloed}×", marge, 300f, 28f)

    val vulling = Paint(Paint.ANTI_ALIAS_FLAG)
    listOf("Gedronken (cl)" to k.gedronken, "Geplast (cl)" to k.geplast).forEachIndexed { i, (label, kleur) ->
        val x = marge + i * 270f
        vulling.color = kleur
        c.drawRoundRect(x, 342f, x + 22, 364f, 5f, 5f, vulling)
        tekst(label, x + 32, 363f, 26f)
    }
    tekenGrafiek(c, RectF(marge, 385f, b - marge, 790f), r.staven, k, 2.3f)

    regels.forEachIndexed { i, regel ->
        val y = lijstTop + i * regelHoogte
        if (regel.kop) {
            vulling.color = 0xFFEEF3F7.toInt()
            c.drawRect(marge - 12, y - 33, b - marge + 12, y + 11, vulling)
            tekst(regel.tekst, marge, y, 28f, true, 380f)
            p.textAlign = Paint.Align.RIGHT
            p.textSize = 26f; p.typeface = Typeface.DEFAULT
            c.drawText(regel.rechts, b - marge, y, p)
            p.textAlign = Paint.Align.LEFT
        } else tekst(regel.tekst, marge, y, 27f)
    }
    return bitmap
}
