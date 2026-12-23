package nl.drinkplas

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val NL: Locale = Locale.forLanguageTag("nl-NL")
private val TIJD = DateTimeFormatter.ofPattern("HH:mm", NL)
private val DAG = DateTimeFormatter.ofPattern("EEE d MMM yyyy", NL)
private val DAG_KORT = DateTimeFormatter.ofPattern("d MMM", NL)

fun Long.lokaal(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
fun LocalDateTime.millis(zone: ZoneId = ZoneId.systemDefault()): Long = atZone(zone).toInstant().toEpochMilli()
fun LocalDateTime.tijdTekst(): String = format(TIJD)
fun LocalDate.dagTekst(): String = format(DAG)
fun LocalDate.kort(): String = format(DAG_KORT)

/** 12.5 -> "12,5" en 33.0 -> "33". */
fun Double.clTekst(): String =
    BigDecimal.valueOf(this).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')

/** Leest "12,5" of "12.5"; null als het geen bruikbare hoeveelheid is. */
fun leesCl(tekst: String): Double? {
    val schoon = tekst.trim().replace(',', '.')
    if (!Regex("""\d{1,4}(\.\d?)?""").matches(schoon)) return null
    return schoon.toDouble().takeIf { it > 0 && it <= 1000 }
}

data class Totaal(val gedronken: Double, val geplast: Double, val poepen: Int, val metBloed: Int) {
    val verschil get() = gedronken - geplast
}

fun List<Meting>.totaal() = Totaal(
    gedronken = filter { it.soort == Soort.DRINKEN }.sumOf { it.cl ?: 0.0 },
    geplast = filter { it.soort == Soort.PLASSEN }.sumOf { it.cl ?: 0.0 },
    poepen = count { it.soort == Soort.POEPEN },
    metBloed = count { it.soort == Soort.POEPEN && it.bloed == true },
)

fun Meting.dag(zone: ZoneId = ZoneId.systemDefault()): LocalDate = tijd.lokaal(zone).toLocalDate()

fun Meting.titel(): String = if (soort == Soort.DRINKEN) dranknaam ?: soort.label else soort.label

fun Meting.details(): String = listOfNotNull(
    cl?.let { "${it.clTekst()} cl" },
    uiterlijk?.takeIf { it.isNotBlank() },
    bloed?.let { if (it) "bloed: ja" else "bloed: nee" },
    notitie?.takeIf { it.isNotBlank() },
).joinToString(" · ")

enum class Bereik(val label: String) { DAG("Dag"), WEEK("Week"), PERIODE("Periode"), ALLES("Alles") }

data class Staaf(val label: String, val gedronken: Double, val geplast: Double)

/** Alles wat het overzicht en de export nodig hebben. */
data class Rapport(val titel: String, val metingen: List<Meting>, val staven: List<Staaf>)

fun maakRapport(
    alle: List<Meting>, bereik: Bereik, datum: LocalDate, periode: Periode?, vandaag: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): Rapport = when (bereik) {
    Bereik.DAG -> {
        val m = alle.filter { it.dag(zone) == datum }
        val staven = (0 until 24 step 4).map { uur ->
            val t = m.filter { it.tijd.lokaal(zone).hour in uur until uur + 4 }.totaal()
            Staaf("$uur–${uur + 4}u", t.gedronken, t.geplast)
        }
        Rapport(datum.dagTekst(), m, staven)
    }
    Bereik.WEEK -> {
        val ma = datum.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val zo = ma.plusDays(6)
        val m = alle.filter { it.dag(zone) in ma..zo }
        Rapport("${ma.dagTekst()} – ${zo.dagTekst()}", m, dagStaven(m, ma, zo, zone))
    }
    Bereik.PERIODE -> {
        val m = if (periode == null) emptyList() else alle.filter { it.periodeId == periode.id }
        if (periode == null) Rapport("Geen periode", m, emptyList())
        else {
            val van = periode.start.lokaal(zone).toLocalDate()
            val tot = periode.einde?.lokaal(zone)?.toLocalDate() ?: vandaag
            // Een aangepaste tijd kan net buiten de periode vallen; toon die dag dan ook.
            val dagen = m.map { it.dag(zone) } + van + tot
            Rapport(periode.tekst(zone), m, dagStaven(m, dagen.min(), dagen.max(), zone))
        }
    }
    Bereik.ALLES -> {
        val dagen = alle.map { it.dag(zone) }
        Rapport("Alle metingen", alle, if (dagen.isEmpty()) emptyList() else dagStaven(alle, dagen.min(), dagen.max(), zone))
    }
}

fun Periode.tekst(zone: ZoneId = ZoneId.systemDefault()): String {
    val s = start.lokaal(zone)
    val e = einde?.lokaal(zone)
    return "${s.toLocalDate().kort()} ${s.tijdTekst()} – " + (e?.let { "${it.toLocalDate().kort()} ${it.tijdTekst()}" } ?: "nu")
}

private fun dagStaven(m: List<Meting>, van: LocalDate, tot: LocalDate, zone: ZoneId): List<Staaf> {
    val perDag = m.groupBy { it.dag(zone) }
    return generateSequence(van) { it.plusDays(1) }.takeWhile { it <= tot }.map {
        val t = perDag[it].orEmpty().totaal()
        Staaf(it.kort(), t.gedronken, t.geplast)
    }.toList()
}

private fun String.zoekvorm() =
    Normalizer.normalize(lowercase(NL), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()

/** Zoekt in de naam; namen die met de zoektekst beginnen staan bovenaan. */
fun zoekDranken(dranken: List<Drank>, tekst: String): List<Drank> {
    val z = tekst.zoekvorm()
    return dranken.filter { z in it.naam.zoekvorm() }.sortedBy { !it.naam.zoekvorm().startsWith(z) }
}

/** Favorieten eerst, daarna de meest gebruikte, samen hooguit [max] (favorieten vallen nooit weg). */
fun vaakGebruikt(dranken: List<Drank>, metingen: List<Meting>, max: Int = 8): List<Drank> {
    val aantal = metingen.mapNotNull { it.drankId }.groupingBy { it }.eachCount()
    val opGebruik = dranken.sortedByDescending { aantal[it.id] ?: 0 }
    val fav = opGebruik.filter { it.favoriet }
    val rest = opGebruik.filter { !it.favoriet && (aantal[it.id] ?: 0) > 0 }
    return fav + rest.take((max - fav.size).coerceAtLeast(0))
}

/** CSV met puntkomma en decimale komma, met BOM zodat Nederlandse Excel het direct goed opent. */
fun maakCsv(metingen: List<Meting>, zone: ZoneId = ZoneId.systemDefault()): String {
    fun veld(s: String?) = s.orEmpty().let { v ->
        if (v.any { it in ";\"\n\r" }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }
    val regels = metingen.sortedWith(compareBy({ it.tijd }, { it.id })).map { m ->
        val t = m.tijd.lokaal(zone)
        listOf(
            t.toLocalDate().toString(), t.tijdTekst(), m.soort.label, m.cl?.clTekst(), m.dranknaam,
            m.uiterlijk, m.bloed?.let { if (it) "ja" else "nee" }, m.notitie, m.periodeId.toString(),
        ).joinToString(";") { veld(it) }
    }
    return "\uFEFF" + (listOf("datum;tijd;type;cl;drank;uiterlijk;bloed;notitie;periode") + regels).joinToString("\r\n") + "\r\n"
}
