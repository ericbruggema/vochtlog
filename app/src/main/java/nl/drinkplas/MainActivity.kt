package nl.drinkplas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        // Ook na de toestemmingsvraag of een bezoek aan de Android-instellingen.
        (application as App).meldingMag.value = Melding.toegestaan(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) donker else licht) { Hoofdscherm(vm) }
        }
    }
}

private val licht = lightColorScheme(
    primary = Color(0xFF1F6FB2), primaryContainer = Color(0xFFD3E7F8), onPrimaryContainer = Color(0xFF0B3558),
    secondaryContainer = Color(0xFFD3E7F8), onSecondaryContainer = Color(0xFF0B3558),
    background = Color(0xFFF7F9FB), surface = Color(0xFFF7F9FB),
)
private val donker = darkColorScheme(
    primary = Color(0xFF8CC4F2), primaryContainer = Color(0xFF17466D), onPrimaryContainer = Color(0xFFD3E7F8),
    secondaryContainer = Color(0xFF17466D), onSecondaryContainer = Color(0xFFD3E7F8),
    background = Color(0xFF12161A), surface = Color(0xFF12161A),
)

enum class Scherm { VANDAAG, OVERZICHT, DRANKEN, KIEZEN }

@Composable
fun Hoofdscherm(vm: MainViewModel) {
    val gegevens by vm.gegevens.collectAsState()
    val vandaag by vm.vandaag.collectAsState()
    var scherm by rememberSaveable { mutableStateOf(Scherm.VANDAAG) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val meld: (String, (() -> Unit)?) -> Unit = { tekst, ongedaan ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(tekst, ongedaan?.let { "Ongedaan maken" }, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) ongedaan?.invoke()
        }
    }
    BackHandler(scherm != Scherm.VANDAAG) { scherm = Scherm.VANDAAG }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple(Scherm.VANDAAG, "Vandaag", Icons.Default.Home),
                    Triple(Scherm.OVERZICHT, "Overzicht", Icons.Default.DateRange),
                    Triple(Scherm.DRANKEN, "Dranken", Icons.Default.Edit),
                ).forEach { (s, label, icoon) ->
                    NavigationBarItem(
                        selected = scherm == s || (s == Scherm.VANDAAG && scherm == Scherm.KIEZEN),
                        onClick = { scherm = s }, icon = { Icon(icoon, null) }, label = { Text(label) },
                    )
                }
            }
        },
    ) { ruimte ->
        Box(Modifier.fillMaxSize().padding(ruimte).consumeWindowInsets(ruimte)) {
            val g = gegevens ?: return@Box
            when (scherm) {
                Scherm.VANDAAG -> VandaagScherm(vm, g, vandaag, meld) { scherm = Scherm.KIEZEN }
                Scherm.OVERZICHT -> OverzichtScherm(vm, g, vandaag, meld)
                Scherm.DRANKEN -> DrankenScherm(vm, g, kiezen = false, meld) {}
                Scherm.KIEZEN -> DrankenScherm(vm, g, kiezen = true, meld) { scherm = Scherm.VANDAAG }
            }
        }
    }
}
