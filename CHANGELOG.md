# Changelog

All notable changes are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.18.0] - 2026-12-29

### Added

- The nickname can be changed while the phones are connected

## [0.17.1] - 2026-12-29

### Fixed

- The title of the garden sat higher and was smaller than on the other tabs
- An emoji at the end of a long nickname could be cut in half, and the limit of 20 characters was not shown
- Long nicknames overlapped above the animals, filled the poke button with three lines and cut a name out of the garden title

## [0.17.0] - 2026-12-28

### Changed

- Every tab has the settings button at the top right, not only the home screen
- The garden shows its month below the title

## [0.16.0] - 2026-12-28

### Added

- A removed drink can be brought back for a few seconds

### Changed

- The list of today's drinks shows the latest three. The rest opens by part of the day, each with its total
- On the home screen the button to log a drink comes right below the progress, and the invitation to connect is shorter
- History names the target and the total of a day, and says that missed hours cover the last 30 days
- The list of flares shows that a record can be opened, connecting says when a nickname is missing, and the dialog for sleeping hours has a clear title

### Fixed

- Leaving a filled in flare record discarded it without asking
- Pages scrolled behind the clock and the battery icon
- Large text broke the bottom bar, the settings tabs, the title of the home screen and the days under the chart
- Rain and night covered the names on the home screen
- The cat blinked while the app opened

## [0.15.0] - 2026-12-28

### Added

- Weather, off until you choose a city: the home scene and the garden show heat, clouds, an overcast sky, fog, drizzle, rain and thunder as forecast there, and hot hours come with a nudge to drink. The daily target never changes with it
- A choice of the weather for a garden picture, next to the time of day

## [0.14.0] - 2026-12-28

### Added

- The widget shows both people once two phones are connected. The smallest size keeps showing only your own day

### Changed

- Settings are grouped in three tabs: reminders, target and other. The switch for all reminders is at the top

### Fixed

- The widget could stay on its loading screen when the phone stopped the app right after an update

## [0.13.0] - 2026-12-28

### Added

- Iftar and imsak follow the official timetable of a city in Indonesia. The times are stored on the phone for at least two weeks ahead, and sahur keeps its distance to imsak
- A card on the home screen that offers fasting mode around the start of Ramadan, and one that offers to turn it off afterwards

## [0.12.0] - 2026-12-28

### Added

- Morning, day, afternoon and night in the home scene, the garden and the full-screen reminder. Garden lamps glow at night
- A preview before a garden picture is saved, with a choice of the time of day

## [0.11.0] - 2026-12-27

### Added

- "Quiet for now" on the home screen: reminders appear without sound and vibration for one to three hours, then make noise again by themselves
- A fasting mode with reminders from iftar to bedtime and from sahur to imsak. The usual rhythm and sleeping hours return when it is turned off

### Changed

- The animal picks from several sentences, some of them for the time of day
- The card about drinking before a flare-up waits until there is enough data
- A poke makes no sound while reminders are quiet for now

## [0.10.0] - 2026-12-27

### Added

- A choice of reminder sounds: water drops, a soft bell, a music box, a meow, or an audio file of your own. The file is copied to the phone's private app storage and goes nowhere else

### Changed

- A volume button silences a reminder that is ringing
- The sound setting says that it follows the alarm volume and stays quiet while the phone is silenced
- The advice on when to see a doctor stands out from the other cards and reads as a list
- Shorter explanations throughout the app

### Fixed

- A reminder on screen kept ringing during a phone call and covered it
- The goodbye after a snooze named the wrong time when the next reminder came sooner, and a time that never came at bedtime or after "try it now"

## [0.9.0] - 2026-12-27

### Added

- A poke arrives within seconds through Firebase, if the build and the server are set up for it. The server then also gets an identifier of the phone from Google

### Changed

- The permission screen lists the same steps on every phone instead of steps per brand

### Fixed

- On Xiaomi, Redmi and POCO phones the reminder did not cover a locked screen, and the app did not notice. It now asks for the two switches these phones need

## [0.8.0] - 2026-12-27

### Added

- The garden of any month as a picture, saved to the gallery and ready to share (Android 10 or newer)
- A reminder of the finished garden in the first week of a new month

## [0.7.1] - 2026-12-27

### Removed

- Backup to a file and restoring from it

## [0.7.0] - 2026-12-27

### Added

- Backup of everything on the phone to a file of your choice, and restoring from it

## [0.6.0] - 2026-12-27

### Added

- Three lands in the garden, each with its own layout: a field, a riverside and a hill. The next one opens once 20 plots of the one before are filled
- Fifteen things to plant or place, with crops as a new kind
- Opening with the cat and growing flowers

### Changed

- Each land fits on the screen, with buttons to move between lands instead of dragging and zooming
- What to plant is chosen in a sheet with a picture for every kind
- A poke during quiet hours arrives without a sound

## [0.5.1] - 2026-12-27

### Added

- Pairing of two phones with a six-character code, through your own server
- The partner's day on the home screen and in its own tab, one shared garden, and pokes with a random message
- Both nicknames above the animals and on the garden once two phones are connected
- Card on the home screen that explains pairing and can be put away
- Button on the home screen to change animals
- Disconnecting removes the partner's plants from each phone, and connecting again brings them back

### Changed

- "Urungkan" in the garden is now "Batalkan"
- Reminder style, sound and vibration cannot be changed while reminders are off
- The button to change animals moved out of the settings
- Only your own animal is shown until two phones are connected
- The button to add the widget is disabled while the widget is on the home screen

## [0.3.0] - 2026-12-27

### Added

- Garden with 12 flowers and 20 objects, one per month, with undo and an album of past months
- Points, streak and a free flower for every day the target is reached
- History by day, week and month, and the reminders missed most often
- Symptom diary with a summary for the doctor, which can be hidden
- Tabs at the bottom of the screen
- Limits on what can be logged at once, per hour and per day, and a short pause for the one-tap button

## [0.2.0] - 2026-12-27

### Added

- Daily target, split into portions of at most 350 ml, and a 4 hour rhythm
- Drink log with any amount, today's progress, and a way to delete a mistake
- Home screen with both animals in a flower field
- 10 cat and 6 hamster breeds in 75 looks
- Home screen widget that logs a portion with one tap

## [0.1.0] - 2026-12-27

### Added

- Reminders on a chosen rhythm with sleeping hours, repeats, snooze and missed slots
- Full-screen takeover above other apps and on the lock screen, or a notification only
- Separate switches for sound and vibration
- Permission check with steps for each phone brand
