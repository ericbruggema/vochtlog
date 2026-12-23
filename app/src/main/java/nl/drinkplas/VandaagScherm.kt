package nl.drinkplas

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime

typealias Meld = (String, (() -> Unit)?) -> Unit

@Composable
fun VandaagScherm(vm: MainViewModel, g: Gegevens, vandaag: LocalDate, meld: Meld, naarDrinken: () -> Unit) {
    val periode = g.actief
    var info by remember { mutableStateOf(false) }
    if (info) InfoDialoog(meld) { info = false }
    if (periode == null) {
        Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Bijhouden wat je drinkt en plast", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button({ vm.nieuwePeriode() }, Modifier.fillMaxWidth().height(72.dp)) { Text("Start", fontSize = 24.sp) }
            TextButton({ info = true }, Modifier.padding(top = 12.dp)) { Text("Over VochtLog") }
        }
        return
    }
    var dialoog by remember { mutableStateOf<Meting?>(null) }
    var resetVragen by remember { mutableStateOf(false) }
    val inPeriode = remember(g, periode) { g.metingen.filter { it.periodeId == periode.id } }
    val lijst = remember(inPeriode, vandaag) { inPeriode.filter { it.dag() == vandaag } }
    val nieuw = { s: Soort -> dialoog = Meting(periodeId = periode.id, tijd = System.currentTimeMillis(), soort = s) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(vandaag.dagTekst(), style = MaterialTheme.typography.titleLarge)
                    val s = periode.start.lokaal()
                    Text("Gestart ${s.toLocalDate().kort()} om ${s.tijdTekst()}", style = MaterialTheme.typography.bodyMedium)
                }
                IconButton({ info = true }) { Icon(Icons.Default.Info, "Over VochtLog") }
                OutlinedButton({ resetVragen = true }) { Text("Reset") }
            }
        }
        item {
            TotalenKaart(inPeriode.totaal())
            // Alleen nodig als de periode meer dagen beslaat; anders is het dezelfde telling.
            if (inPeriode.size != lijst.size) {
                val t = lijst.totaal()
                Text("Waarvan vandaag: ${t.gedronken.clTekst()} cl gedronken, ${t.geplast.clTekst()} cl geplast",
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroteKnop("Drinken", Color(0xFF1F6FB2), Color.White, naarDrinken)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { GroteKnop("Plassen", Color(0xFFF2C14E), Color(0xFF2B2100)) { nieuw(Soort.PLASSEN) } }
                    Box(Modifier.weight(1f)) { GroteKnop("Poepen", Color(0xFF7A5230), Color.White) { nieuw(Soort.POEPEN) } }
                }
            }
        }
        item { MeldingKnop(meld) }
        item { Text("Vandaag", style = MaterialTheme.typography.titleMedium) }
        if (lijst.isEmpty()) item { Text("Nog niets genoteerd.") }
        items(lijst, key = { it.id }) { MetingRegel(it, g) { dialoog = it } }
    }

    dialoog?.let { MetingDialoog(it, vm, meld) { dialoog = null } }
    if (resetVragen) AlertDialog(
        onDismissRequest = { resetVragen = false },
        title = { Text("Opnieuw beginnen?") },
        text = { Text("De tellers gaan naar 0 en er begint een nieuwe periode. Je oude metingen blijven bewaard in het overzicht.") },
        confirmButton = { TextButton({ vm.nieuwePeriode(); resetVragen = false }) { Text("Reset") } },
        dismissButton = { TextButton({ resetVragen = false }) { Text("Annuleren") } },
    )
}

/** Zet de vaste melding aan of uit; vraagt de eerste keer zelf om toestemming (Android 13+). */
@Composable
private fun MeldingKnop(meld: Meld) {
    val app = LocalContext.current.applicationContext as App
    val aan by app.meldingAan.collectAsState()
    val mag by app.meldingMag.collectAsState()
    var zelfGetikt by remember { mutableStateOf(false) }
    val uitleg = { meld("Meldingen staan uit. Zet ze aan in de Android-instellingen.", null) }
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ja ->
        if (!ja && zelfGetikt) uitleg()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && aan && !mag && !app.meldingGevraagd) {
            app.meldingGevraagd = true
            vraag.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val zichtbaar = aan && mag
    OutlinedButton({
        app.zetMelding(!zichtbaar)
        if (!zichtbaar && !mag) {
            zelfGetikt = true
            if (Build.VERSION.SDK_INT >= 33) vraag.launch(android.Manifest.permission.POST_NOTIFICATIONS) else uitleg()
        }
    }, Modifier.fillMaxWidth()) { Text(if (zichtbaar) "Melding stoppen" else "Melding tonen") }
}

@Composable
private fun GroteKnop(tekst: String, kleur: Color, opKleur: Color, klik: () -> Unit) {
    Button(klik, Modifier.fillMaxWidth().height(64.dp), shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(kleur, opKleur)) { Text(tekst, fontSize = 20.sp) }
}

