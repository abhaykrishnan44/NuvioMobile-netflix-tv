package com.nuvio.app.features.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioSurfaceCard

/**
 * Self-contained card for importing a profile's Netflix Viewing History CSV locally.
 * Kept isolated from upstream ProfileEditScreen logic for clean rebases.
 */
@Composable
fun NetflixCsvImportCard(
    profileIndex: Int?,
    modifier: Modifier = Modifier,
) {
    val seeds by LocalWatchHistoryStore.seedsByProfile.collectAsStateWithLifecycle()
    val effectiveIndex = profileIndex ?: 1
    val existingSeed = seeds[effectiveIndex]

    var expanded by remember { mutableStateOf(false) }
    var csvDraft by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    NuvioSurfaceCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Netflix Watch History (Local)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = existingSeed?.let {
                    "Imported: ${it.summary.uniqueSeries} series, ${it.summary.uniqueMovies} movies (${it.summary.totalRows} rows)"
                } ?: "Optional: paste this profile's NetflixViewingHistory.csv to seed local history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (expanded) {
                OutlinedTextField(
                    value = csvDraft,
                    onValueChange = { csvDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paste CSV contents") },
                    maxLines = 5,
                )
                Button(
                    onClick = {
                        if (csvDraft.isBlank()) {
                            statusMessage = "CSV text is empty."
                        } else {
                            val seed = LocalWatchHistoryStore.importCsvForProfile(effectiveIndex, csvDraft)
                            statusMessage = "Saved ${seed.summary.uniqueSeries} series and ${seed.summary.uniqueMovies} movies."
                            csvDraft = ""
                            expanded = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Parse & Save Locally")
                }
            } else {
                Button(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (existingSeed != null) "Replace Netflix CSV" else "Import Netflix CSV")
                }
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
