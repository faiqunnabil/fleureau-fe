package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.fasting.City
import io.github.faiqunnabil.fleureau.fasting.matching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Finds a city by name. Null stands for times set by hand. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CitySheet(onPick: (City?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cities by produceState(emptyList<City>()) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("cities.tsv").bufferedReader().useLines { lines ->
                lines.map { line -> line.split('\t').let { City(it[0], it[1]) } }.toList()
            }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(cities, query) { cities.matching(query) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = Thread.Linen
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Title(R.string.city_title)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                label = { Text(stringResource(R.string.city_search)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false)
            )
            LazyColumn(Modifier.weight(1f, fill = false).height(400.dp)) {
                if (query.isBlank()) item { CityRow(stringResource(R.string.city_none)) { onPick(null) } }
                items(found, key = { it.id }) { city -> CityRow(city.name) { onPick(city) } }
                if (cities.isNotEmpty() && found.isEmpty()) item { Hint(R.string.city_unknown) }
            }
        }
    }
}

@Composable
private fun CityRow(name: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge)
    }
}
