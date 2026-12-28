# Fleureau

> A drink-water reminder for Android that is hard to ignore: a stitched cat or hamster lies down on your screen and does not move until you have had a glass.

[![CI](https://github.com/faiqunnabil/fleureau-fe/actions/workflows/ci.yml/badge.svg)](https://github.com/faiqunnabil/fleureau-fe/actions/workflows/ci.yml)
![Android 8.0 or newer](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin 2.5](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white)

![Four screens of Fleureau: a cat lying across a reminder, the riverside garden, the partner's day, and a week of drinking](.github/assets/screens.png)

**Fleureau** joins the French *fleur* (flower) and *eau* (water): the water you drink makes a garden grow. Say it "fluh-ROH", /flœ.ʁo/.

The app is made for two people who remind each other, and works just as well alone. Its language is Indonesian.

## Features

- **A reminder that stays:** it covers whatever app is open and lights up a locked screen. It repeats after 10 and 20 minutes, then counts as missed. "Later" waits 10 minutes.
- **As loud as you like:** sound and vibration have separate switches, the sound can be a meow or a recording of your own, and a notification can replace the full screen. Sleeping hours stay quiet, one tap keeps the next one to three hours silent, a volume button silences a ring, and a phone call sends the animal away.
- **Realistic portions:** a daily target is split over a rhythm of 1, 1.5, 2, 3 or 4 hours, at most 350 ml at a time. Rhythms that would need more are blocked.
- **Fasting mode:** reminders move to the time between iftar and imsak, with a pause for sleep. Pick your city in Indonesia and iftar and imsak follow the official timetable every day, also offline.
- **Quick logging** from the reminder, the app, or a home screen widget, which also shows the other person's day.
- **A garden that grows:** reached targets and points buy 15 flowers and 32 other things for three lands. Every month starts a new garden, and any month can be saved as a picture with the time of day and the weather you like (Android 10 or newer).
- **Follows the day:** the home scene, the garden and the reminder turn from morning to night, with stars and glowing garden lamps.
- **Weather, if you like:** the home scene and the garden follow the forecast for your city, from sun and clouds to fog, drizzle, rain and thunder. A hot hour comes with a nudge to drink, but never changes your target.
- **History:** charts per day, week and month, and the reminders that are missed most.
- **Animals:** 10 cat and 6 hamster breeds, 75 looks in total.
- **Two phones, one garden:** see each other's day, plant together, and poke each other at most every 30 minutes. This needs [your own server](#connect-two-phones).
- **Symptom diary**, optional, with a summary to show to a doctor.
- **Hard to stop:** survives restarts, app updates, and clock or time-zone changes, and checks every permission it needs, including the lock screen switches of Xiaomi phones.

## Privacy

There are no accounts, ads or analytics. Without a server, everything stays on the phone, except the city you may pick for the fasting times or the weather.

| Data | Alone | Two phones connected |
|---|---|---|
| Nickname, animal, today's amount and target, streak, time of the last drink | On the phone | Also on your server |
| Garden | On the phone | Also on your server |
| Identifier Google gives this installation | Not created | On your server, if Firebase is set up |
| Drink history | On the phone | On the phone |
| Symptom diary | On the phone | On the phone |
| Your own reminder sound | On the phone | On the phone |
| City for the fasting times | Asked from [myQuran](https://api.myquran.com) | Asked from [myQuran](https://api.myquran.com) |
| City for the weather | Its position asked from [Open-Meteo](https://open-meteo.com) | Its position asked from [Open-Meteo](https://open-meteo.com) |

The city list is part of the app and location is never used. Only after you pick a city does the app download its timetable, which the Ministry of Religious Affairs publishes and myQuran serves. That request contains the city and the month. For the weather, the app sends the coordinates of the city you picked, not yours, and only while it is open.

With Firebase, Google sees when a phone is woken, but not why.

## Getting started

You need:

- JDK 17 or newer
- Android SDK with platform 37.2
- A phone or emulator with Android 8.0 (API 26) or newer

```sh
git config core.hooksPath .githooks   # format check before each commit
./gradlew assembleDebug
```

Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties` file (`sdk.dir=...`).

To build a signed release, copy `keystore.properties.example` to `keystore.properties`, fill it in, and run `./gradlew assembleRelease`. Keep the keystore safe: an update signed with another key cannot be installed over the app.

### Connect two phones

Run [fleureau-be](https://github.com/faiqunnabil/fleureau-be), then copy `server.properties.example` to `server.properties` and set its address. A build without it hides everything about pairing.

Pokes arrive within seconds if you also fill in the `firebase.*` values from the `google-services.json` of your own Firebase project and give the server its service account. Without them, a phone finds a poke at its next sync.

## Development

```sh
./gradlew spotlessCheck lintDebug testDebugUnitTest
```

CI runs the same checks, builds the app, and looks for known vulnerabilities in the dependencies. `./gradlew spotlessApply` fixes formatting. Dependencies are locked in `app/gradle.lockfile`; after changing a version run `./gradlew :app:dependencies --write-locks`.

Commits follow [Conventional Commits](https://www.conventionalcommits.org/).

## How it works

| Part | Role |
|---|---|
| `reminder/ReminderEngine` | Pure decision logic: what rings, repeats, or counts as missed |
| `reminder/ReminderCoordinator` | Runs one event at a time and stores the result |
| `progress/` | Points, streak, missed times and patterns, all derived from the log |
| `fasting/` | Cities, their official timetable kept for offline use, and the offer around Ramadan |
| `weather/` | The forecast for the chosen city, kept for the hours without a connection |
| `garden/` | What can be planted, what it costs, the lands, and undo |
| `couple/` | Pairing and sync. The phone stays the source of truth and works offline |
| `data/` | Settings in DataStore, everything else in Room |
| `animal/` | The catalogue behind the pictures in `assets/animals` |
| `platform/` | Exact alarm, foreground service, overlay, lock-screen activity, sound |
| `ui/` | Jetpack Compose screens |
| `widget/` | Home screen widget, built with Glance |

A single exact alarm always points at the next decision, so nothing runs between reminders. A paired phone also syncs after a change, while the app is open, and about every 15 minutes in the background.

### Why these choices

- **Exact alarm instead of WorkManager** for reminders: background work may be delayed by many minutes, a reminder may not.
- **Room and DataStore on the phone, server optional:** reminders and logging never depend on a connection.
- **Your own server instead of a hosted database:** the shared data is small, and you decide where it lives. Firebase only wakes the phone, and the app works without it.

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## Credits

- Weather: [Open-Meteo.com](https://open-meteo.com) (CC BY 4.0), free for apps without ads or subscriptions. City positions: [Wikidata](https://www.wikidata.org) (CC0 1.0)
- Sounds: water drops made from ["water drop 1" by beskhu](https://freesound.org/people/beskhu/sounds/273870/) (CC0 1.0), meow made from ["Cat Meow3" by steffcaffrey](https://freesound.org/people/steffcaffrey/sounds/262314/) (CC0 1.0). The bell and the music box are synthesized for this project and under its MIT License
- Fonts: [Grandstander](licenses/Grandstander-OFL.txt) and [Albert Sans](licenses/AlbertSans-OFL.txt) (SIL OFL 1.1)
- Illustrations: drawn for this project, see below

## License

The source code is under the [MIT License](LICENSE). The illustrations, the app icon and the name "Fleureau" are [not covered](licenses/Artwork.txt): build the app with them for yourself, but replace them in anything you publish. The fonts and the recorded sounds keep their own licenses, listed above.
