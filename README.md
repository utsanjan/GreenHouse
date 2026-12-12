<div align="center">

<img src="docs/logo.svg" width="112" alt="GreenHouse logo">

# GreenHouse

**A social app for sharing everyday moments with friends.**<br>
Post photos, follow conversations and chat, all in a calm, green space.

[![CI](https://github.com/utsanjan/GreenHouse/actions/workflows/ci.yml/badge.svg)](https://github.com/utsanjan/GreenHouse/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/github/license/utsanjan/GreenHouse?color=00C9A0)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-00E186?logo=android&logoColor=white)
![Java 17](https://img.shields.io/badge/Java-17-00C9A0?logo=openjdk&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase-00E186?logo=firebase&logoColor=white)

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Backend](#backend) · [Contributing](#contributing)

</div>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/1-home.jpg" width="200" alt="Home feed">&nbsp;
  <img src="docs/screenshots/2-post.jpg" width="200" alt="Post with comments">&nbsp;
  <img src="docs/screenshots/3-profile.jpg" width="200" alt="Profile">&nbsp;
  <img src="docs/screenshots/4-menu.jpg" width="200" alt="Menu">
</p>
<p align="center">
  <img src="docs/screenshots/5-new-post.jpg" width="200" alt="New post">&nbsp;
  <img src="docs/screenshots/6-settings-dark.jpg" width="200" alt="Settings in dark mode">&nbsp;
  <img src="docs/screenshots/7-home-dark.jpg" width="200" alt="Home feed in dark mode">
</p>

## Features

**Posts and feed**
- Share up to four photos with a caption, with tappable `#hashtags` and `@mentions`
- Like with a double tap, comment, and reply to comments
- Long captions fold behind *Read more*; long threads load in pages
- Full-screen photo viewer with pinch to zoom, plus save and share on long press
- Unfinished posts can be saved as drafts

**People**
- Find friends by name or username, with *People you may know* suggestions
- Friend requests, friends list and blocking
- Report posts that break the rules

**Messaging**
- One-to-one chats with photos, *Seen* receipts and a sending indicator
- Push notifications for messages, likes, comments and friend requests

**Profile and privacy**
- Profile picture, bio, country, birthday, gender and relationship status
- Birthday, gender and relationship are visible to friends only
- Account deletion that removes your profile, posts and connections

**Experience**
- Light, dark or system theme
- Edge-to-edge frosted design, subtle haptics and offline caching
- Email verification at sign-up and password reset by email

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

See **[docs/firebase-setup.md](docs/firebase-setup.md)** for deploying the rules and functions and for limiting uploads.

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

Bug reports and ideas are welcome. Please [open an issue](https://github.com/utsanjan/GreenHouse/issues) describing what happened and how to reproduce it. Pull requests should pass the unit tests, lint and backend tests above.

## Support

If you find GreenHouse useful, you can support its development:

[![Buy Me A Coffee](https://img.shields.io/badge/Buy%20me%20a%20coffee-support-FFDD00?logo=buymeacoffee&logoColor=black)](https://www.buymeacoffee.com/utsanjan)
[![Discord](https://dcbadge.limes.pink/api/server/uavTPkr?style=flat)](https://discord.gg/bvzTHWnD3n)

## License

Released under the [MIT License](LICENSE). See [docs/privacy-policy.md](docs/privacy-policy.md) for how the app handles user data.

## Contact

Built by **Utsanjan Maity**, with contributions from [Saptarshi Samanta](https://github.com/saptarshi2000).

- Email: [utsanjan@dynasage.com](mailto:utsanjan@dynasage.com)
- Instagram: [@utsanjan](https://www.instagram.com/utsanjan/)
- YouTube: [DopeSatan](https://www.youtube.com/DopeSatan)
