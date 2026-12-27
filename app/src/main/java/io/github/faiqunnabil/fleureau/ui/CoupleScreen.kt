package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.couple.Couple
import io.github.faiqunnabil.fleureau.couple.CoupleResult
import io.github.faiqunnabil.fleureau.couple.Invite
import io.github.faiqunnabil.fleureau.couple.Partner
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val NAME_LENGTH = 20
private const val CODE_LENGTH = 6

@Composable
private fun rememberNow() = produceState(Instant.now()) {
    while (true) {
        delay(1_000)
        value = Instant.now()
    }
}

private fun clock(at: Instant): String = clockFormat.format(at.atZone(ZoneId.systemDefault()))

@Composable
fun CoupleScreen(
    couple: Couple,
    task: CoupleTask,
    onInvite: (String) -> Unit,
    onJoin: (String, String) -> Unit,
    onLeave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().linen().verticalScroll(rememberScrollState()).safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenBar(R.string.couple_title, onBack)
            if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            task.problem?.let { Problem(it) }
            if (couple.paired) Paired(couple, task.busy, onLeave) else Pairing(couple, task.busy, onInvite, onJoin)
            Hint(R.string.couple_privacy, Modifier.padding(horizontal = 8.dp))
        }
    }
}

private val CoupleResult.label: Int
    @StringRes get() = when (this) {
        CoupleResult.OFFLINE -> R.string.couple_offline
        CoupleResult.WRONG_CODE -> R.string.couple_wrong_code
        CoupleResult.TOO_SOON -> R.string.couple_too_soon
        CoupleResult.FAILED, CoupleResult.DONE -> R.string.couple_failed
    }

@Composable
private fun Problem(problem: CoupleResult) {
    Panel(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) {
        Text(stringResource(problem.label), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Pairing(couple: Couple, busy: Boolean, onInvite: (String) -> Unit, onJoin: (String, String) -> Unit) {
    var typedName by rememberSaveable { mutableStateOf(couple.name) }
    var code by rememberSaveable { mutableStateOf("") }
    val name = typedName.trim()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.couple_intro),
            Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyLarge
        )
        Panel {
            Field(typedName, R.string.couple_name, KeyboardCapitalization.Words) { typedName = it.take(NAME_LENGTH) }
        }
        Panel {
            Title(R.string.couple_invite_title)
            couple.invite?.let { Code(it) }
            val label = if (couple.invite == null) R.string.couple_invite else R.string.couple_invite_again
            Action(stringResource(label), enabled = !busy && name.isNotEmpty()) { onInvite(name) }
        }
        Panel {
            Title(R.string.couple_join_title)
            Field(code, R.string.couple_code, KeyboardCapitalization.Characters) { typed ->
                code = typed.filter(Char::isLetterOrDigit).uppercase().take(CODE_LENGTH)
            }
            Action(
                stringResource(R.string.couple_join),
                enabled = !busy && name.isNotEmpty() && code.length == CODE_LENGTH
            ) {
                onJoin(name, code)
            }
        }
        Hint(R.string.couple_merge, Modifier.padding(horizontal = 8.dp))
    }
}

@Composable
private fun Code(invite: Invite) {
    val now by rememberNow()
    if (invite.expiresAt <= now) {
        Text(stringResource(R.string.couple_code_expired))
        return
    }
    SelectionContainer {
        Text(invite.code, letterSpacing = 6.sp, style = MaterialTheme.typography.displayMedium)
    }
    Text(stringResource(R.string.couple_code_until, clock(invite.expiresAt)))
}

@Composable
private fun Field(value: String, @StringRes label: Int, capitals: KeyboardCapitalization, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = capitals, autoCorrectEnabled = false)
    )
}

@Composable
private fun Action(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(label)
    }
}

@Composable
private fun Paired(couple: Couple, busy: Boolean, onLeave: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val name = couple.partner?.name ?: stringResource(R.string.partner_unnamed)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            Text(stringResource(R.string.couple_paired, name), style = MaterialTheme.typography.titleLarge)
            if (couple.partner == null) Hint(R.string.partner_waiting)
        }
        WideButton(R.string.couple_leave, enabled = !busy) { asking = true }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.couple_leave_ask)) },
            text = { Text(stringResource(R.string.couple_leave_hint)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onLeave()
                    }
                ) { Text(stringResource(R.string.couple_leave_yes)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.time_cancel)) } }
        )
    }
}

/** The partner's day on the home screen, or the way to get connected. */
@Composable
internal fun PartnerPanel(couple: Couple, task: CoupleTask, onOpen: () -> Unit, onPoke: () -> Unit) {
    if (!couple.paired) {
        WideButton(R.string.couple_open, onClick = onOpen)
        return
    }
    val now by rememberNow()
    val partner = couple.partner
    val name = partner?.name ?: stringResource(R.string.partner_unnamed)
    Panel {
        Text(name, style = MaterialTheme.typography.titleMedium)
        if (partner == null) Hint(R.string.partner_waiting) else PartnerDay(partner, now)
        Action(stringResource(R.string.poke, name), enabled = !task.busy && couple.pokeReadyAt <= now, onPoke)
        task.problem?.let { Text(stringResource(it.label), color = MaterialTheme.colorScheme.error) }
        if (couple.pokeReadyAt > now) {
            Text(
                stringResource(R.string.poke_again, clock(couple.pokeReadyAt.plusSeconds(59))),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PartnerDay(partner: Partner, now: Instant) {
    if (partner.dayEndsAt <= now) {
        Hint(R.string.partner_no_news)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.partner_amount, litres(partner.drunkMl), litres(partner.targetMl)),
            style = MaterialTheme.typography.headlineSmall
        )
        LinearProgressIndicator(
            progress = { (partner.drunkMl.toFloat() / partner.targetMl.coerceAtLeast(1)).coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = Thread.Seam,
            drawStopIndicator = {}
        )
        val last = partner.lastDrinkAt
        Text(
            if (last == null) {
                stringResource(R.string.partner_not_yet)
            } else {
                stringResource(R.string.partner_last_drink, clock(last))
            }
        )
        if (partner.streak > 0) Text(stringResource(R.string.partner_streak, partner.streak))
    }
}
