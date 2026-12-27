package io.github.faiqunnabil.fleureau.couple

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.faiqunnabil.fleureau.BuildConfig
import io.github.faiqunnabil.fleureau.container
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private const val PATIENCE_SECONDS = 10L

/** Lets the server wake this phone at once through Firebase. Without it, a poke waits for the next regular sync. */
object Push {
    private val available = BuildConfig.FIREBASE_APP.isNotEmpty()

    fun start(context: Context) {
        if (!available) return
        val options = FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FIREBASE_PROJECT)
            .setApplicationId(BuildConfig.FIREBASE_APP)
            .setApiKey(BuildConfig.FIREBASE_KEY)
            .setGcmSenderId(BuildConfig.FIREBASE_SENDER)
            .build()
        FirebaseApp.initializeApp(context, options)
    }

    /** Google only hears from this phone while it has a partner. */
    fun listen(wanted: Boolean) {
        if (!available) return
        val messaging = FirebaseMessaging.getInstance()
        if (messaging.isAutoInitEnabled == wanted) return
        messaging.isAutoInitEnabled = wanted
        if (wanted) messaging.register() else messaging.unregister()
    }

    /** What the server addresses this phone with, or null when Google cannot be reached. */
    suspend fun address(): String? = if (available) {
        withContext(Dispatchers.IO) {
            try {
                Tasks.await(FirebaseInstallations.getInstance().id, PATIENCE_SECONDS, TimeUnit.SECONDS)
            } catch (_: ExecutionException) {
                null
            } catch (_: TimeoutException) {
                null
            }
        }
    } else {
        null
    }
}

// onRegistered replaces onNewToken when installation IDs are used.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class PushService : FirebaseMessagingService() {
    override fun onRegistered(installationId: String) = SyncWorker.soon(this)

    /** Runs on a background thread. The message says nothing itself, it only asks to look at the server. */
    override fun onMessageReceived(message: RemoteMessage) {
        val result = runBlocking { container.couple?.sync() }
        if (result == CoupleResult.OFFLINE) SyncWorker.soon(this)
    }
}
