package com.re.railexpert.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble
import com.re.railexpert.Hero
import com.re.railexpert.Panel
import com.re.railexpert.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PoliciesLegalScreen(back: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                BackBubble("Back", back)
                Hero("Support", "Policies and Legal", "How RailExpert handles railway enquiries and device data.")
                ReportSection("Railway enquiries",
                    "Live enquiries send the submitted PNR or other search details through the RailExpert adapter to RailKit. Search suggestions use an offline directory. A PNR read from the clipboard is shown in the form for review before submission.")
                ReportSection("Saved data",
                    "Preferences, recent searches, and saved PNR results are stored on this device. Saved PNRs are excluded from Android backup and device transfer. You can move them to the Bin, recover them, or delete them permanently. The Bin also deletes records after the retention period you select.")
                ReportSection("Location and route learning",
                    "GPS and Cell Tower modes require precise location permission and run while the tracker is in the foreground. If you enable route learning, RailExpert stores hashed serving-cell identifiers associated with nearby scheduled stops on this device. RailExpert does not send these readings or learned associations to RailKit.")
                ReportSection("Railway information and external services",
                    "RailExpert is an independent enquiry app. Train status, fares, availability, and disruptions can change. Check the operator’s current information before travel. Booking opens an external provider, and project links open GitHub. Those services apply their own policies.")
            }
            HorizontalDivider()
            Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                OutlinedButton(onClick = {}, enabled = false) {
                    Box(Modifier.size(8.dp).background(Color(0xFFE5484D), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text("More information · Unavailable")
                }
            }
        }
    }
}

@Composable
internal fun LicenseScreen() {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val repoLicense = GitHubPage.LICENSE.url
    Hero("Attribution", "License", "RailExpert’s MIT license and notices for its dependencies and bundled data.")
    LicenseText("RailExpert · MIT License", "licenses/RailExpert-MIT.txt")
    ReportSection(
        "Apache License 2.0",
        "AndroidX and Jetpack Compose, including Material 3, Kotlin Standard Library, kotlinx.coroutines, kotlinx.serialization, JetBrains Annotations, Guava ListenableFuture, and JSpecify."
    )
    LicenseText("Apache License 2.0 · Full text", "licenses/Apache-2.0.txt")
    LicenseText("Railway data and map notices", "railway/NOTICE.txt")
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Button(onClick = { if (repoLicense != null) failed = !openProjectLink(context, repoLicense) },
            enabled = repoLicense != null) { Text("View license on GitHub") }
    }
    if (failed) Text("No browser is available to open GitHub.", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ReportSection(title: String, body: String) {
    Panel {
        Section(title)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LicenseText(title: String, path: String) {
    val assets = LocalContext.current.assets
    val text by produceState<String?>(null, assets, path) {
        value = withContext(Dispatchers.IO) {
            try {
                assets.open(path).bufferedReader().use { it.readText() }.trimEnd()
            } catch (_: java.io.IOException) {
                "This license text is unavailable."
            }
        }
    }
    val content = text
    if (content != null) ReportSection(title, content)
    else Panel {
        Section(title)
        CircularProgressIndicator()
    }
}
