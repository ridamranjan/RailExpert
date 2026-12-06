package com.re.railexpert.screen.pnr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.re.railexpert.Action

@Composable
internal fun AddPnrScreen(
    entered: String,
    invalid: Boolean,
    error: String?,
    onEntry: (String) -> Unit,
    onSubmit: () -> Unit,
    onSample: () -> Unit,
    onBack: () -> Unit
) {
    TextButton(onBack) { Text("←  Add PNR") }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Box(Modifier.sizeIn(minWidth = 80.dp, minHeight = 80.dp).padding(12.dp),
                contentAlignment = Alignment.Center) {
                Text("10", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
        }
        Text("Track a new journey", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Text("Enter your 10-digit PNR to check its sample reservation status.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = entered,
                onValueChange = onEntry,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("PNR number") },
                placeholder = { Text("Enter 10 digits") },
                singleLine = true,
                isError = invalid,
                supportingText = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (invalid) "Enter all 10 digits." else "10 digits", Modifier.weight(1f))
                        Text("${entered.length}/10")
                    }
                },
                shape = RoundedCornerShape(15.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() })
            )
            if (error != null) Text(error, color = colors.error)
            Action("Check PNR status", onSubmit)
            TextButton(onSample) { Text("Try a sample PNR") }
        }
    }
    Surface(shape = RoundedCornerShape(20.dp), color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Your journey, saved", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Successful checks save automatically. Open a saved journey any time and refresh when you choose.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
