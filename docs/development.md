# Developer guide

How GreenHouse is built, and how to run it from source. For what the app does, see the [README](../README.md).

[![CI](https://github.com/utsanjan/GreenHouse/actions/workflows/ci.yml/badge.svg)](https://github.com/utsanjan/GreenHouse/actions/workflows/ci.yml)

## Tech stack

| Area | Built with |
| --- | --- |
| Language | Java 17 |
| UI | Android Views, ViewBinding, Material Components, ConstraintLayout, RecyclerView |
| Architecture | ViewModel and LiveData over repository classes |
| Backend | Firebase Realtime Database (with offline persistence) and Firebase Authentication |
| Notifications | Firebase Cloud Messaging, sent by Cloud Functions (Node.js) |
| Images | Glide for loading; Cloudinary for uploads |
| Quality | JUnit, Android Lint, Firebase Crashlytics, GitHub Actions |
| Build | Gradle with a version catalog; min SDK 26, target SDK 37 |

## Getting started

### Prerequisites

- Android Studio, or JDK 17 for command-line builds
- A Firebase project with **Authentication** (email and password) and **Realtime Database** turned on
- A Cloudinary account with an unsigned upload preset, for photo uploads

### Setup

1. **Clone the repository**
   ```sh
   git clone https://github.com/utsanjan/GreenHouse.git
   cd GreenHouse
   ```
2. **Connect Firebase.** In the Firebase console, add an Android app with the package name `com.blog01.greenhouse`. Download its `google-services.json` into `app/`.
3. **Add your Cloudinary details** to `local.properties`:
   ```properties
   CLOUDINARY_CLOUD_NAME=your-cloud-name
   CLOUDINARY_UPLOAD_PRESET=your-unsigned-preset
   ```
4. **Build and install** on a connected device or emulator:
   ```sh
   ./gradlew installDebug
   ```

`google-services.json`, `local.properties` and signing keys are git-ignored, so your project's keys stay out of the repository.

## Backend

Everything outside the app lives in this repository too:

| Path | What it is |
| --- | --- |
| `database.rules.json` | Security rules that check who can read and write each part of the database, and validate every write |
| `functions/` | Cloud Functions that send push notifications, plus a script to upgrade existing data |
| `firebase-tests/` | Emulator tests for the rules, the functions and the upgrade script |

See **[firebase-setup.md](firebase-setup.md)** for deploying the rules and functions and for limiting uploads.

## Project structure

```
app/src/main/java/com/blog01/greenhouse/
├── data/     Repositories for posts, comments, chats, users and notifications
├── model/    Plain data classes stored in the database
├── push/     Device registration and incoming push notifications
├── ui/       Screens, one package per feature (auth, post, chat, profile, …)
└── util/     Validation, search, hashtags, dates and other helpers
```

## Testing

```sh
./gradlew testDebugUnitTest lintDebug        # unit tests and lint

npm --prefix firebase-tests install
firebase emulators:exec --only database --project demo-greenhouse "npm --prefix firebase-tests test"
```

GitHub Actions runs both on every push to `master` and on every pull request.

## Contributing

Pull requests should pass the unit tests, lint and backend tests above. For larger changes, please [open an issue](https://github.com/utsanjan/GreenHouse/issues) first to talk it through.
