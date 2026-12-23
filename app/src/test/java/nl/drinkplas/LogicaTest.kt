package nl.drinkplas

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class LogicaTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun op(s: String) = LocalDateTime.parse(s).millis(zone)
    private fun drink(t: String, cl: Double, periode: Long = 1, drank: Long? = null) =
        Meting(periodeId = periode, tijd = op(t), soort = Soort.DRINKEN, cl = cl, drankId = drank, dranknaam = "Thee")
    private fun plas(t: String, cl: Double) = Meting(periodeId = 1, tijd = op(t), soort = Soort.PLASSEN, cl = cl)

    @Test fun clLezenEnTonen() {
        assertEquals(12.5, leesCl("12,5")!!, 0.0)
        assertEquals(33.0, leesCl(" 33 ")!!, 0.0)
        listOf("", "0", "-5", "abc", "1001", "1,2,3", "1e3").forEach { assertNull(it, leesCl(it)) }
        assertEquals("12,5", 12.5.clTekst())
        assertEquals("100", 100.0.clTekst())
        assertEquals("0", 0.0.clTekst())
        assertEquals("-7,5", (-7.5).clTekst())
    }

    @Test fun middernachtScheidtDagen() {
        val alle = listOf(drink("2026-12-23T23:59:59", 33.0), drink("2026-12-24T00:00:00", 25.0))
        val dag = LocalDate.of(2026, 12, 23)
        assertEquals(33.0, maakRapport(alle, Bereik.DAG, dag, null, dag, zone).metingen.totaal().gedronken, 0.0)
        assertEquals(25.0, maakRapport(alle, Bereik.DAG, dag.plusDays(1), null, dag, zone).metingen.totaal().gedronken, 0.0)
    }

    @Test fun zomertijdDagTeltAlles() {
        val dag = LocalDate.of(2026, 10, 25) // dag van 25 uur
        val r = maakRapport(listOf(drink("2026-10-25T00:10:00", 10.0), drink("2026-10-25T23:50:00", 5.0)), Bereik.DAG, dag, null, dag, zone)
        assertEquals(15.0, r.staven.sumOf { it.gedronken }, 0.0)
    }

    @Test fun weekLooptVanMaandagTotZondag() {
        val alle = listOf(drink("2026-12-20T12:00:00", 1.0), drink("2026-12-21T00:00:00", 2.0), plas("2026-12-27T23:59:00", 4.0), drink("2026-12-28T00:00:00", 8.0))
        val r = maakRapport(alle, Bereik.WEEK, LocalDate.of(2026, 12, 23), null, LocalDate.of(2026, 12, 23), zone)
        assertEquals(7, r.staven.size)
        assertEquals(2.0, r.metingen.totaal().gedronken, 0.0)
        assertEquals(-2.0, r.metingen.totaal().verschil, 0.0)
    }

    @Test fun periodeBevatAlleenEigenMetingen() {
        val p = Periode(2, op("2026-12-22T10:00:00"), op("2026-12-24T10:00:00"))
        val alle = listOf(drink("2026-12-22T09:00:00", 1.0, 1), drink("2026-12-22T11:00:00", 2.0, 2))
        val r = maakRapport(alle, Bereik.PERIODE, LocalDate.now(), p, LocalDate.of(2026, 12, 30), zone)
        assertEquals(2.0, r.metingen.totaal().gedronken, 0.0)
        assertEquals(3, r.staven.size)
    }

    @Test fun csvOpVolgordeMetAanhalingstekens() {
        val poep = Meting(periodeId = 1, tijd = op("2026-12-23T09:00:00"), soort = Soort.POEPEN, uiterlijk = "Dun, Nat", bloed = true, notitie = "a;b \"c\"")
        val regels = maakCsv(listOf(drink("2026-12-23T10:00:00", 12.5), poep), zone).removePrefix("\uFEFF").trim().split("\r\n")
        assertEquals("datum;tijd;type;cl;drank;uiterlijk;bloed;notitie;periode", regels[0])
        assertEquals("2026-12-23;09:00;Poepen;;;Dun, Nat;ja;\"a;b \"\"c\"\"\";1", regels[1])
        assertEquals("2026-12-23;10:00;Drinken;12,5;Thee;;;;1", regels[2])
    }

    @Test fun zoekenEnVaakGebruikt() {
        val co = zoekDranken(STANDAARD_DRANKEN, "co").map { it.naam }
        assertTrue(co.containsAll(listOf("Blikje cola", "Cola zero", "Cocktail")))
        assertTrue(co.indexOf("Cocktail") < co.indexOf("Blikje cola"))
        assertEquals(1, zoekDranken(listOf(STANDAARD_DRANKEN[0].copy(naam = "Café crème")), "creme").size)
        val lijst = STANDAARD_DRANKEN.mapIndexed { i, d -> d.copy(id = i + 1L) }
        val vaak = vaakGebruikt(lijst, listOf(drink("2026-12-23T10:00:00", 15.0, drank = 1)))
        assertEquals(setOf("Blikje cola", "Glas thee", "Smoothie"), vaak.take(3).map { it.naam }.toSet())
        assertEquals("Koffie", vaak[3].naam)
    }

    @Test fun grafiekStappen() {
        assertEquals(5.0, stap(20.0), 1e-9)
        assertEquals(50.0, stap(150.0), 1e-9)
    }
}
