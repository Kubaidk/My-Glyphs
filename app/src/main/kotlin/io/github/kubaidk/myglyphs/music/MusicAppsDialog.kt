package io.github.kubaidk.myglyphs.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.rules.AppEntry
import io.github.kubaidk.myglyphs.rules.AppIcon
import io.github.kubaidk.myglyphs.rules.AppSearch

@Composable
fun MusicAppsDialog(
    apps: List<AppEntry>,
    chosen: Set<String>,
    onChoose: (packageName: String, isChosen: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    // Chosen ones first, but only when opened: rows must not jump away under the finger.
    val sorted = remember(apps) { apps.sortedByDescending { it.packageName in chosen } }
    val shown = remember(sorted, query) { sorted.filter { AppSearch.matches(it.label, query) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.music_apps)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.rule_edit_search_apps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().height(400.dp)) {
                    items(shown, key = { it.packageName }) { app ->
                        val isChosen = app.packageName in chosen
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(isChosen, role = Role.Checkbox) { onChoose(app.packageName, it) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AppIcon(app.packageName, Modifier.size(32.dp))
                            Text(app.label, Modifier.weight(1f))
                            Checkbox(checked = isChosen, onCheckedChange = null)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.music_apps_done)) } },
    )
}
