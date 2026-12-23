package nl.drinkplas

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

class Kleuren(val gedronken: Int, val geplast: Int, val tekst: Int, val lijn: Int, val vlak: Int)

val LICHT = Kleuren(0xFF1F6FB2.toInt(), 0xFFC98500.toInt(), 0xFF3C4650.toInt(), 0xFFDDE3E8.toInt(), 0xFFFFFFFF.toInt())
val DONKER = Kleuren(0xFF3987E5.toInt(), 0xFFC98500.toInt(), 0xFFD5DCE3.toInt(), 0xFF3A444E.toInt(), 0xFF1B2026.toInt())

/** Ronde stapgrootte zodat er ongeveer vier hulplijnen zijn. */
fun stap(max: Double): Double {
    val ruw = max / 4
    val macht = 10.0.pow(floor(log10(ruw)))
    return macht * listOf(1.0, 2.0, 5.0, 10.0).first { it * macht >= ruw }
}

/** Tekent de staafgrafiek; wordt gebruikt op het scherm en in de geëxporteerde afbeelding. */
fun tekenGrafiek(c: Canvas, vak: RectF, staven: List<Staaf>, k: Kleuren, dp: Float) {
    if (staven.isEmpty()) return
    val tekst = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k.tekst; textSize = 11 * dp }
    val lijn = Paint().apply { color = k.lijn; strokeWidth = dp }
    val max = staven.maxOf { maxOf(it.gedronken, it.geplast) }.coerceAtLeast(20.0)
    val stap = stap(max)
    val top = ceil(max / stap) * stap
    val links = vak.left + tekst.measureText("${top.clTekst()} ") + 4 * dp
    val onder = vak.bottom - 18 * dp
    val boven = vak.top + 16 * dp
    fun y(v: Double) = (onder - (onder - boven) * (v / top)).toFloat()

    tekst.textAlign = Paint.Align.RIGHT
    var v = 0.0
    while (v <= top + stap / 10) {
        c.drawLine(links, y(v), vak.right, y(v), lijn)
        c.drawText(v.clTekst(), links - 4 * dp, y(v) + 4 * dp, tekst)
        v += stap
    }

    val groep = (vak.right - links) / staven.size
    val breedte = (groep * 0.36f).coerceIn(0.5f * dp, 22 * dp)
    val gat = if (breedte > 4 * dp) dp else 0f
    val waarden = staven.size <= 7
    val labelStap = ceil(staven.size * tekst.measureText("30 mrt. ") / (vak.right - links)).toInt().coerceAtLeast(1)
    val verf = Paint(Paint.ANTI_ALIAS_FLAG)
    tekst.textAlign = Paint.Align.CENTER
    staven.forEachIndexed { i, s ->
        val midden = links + groep * (i + .5f)
        listOf(
            Triple(s.gedronken, k.gedronken, midden - gat - breedte),
            Triple(s.geplast, k.geplast, midden + gat),
        ).forEach { (waarde, kleur, x) ->
            if (waarde <= 0) return@forEach
            verf.color = kleur
            val r = minOf(4 * dp, breedte / 2)
            c.save()
            c.clipRect(x, boven - dp, x + breedte, onder)
            c.drawRoundRect(x, y(waarde), x + breedte, onder + r, r, r, verf)
            c.restore()
            if (waarden) {
                tekst.textSize = 10 * dp
                c.drawText(heelGetal(waarde), x + breedte / 2, y(waarde) - 3 * dp, tekst)
                tekst.textSize = 11 * dp
            }
        }
        if (i % labelStap == 0) c.drawText(s.label, midden, vak.bottom - 3 * dp, tekst)
    }
}

/** Heel getal boven een staaf, anders raken de labels elkaar. */
private fun heelGetal(v: Double) = Math.round(v).toString()