@Composable
fun TotalenKaart(t: Totaal) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row {
                listOf("Gedronken" to t.gedronken, "Geplast" to t.geplast, "Verschil" to t.verschil).forEach { (label, w) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                        Text(w.clTekst(), fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("cl", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (t.poepen > 0) Text(
                "Poepen: ${t.poepen}×" + if (t.metBloed > 0) ", waarvan ${t.metBloed}× met bloed" else "",
                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
fun MetingRegel(m: Meting, g: Gegevens, klik: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = klik).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(m.tijd.lokaal().tijdTekst(), Modifier.width(52.dp), style = MaterialTheme.typography.bodyMedium)
        Box(Modifier.size(40.dp), Alignment.Center) {
            when (m.soort) {
                Soort.DRINKEN -> DrankPlaatje(m.drankId?.let { g.drankOpId[it] }, 40.dp)
                Soort.PLASSEN -> Stip(Color(0xFFF2C14E))
                Soort.POEPEN -> Stip(Color(0xFF7A5230))
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(m.titel(), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.details(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Stip(kleur: Color) = Surface(Modifier.size(22.dp), shape = androidx.compose.foundation.shape.CircleShape, color = kleur) {}

/** Invoeren (id = 0) of aanpassen van een meting. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetingDialoog(m: Meting, vm: MainViewModel, meld: Meld, sluit: () -> Unit) {
    var tijd by remember(m) { mutableStateOf(m.tijd.lokaal()) }
    var clTekst by remember(m) { mutableStateOf(m.cl?.clTekst().orEmpty()) }
    var uiterlijk by remember(m) { mutableStateOf(m.uiterlijk?.split(", ")?.toSet().orEmpty()) }
    var bloed by remember(m) { mutableStateOf(m.bloed) }
    var notitie by remember(m) { mutableStateOf(m.notitie.orEmpty()) }
    val poep = m.soort == Soort.POEPEN
    val nieuw = m.id == 0L
    val toekomst = tijd > LocalDateTime.now()
    val cl = leesCl(clTekst)
    val geldig = !toekomst && if (poep) uiterlijk.isNotEmpty() && bloed != null else cl != null

    AlertDialog(
        onDismissRequest = sluit,
        title = { Text(m.titel()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (poep) {
                    Text("Hoe ziet het eruit?")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UITERLIJK.forEach { u ->
                            FilterChip(u in uiterlijk, { uiterlijk = if (u in uiterlijk) uiterlijk - u else uiterlijk + u }, { Text(u) })
                        }
                    }
                    Text("Bloed?")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(bloed == false, { bloed = false }, { Text("Nee") })
                        FilterChip(bloed == true, { bloed = true }, { Text("Ja") })
                    }
                    OutlinedTextField(notitie, { notitie = it }, Modifier.fillMaxWidth(), label = { Text("Notitie (optioneel)") })
                } else ClVeld(clTekst, { clTekst = it }, focus = nieuw)
                TijdKeuze(tijd) { tijd = it }
                if (toekomst) Text("Dit tijdstip ligt in de toekomst.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                vm.bewaar(m.copy(
                    // Tijd niet afronden op minuten als er niets is aangepast.
                    tijd = if (tijd == m.tijd.lokaal()) m.tijd else tijd.millis(),
                    cl = if (poep) null else cl,
                    uiterlijk = if (poep) UITERLIJK.filter { it in uiterlijk }.joinToString(", ") else null,
                    bloed = if (poep) bloed else null,
                    notitie = notitie.trim().ifEmpty { null },
                ))
                sluit()
            }, enabled = geldig) { Text("Opslaan") }
        },
        dismissButton = {
            if (!nieuw) TextButton({
                vm.verwijderMeting(m.id)
                meld("${m.titel()} verwijderd") { vm.zetTerug(m) }
                sluit()
            }) { Text("Verwijderen", color = MaterialTheme.colorScheme.error) }
            TextButton(sluit) { Text("Annuleren") }
        },
    )
}

@Composable
fun ClVeld(waarde: String, wijzig: (String) -> Unit, label: String = "Hoeveelheid", focus: Boolean = false, leegMag: Boolean = false) {
    val vraagFocus = remember { FocusRequester() }
    OutlinedTextField(
        waarde, wijzig, Modifier.fillMaxWidth().focusRequester(vraagFocus),
        label = { Text(label) }, suffix = { Text("cl") }, singleLine = true,
        isError = if (waarde.isBlank()) false else leesCl(waarde) == null,
        supportingText = if (leegMag) ({ Text("Leeg laten = elke keer vragen") }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    if (focus) LaunchedEffect(Unit) { vraagFocus.requestFocus() }
}

@Composable
private fun TijdKeuze(tijd: LocalDateTime, wijzig: (LocalDateTime) -> Unit) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({
            DatePickerDialog(context, { _, j, m, d -> wijzig(tijd.with(LocalDate.of(j, m + 1, d))) },
                tijd.year, tijd.monthValue - 1, tijd.dayOfMonth)
                .apply { datePicker.maxDate = System.currentTimeMillis() }.show()
        }) { Text(tijd.toLocalDate().kort()) }
        OutlinedButton({
            TimePickerDialog(context, { _, u, m -> wijzig(tijd.withHour(u).withMinute(m).withSecond(0).withNano(0)) },
                tijd.hour, tijd.minute, true).show()
        }) { Text(tijd.tijdTekst()) }
    }
}
