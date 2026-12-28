package io.github.faiqunnabil.fleureau.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.faiqunnabil.fleureau.MainActivity
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.Today
import io.github.faiqunnabil.fleureau.WidgetState
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import io.github.faiqunnabil.fleureau.container
import io.github.faiqunnabil.fleureau.couple.Partner
import io.github.faiqunnabil.fleureau.platform.ReminderReceiver
import io.github.faiqunnabil.fleureau.ui.Thread
import io.github.faiqunnabil.fleureau.ui.clockFormat
import io.github.faiqunnabil.fleureau.ui.litres
import io.github.faiqunnabil.fleureau.ui.loadAnimal
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private val SMALL = DpSize(110.dp, 110.dp)
private val WIDE = DpSize(220.dp, 110.dp)
private val TALL = DpSize(110.dp, 170.dp)
private val WIDE_TALL = DpSize(220.dp, 140.dp)
private val LONG = DpSize(110.dp, 290.dp)
private val BIG = DpSize(220.dp, 210.dp)
private val navy = ColorProvider(Thread.Navy)

/** Progress, the next reminder, and one tap to log a portion without opening the app. */
class DrinkWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL, WIDE_TALL, LONG, BIG))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = context.container.widget
        val first = flow.first()
        provideContent {
            val state by flow.collectAsState(first)
            WidgetContent(state)
        }
    }
}

class DrinkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = DrinkWidget()
}

@Composable
internal fun WidgetContent(state: WidgetState) {
    val context = LocalContext.current
    val today = state.today
    val animal = today.settings.animal
    val picture = remember(animal) { ImageProvider(loadAnimal(context, animal, Pose.SITTING, sampleSize = 2)) }
    val size = LocalSize.current
    val roomForTwo = size.width >= WIDE.width || size.height >= TALL.height
    Column(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_cloth)).padding(10.dp)
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (state.partner != null && roomForTwo) {
            Together(state, state.partner)
        } else if (size.width >= WIDE.width) {
            Row(
                GlanceModifier.fillMaxWidth().defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(picture, contentDescription = null, GlanceModifier.width(76.dp))
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) { Progress(today, details = size.height >= WIDE_TALL.height) }
            }
        } else {
            if (size.height >= TALL.height) {
                Image(picture, contentDescription = null, GlanceModifier.fillMaxWidth().defaultWeight())
            } else {
                Spacer(GlanceModifier.defaultWeight())
            }
            Progress(today, details = size.height >= TALL.height)
            if (size.height < TALL.height) Spacer(GlanceModifier.defaultWeight())
        }
        Spacer(GlanceModifier.height(6.dp))
        Box(
            GlanceModifier.fillMaxWidth().height(48.dp).background(ImageProvider(R.drawable.widget_button))
                .clickable(actionSendBroadcast(ReminderReceiver.logIntent(context))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                context.getString(R.string.amount_save, today.settings.portionMl),
                style = TextStyle(ColorProvider(Thread.Paper), 15.sp, FontWeight.Medium),
                maxLines = 1
            )
        }
    }
}

/** Side by side on a wide widget, otherwise one above the other. */
@Composable
private fun ColumnScope.Together(state: WidgetState, partner: Partner) {
    val size = LocalSize.current
    val settings = state.today.settings
    val news = partner.takeIf { it.dayEndsAt > Instant.now() }
    val names = size.width < WIDE.width || size.height >= WIDE_TALL.height
    val own = @Composable { modifier: GlanceModifier ->
        Person(settings.animal, state.name, state.today.totalMl, settings.dailyTargetMl, names, modifier)
    }
    val other = @Composable { modifier: GlanceModifier ->
        Person(settings.partnerAnimal, partner.name, news?.drunkMl, partner.targetMl, names, modifier)
    }
    if (size.width >= WIDE.width) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            own(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(10.dp))
            other(GlanceModifier.defaultWeight())
        }
    } else {
        Column(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            own(GlanceModifier.fillMaxWidth())
            Spacer(GlanceModifier.height(6.dp))
            other(GlanceModifier.fillMaxWidth())
        }
    }
}

/** Without [drunkMl] there is no news from today. */
@Composable
private fun Person(
    animal: Animal,
    name: String,
    drunkMl: Int?,
    targetMl: Int,
    showName: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val context = LocalContext.current
    val picture = remember(animal) { ImageProvider(loadAnimal(context, animal, Pose.SITTING, sampleSize = 2)) }
    val description = name.takeUnless { showName }
    val size = LocalSize.current
    if (size == BIG || size == LONG) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(picture, description, GlanceModifier.size(if (size == BIG) 84.dp else 52.dp))
            Amount(name, drunkMl, targetMl, showName)
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Image(picture, description, GlanceModifier.size(36.dp))
            Spacer(GlanceModifier.width(6.dp))
            Column(GlanceModifier.defaultWeight()) { Amount(name, drunkMl, targetMl, showName) }
        }
    }
}

@Composable
private fun Amount(name: String, drunkMl: Int?, targetMl: Int, showName: Boolean) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxWidth()) {
        if (showName) Text(name, style = TextStyle(navy, 12.sp), maxLines = 1)
        if (drunkMl == null) {
            Text(context.getString(R.string.widget_no_news), style = TextStyle(navy, 12.sp), maxLines = 2)
        } else {
            Text(
                context.getString(R.string.litres, litres(drunkMl)),
                style = TextStyle(navy, 16.sp, FontWeight.Bold),
                maxLines = 1
            )
            ProgressBar(drunkMl.toFloat() / targetMl.coerceAtLeast(1))
        }
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    LinearProgressIndicator(
        progress.coerceAtMost(1f),
        GlanceModifier.fillMaxWidth().height(6.dp),
        ColorProvider(Thread.DeepLavender),
        ColorProvider(Thread.Seam)
    )
}

@Composable
private fun Progress(today: Today, details: Boolean) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxWidth()) {
        Text(
            context.getString(R.string.litres, litres(today.totalMl)),
            style = TextStyle(navy, 20.sp, FontWeight.Bold),
            maxLines = 1
        )
        ProgressBar(today.progress)
        if (details) {
            val next = today.nextAt?.atZone(ZoneId.systemDefault())
            Text(
                if (next != null) {
                    context.getString(R.string.widget_next, clockFormat.format(next))
                } else {
                    context.getString(R.string.home_target, litres(today.settings.dailyTargetMl))
                },
                style = TextStyle(navy, 13.sp),
                maxLines = 1
            )
        }
    }
}
