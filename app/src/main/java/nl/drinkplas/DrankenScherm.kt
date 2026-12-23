package nl.drinkplas

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val KLEUREN = listOf(
    0xFF7CC4F5, 0xFF3F51B5, 0xFF43A047, 0xFFF2B01E, 0xFFF57C00, 0xFFC62828, 0xFFEC6A9C, 0xFF8E1B3A, 0xFFC49A6C, 0xFF5D3A1F, 0xFFF7F4EA, 0xFF37373D,
).map { it.toInt() }

/** Raster met dranken. [kiezen] = tikken noteert het drankje; anders opent tikken het bewerken. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrankenScherm(vm: MainViewModel, g: Gegevens, kiezen: Boolean, meld: Meld, klaar: () -> Unit) {
    var zoek by rememberSaveable(kiezen) { mutableStateOf("") }
    var cat by rememberSaveable(kiezen) { mutableStateOf<Categorie?>(null) }
    var bewerk by remember { mutableStateOf<Drank?>(null) }
    var hoeveel by remember { mutableStateOf<Drank?>(null) }

    val noteer = { d: Drank, cl: Double ->
        vm.drink(d, cl) { id -> meld("${d.naam} · ${cl.clTekst()} cl genoteerd") { vm.verwijderMeting(id) } }
        klaar()
    }
    val tik = { d: Drank -> if (!kiezen) bewerk = d else if (d.cl == null) hoeveel = d else noteer(d, d.cl) }
    val nieuw = { naam: String -> bewerk = Drank(naam = naam, cl = null, categorie = cat ?: Categorie.OVERIG, vorm = Vorm.GLAS, kleur = KLEUREN[0]) }

    val groepen: List<Pair<String, List<Drank>>> = remember(g, zoek, cat, kiezen) {
        val c = cat
        when {
            zoek.isNotBlank() -> listOf("" to zoekDranken(g.dranken, zoek))
            c != null -> listOf("" to g.dranken.filter { it.categorie == c })
            else -> (if (kiezen) listOf("Favoriet en vaak gebruikt" to vaakGebruikt(g.dranken, g.metingen)) else emptyList()) +
                Categorie.entries.map { k -> k.label to g.dranken.filter { it.categorie == k } }
        }.filter { it.second.isNotEmpty() }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                zoek, { zoek = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Zoek een drankje") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (zoek.isNotEmpty()) IconButton({ zoek = "" }) { Icon(Icons.Default.Close, "Wissen") } },
            )
            IconButton({ nieuw("") }) { Icon(Icons.Default.Add, "Drankje toevoegen") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(cat == null, { cat = null; zoek = "" }, { Text("Alles") })
            Categorie.entries.forEach { FilterChip(cat == it, { cat = it; zoek = "" }, { Text(it.label) }) }
        }
        LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            groepen.forEach { (kop, dranken) ->
                if (kop.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(kop, Modifier.padding(4.dp, 12.dp, 4.dp, 4.dp), style = MaterialTheme.typography.titleSmall)
                }
                items(dranken) { d ->
                    Column(
                        Modifier.clip(MaterialTheme.shapes.medium)
                            .combinedClickable(onLongClickLabel = "Andere hoeveelheid", onLongClick = { if (kiezen) hoeveel = d else bewerk = d }) { tik(d) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            DrankPlaatje(d)
                            if (d.favoriet) Icon(Icons.Default.Star, "Favoriet", Modifier.size(18.dp).align(Alignment.TopEnd), Color(0xFFE0A020))
                        }
                        Text(d.naam, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(d.cl?.let { "${it.clTekst()} cl" } ?: "zelf kiezen", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (groepen.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Button({ nieuw(zoek.trim()) }, Modifier.padding(16.dp)) {
                    Text(if (zoek.isBlank()) "Drankje toevoegen" else "‘${zoek.trim()}’ toevoegen")
                }
            }
        }
    }

    hoeveel?.let { gekozen ->
        val d = g.drankOpId[gekozen.id] ?: gekozen
        var tekst by remember(d.id) { mutableStateOf(d.cl?.clTekst().orEmpty()) }
        AlertDialog(
            onDismissRequest = { hoeveel = null },
            title = { Text(d.naam) },
            text = {
                Column {
                    ClVeld(tekst, { tekst = it }, focus = d.cl == null)
                    TextButton({ vm.bewaar(d.copy(favoriet = !d.favoriet), null, d) }) {
                        Icon(Icons.Default.Star, null, tint = if (d.favoriet) Color(0xFFE0A020) else LocalContentColor.current)
                        Text(if (d.favoriet) "  Favoriet uitzetten" else "  Maak favoriet")
                    }
                    TextButton({ hoeveel = null; bewerk = d }) { Icon(Icons.Default.Edit, null); Text("  Drankje aanpassen") }
                }
            },
            confirmButton = { TextButton({ leesCl(tekst)?.let { hoeveel = null; noteer(d, it) } }, enabled = leesCl(tekst) != null) { Text("Noteren") } },
            dismissButton = { TextButton({ hoeveel = null }) { Text("Annuleren") } },
        )
    }
    bewerk?.let { DrankDialoog(it, vm, meld) { zoek = ""; bewerk = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrankDialoog(begin: Drank, vm: MainViewModel, meld: Meld, sluit: () -> Unit) {
    var d by remember { mutableStateOf(begin) }
    var clTekst by remember { mutableStateOf(begin.cl?.clTekst().orEmpty()) }
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    var zeker by remember { mutableStateOf(false) }
    val kies = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.leesFoto(uri) { if (it == null) meld("Deze foto kan niet worden geopend", null) else foto = it }
    }
    val nieuw = begin.id == 0L
    val geldig = d.naam.isNotBlank() && (clTekst.isBlank() || leesCl(clTekst) != null)

    if (zeker) {
        AlertDialog(
            onDismissRequest = { zeker = false },
            title = { Text("${begin.naam} verwijderen?") },
            text = { Text("Het drankje verdwijnt uit de lijst. Wat je al genoteerd hebt, blijft staan.") },
            confirmButton = { TextButton({ vm.verwijder(begin); sluit() }) { Text("Verwijderen", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ zeker = false }) { Text("Annuleren") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = sluit,
        title = { Text(if (nieuw) "Nieuw drankje" else "Drankje aanpassen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val f = foto
                    if (f != null) Image(f.asImageBitmap(), null, Modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    else DrankPlaatje(d, 64.dp)
                    Column(Modifier.padding(start = 8.dp)) {
                        TextButton({ kies.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Eigen foto kiezen") }
                        if (f != null || d.foto != null) TextButton({ foto = null; d = d.copy(foto = null) }) { Text("Foto weghalen") }
                    }
                }
                OutlinedTextField(d.naam, { d = d.copy(naam = it) }, Modifier.fillMaxWidth(), label = { Text("Naam") }, singleLine = true)
                ClVeld(clTekst, { clTekst = it }, "Standaard hoeveelheid", leegMag = true)
                Text("Categorie", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Categorie.entries.forEach { FilterChip(d.categorie == it, { d = d.copy(categorie = it) }, { Text(it.label) }) }
                }
                if (foto == null && d.foto == null) {
                    Text("Plaatje", style = MaterialTheme.typography.labelLarge)
                    FlowRow {
                        Vorm.entries.forEach { v ->
                            Keuze(d.vorm == v, v.name.lowercase(), { d = d.copy(vorm = v) }) { VormIcoon(v, Color(d.kleur), 40.dp) }
                        }
                    }
                    FlowRow {
                        (KLEUREN + begin.kleur).distinct().forEachIndexed { i, k ->
                            Keuze(d.kleur == k, "kleur ${i + 1}", { d = d.copy(kleur = k) }) {
                                Box(Modifier.size(28.dp).background(Color(k), CircleShape).border(1.dp, Color.Gray, CircleShape))
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Favoriet", Modifier.weight(1f))
                    Switch(d.favoriet, { d = d.copy(favoriet = it) })
                }
            }
        },
        confirmButton = {
            TextButton({ vm.bewaar(d.copy(naam = d.naam.trim(), cl = leesCl(clTekst)), foto, begin); sluit() }, enabled = geldig) { Text("Opslaan") }
        },
        dismissButton = {
            if (!nieuw) TextButton({ zeker = true }) { Text("Verwijderen", color = MaterialTheme.colorScheme.error) }
            TextButton(sluit) { Text("Annuleren") }
        },
    )
}

@Composable
private fun Keuze(gekozen: Boolean, naam: String, klik: () -> Unit, inhoud: @Composable () -> Unit) {
    val rand = if (gekozen) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier.semantics { contentDescription = naam }.clip(MaterialTheme.shapes.small).border(2.dp, rand, MaterialTheme.shapes.small)
            .clickable(onClick = klik).padding(5.dp),
    ) { inhoud() }
}
