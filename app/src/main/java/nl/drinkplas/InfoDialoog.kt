package nl.drinkplas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

private const val GITHUB = "https://github.com/ericbruggema/vochtlog"

/** Korte info over de app. De link opent in de browser; de app zelf heeft geen internet nodig. */
@Composable
fun InfoDialoog(meld: Meld, sluit: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val versie = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    AlertDialog(
        onDismissRequest = sluit,
        title = { Text("VochtLog $versie") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Houd bij hoeveel je drinkt en plast. Je gegevens blijven op dit toestel, dus exporteer ze af en toe.")
                Text("Vind je de app handig? Geef dan een ster op GitHub!")
                Button({
                    if (runCatching { links.openUri(GITHUB) }.isFailure) meld("Geen browser gevonden", null)
                    sluit()
                }) { Icon(Icons.Default.Star, null); Text("  Ster geven op GitHub") }
            }
        },
        confirmButton = { TextButton(sluit) { Text("Sluiten") } },
    )
}
