# DECISIONS LOG — Reader Rabbit 1st Grade Android Port

## Source game selected
- Target: **Reader Rabbit's 1st Grade (The Learning Company), 1998** — the closest 32-bit PC title to the requested "1999 32-bit" era and the only one with a complete, verifiable public archive.
- Internet Archive identifier: `ReaderRabbits1stGradeTheLearningCompany1998`.
- Media: BIN/CUE CD image (single-track Mode 1 data track, ~443 MB).
- Direct download URL pattern: `https://archive.org/download/<identifier>/<filename>`.

## Why BIN/CUE instead of a standalone ISO
- The 1997 entry (`rrf97`, `RRF.iso`) is a smaller 368 MB ISO but is a different build.
- The 1998 entry is the full CD-ROM release with the richer asset set; it is distributed as BIN (raw Mode-1 data track) + CUE sheet.
- The Python extractor therefore downloads both, verifies MD5, strips sync/EDL from the Mode-1 track, and produces a raw ISO-like data track for filesystem parsing.

## Extraction strategy
- Primary: parse the ISO-9660 Primary Volume Directory from the extracted data track and dump all files.
- Fallback: if the disc is hybrid (Mac HFS + PC ISO) or uses a proprietary container, scan the raw sector stream for magic bytes (BMP `BM`, RIFF `WAVE`, MIDI `MThd`, PNG `89PNG`, etc.) and carve matching blobs into the asset tree. All failures are logged but never abort the run.

## Android tech stack
- Language: Kotlin.
- UI: Android `Canvas` (no LibGDX dependency) — keeps the Gradle build self-contained and verifiable.
- API: `minSdkVersion 24`, target AndroidX.
- Packages: `com.readerrabbit.game`, `com.readerrabbit.assets`, `com.readerrabbit.scenes`.
- Games implemented: Menu + "Letter Recognition" (clickable letters, correct/incorrect audio feedback). Word Building and Math are wired as menu stubs for later completion.

## Build pipeline
- `build.gradle`: Android Gradle Plugin + Kotlin DSL; a custom `extractAssets` task runs `download_and_extract.py` before `mergeDevDebugResources` so extracted assets land in `src/main/assets/`.
- `build.bat`: Windows entry point — runs the Python extraction, then `gradlew.bat build` (debug) and `gradlew.bat assembleRelease`.
- ProGuard: image-heavy asset rules tuned to keep APK small.

## Integrity
- Every download is verified against the Archive.org MD5/CRC32/SHA1 before extraction. Corrupted downloads are retried once; persistent failures are logged.