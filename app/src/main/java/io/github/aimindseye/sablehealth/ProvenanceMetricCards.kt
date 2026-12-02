package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal fun provenanceSections(report: String): List<Pair<String, String>> =
    report.split("\n\n").filter { it.isNotBlank() }.map { it.substringBefore('\n') to it.substringAfter('\n', "") }

internal fun provenanceHeaderLabel(header: String): String {
    val metric = header.substringBefore(": ")
    return when (header.substringAfter(": ", "")) {
        "COMPLETE" -> "$metric · Checked"
        "PARTIAL" -> "$metric · Partial (page limit)"
        "READ_ERROR" -> "$metric · Read error"
        "NOT_GRANTED" -> "$metric · Access not granted"
        else -> header
    }
}

internal fun provenanceDetailsLabel(details: String): String =
    details
        .replace("NO_RECORDS", "No records returned")
        .replace("writer=", "Writer: ")
        .replace(" device=", "\nDevice: ")
        .replace(" type=", "\nType: ")
        .replace(" method=", "\nMethod: ")
        .replace("MISSING", "Not supplied")
        .replace("UNKNOWN", "Unknown")
        .replace("OTHER", "Other")

@Composable
internal fun ProvenanceMetricCards(report: String) {
    var expanded by remember(report) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        provenanceSections(report).forEach { (header, details) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(4.dp)) {
                    if (details.isBlank()) {
                        Text(provenanceHeaderLabel(header), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        TextButton(onClick = { expanded = if (expanded == header) null else header }) {
                            Text(provenanceHeaderLabel(header))
                        }
                        if (expanded == header) {
                            SelectionContainer {
                                Text(provenanceDetailsLabel(details), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
