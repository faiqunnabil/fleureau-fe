package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Breed
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.animal.Species
import io.github.faiqunnabil.fleureau.reminder.ReminderSettings

@Composable
fun AnimalScreen(
    settings: ReminderSettings,
    paired: Boolean,
    onUpdate: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animal = settings.animal
    val pick = { picked: Animal -> onUpdate { it.copy(animal = picked) } }
    Column(
        modifier.scrollingPage(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenBar(R.string.animals_title, onBack)
            if (paired) Hint(R.string.animals_paired)
            AnimalImage(animal, Pose.SITTING, animalName(animal), Modifier.width(200.dp))
            Text(animalName(animal), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Choices {
                Species.entries.forEach { species ->
                    Choice(species.label, animal.breed.species == species) {
                        if (animal.breed.species != species) pick(Animal(Breed.entries.first { it.species == species }))
                    }
                }
            }
            AnimalPanel(
                R.string.animals_breed,
                Breed.entries.filter { it.species == animal.breed.species }.map(::Animal),
                isSelected = { it.breed == animal.breed },
                label = { it.breed.label },
                onPick = pick
            )
            AnimalPanel(
                R.string.animals_coat,
                animal.breed.coats.map { Animal(animal.breed, it) },
                isSelected = { it == animal },
                label = { it.coat.label },
                onPick = pick
            )
        }
    }
}

@Composable
private fun animalName(animal: Animal) = "${stringResource(animal.breed.label)}, ${stringResource(animal.coat.label)}"

@Composable
private fun Choices(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Choice(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(stringResource(label)) }, Modifier.heightIn(min = 48.dp))
}

@Composable
private fun AnimalPanel(
    @StringRes title: Int,
    animals: List<Animal>,
    isSelected: (Animal) -> Boolean,
    label: (Animal) -> Int,
    onPick: (Animal) -> Unit
) {
    Panel {
        Title(title)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            animals.forEach { animal ->
                key(animal) { AnimalCard(animal, stringResource(label(animal)), isSelected(animal)) { onPick(animal) } }
            }
        }
    }
}

@Composable
private fun AnimalCard(animal: Animal, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        selected = selected,
        onClick = { if (!selected) onClick() },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) Thread.PaleLavender else Thread.Paper,
        border = BorderStroke(2.dp, if (selected) Thread.DeepLavender else Thread.Seam)
    ) {
        Column(Modifier.width(92.dp).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimalImage(animal, Pose.SITTING, null, Modifier.fillMaxWidth(), sampleSize = 2)
            Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ScreenBar(@StringRes title: Int, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.setup_back))
        }
        Text(
            stringResource(title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium
        )
    }
}

/** The top of a page in the bottom bar. */
@Composable
internal fun TabBar(@StringRes title: Int, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(title),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium
        )
        SettingsButton(onOpenSettings)
    }
}

@Composable
internal fun SettingsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.home_settings))
    }
}
