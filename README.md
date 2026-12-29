# Reader Rabbit — 1st Grade (Android Port)

A Kotlin/Android port of the classic **Reader Rabbit's 1st Grade** (The Learning Company, 1998) educational game for early learners.

The app renders entirely on an Android `Canvas` — no WebView, no database, no network calls. Game art and audio are extracted locally from the original CD image and bundled as APK assets.

## Status

| Scene | Status |
|-------|--------|
| Menu | ✅ Working — Letter Game, Word Building, Math, Intro/Finale videos, Video Library |
| Letter Game | ✅ Working — letter recognition rounds, correct/wrong audio feedback, scoring |
| Word Building | ✅ Working |
| Math | ✅ Working |
| Video Library | ✅ Working — all 37 movies from the original CD |
| 2nd Grade (201–219) | ✅ Working — dedicated Grade-2 word sets (Reader/Word Building/Sorter), math with addition ≤30 and subtraction, and the reconstructed 219 garden puzzle. Workspace 203 keeps the authentic `DATA203.MPS` data shipped on the 1st-Grade CD (the only 2nd-grade script on the disc); other 201–219 entries use original grade-appropriate content, since no 2nd-grade word lists ship on this CD. Reachable via the "📗 2nd Grade" menu entry or the Workspace Hub. |

See `CHANGELOG.md` for what was restored/fixed, and `DECISIONS.md` for design decisions and scope notes.

## APKs

| File | Notes |
|------|-------|
| `app-release.apk` | Signed release build (91 MB) — install directly |
| `app-debug.apk` | Debug build (92 MB, gitignored) |

The release APK is signed with a locally generated keystore (`android/release-keystore.jks`, gitignored). The signing credentials are wired in `android/app/build.gradle` — keep the keystore file safe; you'll need it to build future updates that install over this one.

## Building from source

**Requirements:** Android Studio, JDK 21 (Temurin), Android SDK 34.

```bat
cd android
.\gradlew assembleDebug     :: debug APK
.\gradlew assembleRelease    :: signed release APK
```

Output:
- Debug: `android/app/build/outputs/apk/debug/app-debug.apk`
- Release: `android/app/build/outputs/apk/release/app-release.apk`

**Note:** A fresh clone needs the game assets before the APK will contain art/audio. The `copyGameAssets` Gradle task copies from `assets/` (extracted locally from the original CD image — copyrighted material, kept out of this repo) into `android/app/src/main/assets/`. Without assets, the build still succeeds but the game has no artwork.

## Project layout

```
.
├── android/                  Android Gradle project (AGP 9.5.3, Gradle 9.6)
│   ├── app/src/main/java/    Kotlin sources
│   │   ├── com/readerrabbit/game/      Activity + canvas view
│   │   └── com/readerrabbit/scenes/    Menu, Letter Game, Word/Math stubs
│   └── app/src/main/res/     Themes, strings
├── assets/                   Extracted game art/audio (gitignored)
├── DECISIONS.md              Design decisions & scope
├── download_and_extract.py   CD image download/extraction tooling
└── app-release.apk           Signed release build
```

## Security notes

- No WebView → no XSS surface.
- No database or server connectivity → no SQL injection surface.
- No persistent user data → no encrypted-storage requirement.
- Release signing keystore is gitignored and never committed.
