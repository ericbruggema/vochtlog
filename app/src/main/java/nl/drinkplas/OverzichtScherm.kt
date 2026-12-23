package nl.drinkplas

import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun OverzichtScherm(vm: MainViewModel, g: Gegevens, vandaag: LocalDate, meld: Meld) {
    var bereik by rememberSaveable { mutableStateOf(Bereik.DAG) }
    var terug by rememberSaveable { mutableIntStateOf(0) } // 0 = nu, 1 = vorige, enz.
    var dialoog by remember { mutableStateOf<Meting?>(null) }
    var exporteren by remember { mutableStateOf(false) }
    val datum = if (bereik == Bereik.WEEK) vandaag.minusWeeks(terug.toLong()) else vandaag.minusDays(terug.toLong())
    val rapport = remember(g, bereik, terug, vandaag) { maakRapport(g.metingen, bereik, datum, g.periodes.getOrNull(terug), vandaag) }
    val perDag = remember(rapport) { rapport.metingen.groupBy { it.dag() }.toSortedMap(reverseOrder()) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Overzicht", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                OutlinedButton({ exporteren = true }, enabled = rapport.metingen.isNotEmpty()) { Text("Exporteren") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bereik.entries.forEach { FilterChip(bereik == it, { bereik = it; terug = 0 }, { Text(it.label) }) }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val blader = bereik != Bereik.ALLES
                if (blader) IconButton({ terug++ }, enabled = bereik != Bereik.PERIODE || terug < g.periodes.size - 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorige")
                }
                Text(rapport.titel, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                if (blader) IconButton({ terug-- }, enabled = terug > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Volgende")
                }
            }
        }
        item { TotalenKaart(rapport.metingen.totaal()) }
        if (rapport.metingen.isEmpty()) item { Text("Geen metingen.", Modifier.padding(top = 8.dp)) }
        else item { Grafiek(rapport) }
        perDag.forEach { (dag, m) ->
            item(key = dag.toString()) {
                val t = m.totaal()
                Column(Modifier.padding(top = 12.dp)) {
                    Text(dag.dagTekst(), style = MaterialTheme.typography.titleMedium)
                    Text("${t.gedronken.clTekst()} cl gedronken · ${t.geplast.clTekst()} cl geplast", style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(Modifier.padding(top = 4.dp))
                }
            }
            items(m, key = { it.id }) { MetingRegel(it, g) { dialoog = it } }
        }
    }
    dialoog?.let { MetingDialoog(it, vm, meld) { dialoog = null } }
    if (exporteren) ExportDialoog(rapport, vm, meld) { exporteren = false }
}

@Composable
private fun Grafiek(r: Rapport) {
    val k = if (isSystemInDarkTheme()) DONKER else LICHT
    Surface(shape = MaterialTheme.shapes.medium, color = Color(k.vlak)) {
        Column(Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("Gedronken (cl)" to k.gedronken, "Geplast (cl)" to k.geplast).forEach { (label, kleur) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(Modifier.size(12.dp), RoundedCornerShape(3.dp), Color(kleur)) {}
                        Text(label, Modifier.padding(start = 6.dp), Color(k.tekst), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Canvas(Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = "Staafgrafiek van gedronken en geplast" }) {
                drawIntoCanvas { tekenGrafiek(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), r.staven, k, density) }
            }
        }
    }
}

@Composable
private fun ExportDialoog(r: Rapport, vm: MainViewModel, meld: Meld, sluit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var formaat by remember { mutableStateOf(Formaat.CSV) }
    var bezig by remember { mutableStateOf(false) }
    val opslaan = { uri: android.net.Uri? ->
        val bytes = vm.teBewaren
        vm.teBewaren = null
        if (uri != null && bytes != null) scope.launch {
            val gelukt = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) } }.isSuccess
            }
            meld(if (gelukt) "Export opgeslagen" else "Opslaan is mislukt", null)
            sluit()
        }
        Unit
    }
    val csvKiezer = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Formaat.CSV.mime), opslaan)
    val pngKiezer = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Formaat.AFBEELDING.mime), opslaan)
    fun maak(daarna: (ByteArray) -> Unit) {
        bezig = true
        scope.launch {
            val bytes = withContext(Dispatchers.Default) { runCatching { exportBytes(r, formaat) }.getOrNull() }
            bezig = false
            if (bytes == null) { meld("Export maken is mislukt", null); sluit() } else daarna(bytes)
        }
    }
    AlertDialog(
        onDismissRequest = sluit,
        title = { Text("Exporteren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${r.titel}\n${r.metingen.size} metingen")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Formaat.entries.forEach { FilterChip(formaat == it, { formaat = it }, { Text(it.label) }) }
                }
            }
        },
        confirmButton = {
            TextButton({ maak { context.startActivity(deelIntent(context, it, formaat)); sluit() } }, enabled = !bezig) { Text("Delen") }
            TextButton({
                maak {
                    vm.teBewaren = it
                    (if (formaat == Formaat.CSV) csvKiezer else pngKiezer).launch(exportNaam(formaat))
                }
            }, enabled = !bezig) { Text("Opslaan") }
        },
        dismissButton = { TextButton(sluit) { Text("Annuleren") } },
    )
}
