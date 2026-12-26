package io.github.faiqunnabil.fleureau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.platform.Permission
import io.github.faiqunnabil.fleureau.platform.PhoneBrand

@Composable
fun SetupScreen(
    missing: Set<Permission>,
    brand: PhoneBrand?,
    onRequest: (Permission) -> Unit,
    onOpenBrandSettings: (PhoneBrand) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().linen().verticalScroll(rememberScrollState()).safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = onDone) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.setup_back))
            }
            Text(
                stringResource(R.string.setup_title),
                Modifier.padding(horizontal = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                stringResource(R.string.setup_intro),
                Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.bodyLarge
            )
            Panel {
                Permission.entries.forEach { permission ->
                    PermissionRow(permission, permission !in missing, { onRequest(permission) })
                }
            }
            if (brand != null) BrandPanel(brand, { onOpenBrandSettings(brand) })
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(stringResource(R.string.setup_done))
            }
        }
    }
}

@Composable
private fun PermissionRow(permission: Permission, granted: Boolean, onRequest: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(permission.title), style = MaterialTheme.typography.bodyLarge)
            if (!granted) Hint(permission.hint)
        }
        if (granted) {
            Icon(
                painterResource(R.drawable.ic_check),
                stringResource(R.string.setup_granted),
                tint = MaterialTheme.colorScheme.tertiary
            )
        } else {
            OutlinedButton(onClick = onRequest, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.setup_allow))
            }
        }
    }
}

@Composable
private fun BrandPanel(brand: PhoneBrand, onOpenSettings: () -> Unit) {
    Panel {
        Text(
            stringResource(R.string.brand_title, brand.label),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        Hint(R.string.brand_note)
        stringArrayResource(brand.steps).forEachIndexed { index, step ->
            Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.setup_open_settings))
        }
    }
}
