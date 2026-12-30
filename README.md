# Life

Life is an Android daily planner. It puts routines, tasks, classes, and work into one schedule so you can see what to do now and what comes next.

**This project is still in progress.**

## What it does

- **Home:** shows the current task with a live timer, what's up next, your priorities, and the local weather
- **Changes for today:** lets you adjust today's plan without changing your usual routine
- **Routines:** guides you through a routine one step at a time
- **Schedule:** shows the day as a timeline
- **Tasks:** tracks tasks by category and priority, with a meal planner and a section for college classes
- **Rewards:** gives XP and achievements for finishing things
- **Alarms:** can ask you to solve a math, memory, or number puzzle
- **Backup:** saves your data to a file and restores it

## Built with

- Kotlin
- Jetpack Compose for the interface
- Room for saving data on the phone
- DataStore for settings
- [Open-Meteo](https://open-meteo.com/) for weather, using your approximate location if you allow it

The project started in Google AI Studio.

## Code layout

| Folder | What's in it |
| --- | --- |
| `ui` | Screens, shared components, and the theme |
| `domain` | Scheduling, rewards, and the app's main models |
| `data` | The Room database and saved settings |
| `platform/android` | Notifications, clock, and other Android features |

These folders are in `app/src/main/java/com/example`.

## Running it

1. Open the project in [Android Studio](https://developer.android.com/studio) and let it sync.
2. In `app/build.gradle.kts`, remove `signingConfig = signingConfigs.getByName("debugConfig")` from the `debug` section. Android Studio will then use its own debug key.
3. Run the app on an emulator or an Android phone (Android 7.0 or newer).

To run the automated tests, use `./gradlew testDebugUnitTest`.
