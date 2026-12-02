package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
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

@Composable
internal fun ProvenanceMetricCards(report: String) {
    var expanded by remember(report) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        provenanceSections(report).forEach { (header, details) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(4.dp)) {
                    if (details.isBlank()) {
                        Text(header)
                    } else {
                        TextButton(onClick = { expanded = if (expanded == header) null else header }) { Text(header) }
                        if (expanded == header) SelectionContainer { Text(details) }
                    }
                }
            }
        }
    }
}
