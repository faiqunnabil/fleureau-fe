# Fleureau

A drink-water reminder for Android that is hard to ignore: a stitched cat or hamster lies down on your screen and does not move until you have had a glass.

The name joins the French *fleur* (flower) and *eau* (water). The app's language is Indonesian.

## What it does today

- Rings on a fixed rhythm (every 1, 1.5, 2, 3 or 4 hours) outside your sleeping hours.
- Splits a daily target into equal portions of at most 350 ml, and blocks rhythms that would need more at once.
- Logs drinks from the reminder, the app, or a home screen widget, and shows the day so far.
- Turns reached targets and points into a garden: 15 flowers and 32 objects on three lands, placed freely, one garden per month.
- Saves the garden of any month as a picture and offers to share it (Android 10 or newer).
- Charts days, weeks and months, and lists the reminders that are missed most.
- Keeps an optional symptom diary with a summary to show to a doctor. It never leaves the phone.
- Offers 10 cat and 6 hamster breeds, 75 looks in total, for you and your partner.
- Connects two phones, if you run your own server: see each other's day, plant one garden together, and poke each other at most every 30 minutes.
- Covers whatever app is open, or shows only a notification if you prefer.
- Sound and vibration have separate switches. With both off the screen appears in silence.
- Repeats after 10 and 20 minutes, then records the reminder as missed. "Later" waits 10 minutes.
- Survives restarts, app updates, and clock or time-zone changes.
- Checks the permissions it needs, including the lock screen switches of Xiaomi phones, and explains what else keeps a phone from stopping it.

Without a server, everything stays on the phone. Once two phones are paired, the server gets a nickname, the chosen animal, today's amount and target, the streak, the time of the last drink, and the garden. With Firebase set up, it also gets the identifier Google gives this installation, and Google sees when a phone is woken, but not why. Drink history and the symptom diary are never sent.

## Requirements

- JDK 17 or newer
- Android SDK with platform 37.2
- A phone or emulator with Android 8.0 (API 26) or newer

## Build

```sh
git config core.hooksPath .githooks   # format check before each commit
./gradlew assembleDebug
```

Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties` file (`sdk.dir=...`).

To build a signed release, copy `keystore.properties.example` to `keystore.properties`, fill it in, and run `./gradlew assembleRelease`. Keep the keystore safe: an update signed with another key cannot be installed over the app.

To connect two phones, run [fleureau-be](https://github.com/faiqunnabil/fleureau-be), copy `server.properties.example` to `server.properties` and set its address. A build without it hides everything about pairing.

Pokes arrive within seconds if you also fill in the `firebase.*` values from the `google-services.json` of your own Firebase project and give the server its service account. Without them, a phone finds a poke at its next sync.

## Checks

```sh
./gradlew spotlessCheck lintDebug testDebugUnitTest
```

`./gradlew spotlessApply` fixes formatting. Dependencies are locked in `app/gradle.lockfile`; after changing a version run `./gradlew :app:dependencies --write-locks`.

## How it works

| Part | Role |
|---|---|
| `reminder/ReminderEngine` | Pure decision logic: what rings, repeats, or counts as missed |
| `reminder/ReminderCoordinator` | Runs one event at a time and stores the result |
| `progress/` | Points, streak, missed times and patterns, all derived from the log |
| `garden/` | What can be planted, what it costs, the lands, and undo |
| `couple/` | Pairing and sync. The phone stays the source of truth and works offline |
| `data/` | Settings in DataStore, everything else in Room |
| `animal/` | The catalogue behind the pictures in `assets/animals` |
| `platform/` | Exact alarm, foreground service, overlay, lock-screen activity, sound |
| `ui/` | Jetpack Compose screens |
| `widget/` | Home screen widget, built with Glance |

A single exact alarm always points at the next decision, so nothing runs between reminders. A paired phone also syncs after a change, while the app is open, and about every 15 minutes in the background.

## Credits

- Sound: made from ["water drop 1" by beskhu](https://freesound.org/people/beskhu/sounds/273870/) (CC0 1.0)
- Fonts: [Grandstander](licenses/Grandstander-OFL.txt) and [Albert Sans](licenses/AlbertSans-OFL.txt) (SIL OFL 1.1)
- Illustrations: drawn for this project
