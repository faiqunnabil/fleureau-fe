package io.github.faiqunnabil.fleureau.ui

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.couple.Couple
import io.github.faiqunnabil.fleureau.couple.CoupleResult
import io.github.faiqunnabil.fleureau.couple.Invite
import io.github.faiqunnabil.fleureau.couple.Partner
import java.text.BreakIterator
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val NAME_LENGTH = 20
private const val COUNT_FROM = 16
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
    partnerAnimal: Animal,
    onInvite: (String) -> Unit,
    onJoin: (String, String) -> Unit,
    onPoke: () -> Unit,
    onLeave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onRename: (String) -> Unit = {}
) {
    Column(
        modifier.scrollingPage(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (couple.paired) {
                TabBar(R.string.couple_tab, onOpenSettings)
                task.problem?.let { Problem(it) }
                PartnerPanel(couple, partnerAnimal, task.busy, onPoke)
                OwnName(couple.name, onRename)
                Leave(task.busy, onLeave)
            } else {
                ScreenBar(R.string.couple_title, onBack)
                if (task.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                task.problem?.let { Problem(it) }
                Pairing(couple, task.busy, onInvite, onJoin)
            }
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
        Benefits(Modifier.padding(horizontal = 8.dp))
        Panel {
            NameField(typedName) { typedName = it }
            if (name.isEmpty()) Hint(R.string.couple_name_first)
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
        Question(R.string.couple_ask_sent, R.array.couple_sent) {
            Text(stringResource(R.string.couple_not_sent), style = MaterialTheme.typography.labelLarge)
        }
        Question(R.string.couple_ask_garden, R.array.couple_garden)
    }
}

@Composable
private fun Question(@StringRes question: Int, @ArrayRes answers: Int, note: @Composable () -> Unit = {}) {
    Panel {
        Title(question)
        stringArrayResource(answers).forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("\u2022")
                Text(it, Modifier.weight(1f))
            }
        }
        note()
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

/** Cuts between whole characters, so an emoji at the limit is left out instead of broken. */
internal fun shortName(typed: String): String {
    val name = typed.filterNot(Char::isISOControl)
    if (name.length <= NAME_LENGTH) return name
    val characters = BreakIterator.getCharacterInstance().apply { setText(name) }
    return name.take(characters.preceding(NAME_LENGTH + 1))
}

@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    Field(
        name,
        R.string.couple_name,
        KeyboardCapitalization.Words,
        note = "${name.length}/$NAME_LENGTH".takeIf { name.length >= COUNT_FROM }
    ) { onChange(shortName(it)) }
}

@Composable
private fun OwnName(name: String, onRename: (String) -> Unit) {
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.couple_name), style = MaterialTheme.typography.bodySmall)
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            TextButton(onClick = { typed = name }) { Text(stringResource(R.string.couple_rename)) }
        }
    }
    typed?.let { draft ->
        AlertDialog(
            onDismissRequest = { typed = null },
            title = { Text(stringResource(R.string.couple_rename_title)) },
            text = { NameField(draft) { typed = it } },
            confirmButton = {
                TextButton(
                    onClick = {
                        typed = null
                        onRename(draft.trim())
                    },
                    enabled = draft.isNotBlank()
                ) { Text(stringResource(R.string.flare_save)) }
            },
            dismissButton = { TextButton(onClick = { typed = null }) { Text(stringResource(R.string.time_cancel)) } }
        )
    }
}

@Composable
private fun Field(
    value: String,
    @StringRes label: Int,
    capitals: KeyboardCapitalization,
    note: String? = null,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        supportingText = note?.let { { Text(it) } },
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
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Leave(busy: Boolean, onLeave: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    WideButton(R.string.couple_leave, enabled = !busy) { asking = true }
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

@Composable
private fun Benefits(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.couple_benefits), style = MaterialTheme.typography.bodyLarge)
        listOf(
            R.drawable.ic_drop to R.string.couple_benefit_day,
            R.drawable.ic_flower to R.string.couple_benefit_garden,
            R.drawable.ic_heart to R.string.couple_benefit_poke
        ).forEach { (icon, text) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(icon), null, Modifier.size(22.dp))
                Text(stringResource(text), Modifier.weight(1f))
            }
        }
    }
}

/** Shown on the home screen until the phones are connected or the card is put away. */
@Composable
internal fun InviteCard(onOpen: () -> Unit, onHide: () -> Unit) {
    Surface(
        color = Thread.DeepLavender,
        contentColor = Color.White,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title(R.string.couple_card)
            Text(stringResource(R.string.couple_card_hint))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(Thread.Paper, Thread.Navy)
                ) { Text(stringResource(R.string.couple_join)) }
                TextButton(
                    onClick = onHide,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                ) { Text(stringResource(R.string.couple_later)) }
            }
        }
    }
}

/** The partner's day in one line on the home screen. */
@Composable
internal fun PartnerLine(partner: Partner?, onOpen: () -> Unit) {
    val now by rememberNow()
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, Thread.Seam)
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                partner?.name ?: stringResource(R.string.partner_unnamed),
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                if (partner == null || partner.dayEndsAt <= now) {
                    stringResource(R.string.partner_no_news)
                } else {
                    stringResource(R.string.amount_of_target, litres(partner.drunkMl), litres(partner.targetMl))
                }
            )
            Icon(painterResource(R.drawable.ic_next), null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PartnerPanel(couple: Couple, animal: Animal, busy: Boolean, onPoke: () -> Unit) {
    val now by rememberNow()
    val partner = couple.partner
    val name = partner?.name ?: stringResource(R.string.partner_unnamed)
    Panel {
        AnimalImage(animal, Pose.SITTING, null, Modifier.width(140.dp).align(Alignment.CenterHorizontally))
        Text(name, style = MaterialTheme.typography.titleLarge)
        if (partner == null) Hint(R.string.partner_waiting) else PartnerDay(partner, now)
        Action(stringResource(R.string.poke, name), enabled = !busy && couple.pokeReadyAt <= now, onPoke)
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
            stringResource(R.string.amount_of_target, litres(partner.drunkMl), litres(partner.targetMl)),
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
