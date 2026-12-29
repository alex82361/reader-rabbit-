# Changelog

## 1.4 — P800 sprite art decoded

### Added
- **P800 pixel codec cracked** (PackBits-style RLE; `tools/p800_decode.py`):
  verified against all 1,980 P800 images in the CD extract.
- **Kotlin `P800Decoder`** (`assets/P800Decoder.kt`) decoding P800 blobs to
  grayscale bitmaps.
- **Asset generator** (`tools/p800_to_assets.py`): decodes 1,597 unique
  P800s (1,980 occurrences) from the DF extract into
  `assets/images/p800/*.png` (~9 MB total) plus `manifest.json`, loadable
  via the existing `ArtLoader`.

### Notes
- Grade 1 (101–119) and 2nd Grade (201–219) content is unchanged from 1.3;
  this release ships the decoded original sprite art for future scenes.
- Generated P800 PNGs are local build assets (gitignored, like the other
  extracted CD art) and are included in the release APK.

## 1.3 — Grade 1 fidelity + 2nd Grade (201–219)

### Added
- **2nd Grade (201–219)**: dedicated Grade-2 word sets for Reader,
  Word Building and Sorter; Math in `grade2` mode (addition within 30
  mixed with subtraction); reconstructed `GARDEN_219` puzzle; "📗 2nd
  Grade" menu entry pre-selecting Grade 2 in the Workspace Hub.
- **P800 analysis tool** (`tools/p800_analysis.py`): verifies container/row
  offsets and rules out fixed run+colour codecs.

### Changed
- **Workspace data sourced verbatim from the CD scripts**: `DATA107A`
  ("16 kg" bridge), `DATA109` (Julius Banana prompt lines), `DATA203`
  (A/A/B/A/A flags, container B, graphics 1601/1607); `SORTER.MPS` arrays
  transcribed, with random not-yet-used boxes and end on 5 correct keeps.

### Removed
- Invented `108 → Maze` and `110 → Sorter` workspace mappings (not
  sourced from any shipped script); 101–119 now fall back to Reader.

### Notes
- Release APK is signed with a newly generated release keystore (the
  previous keystore file was not present on the build machine), so
  installs of older builds must be uninstalled before installing 1.3.

## Unreleased — Full-media restoration & crash fixes

### Added
- **Workspace Hub + 6 new scenes** (reverse-engineered from the CD's MPS
  scripts, see `REVERSE_ENGINEERING.md`):
  - `HubScene` — grade hub (101-119 / 201-219 / 301-319 / 501-519).
  - `PuzzleScene` — data-driven from `DATA107A` ("16 kg" bridge),
    `DATA109` (Julius Banana, 10+16=26), `DATA203` (graphic puzzle).
  - `SorterScene` — faithful `SORTER.MPS` mechanics: valArray
    `[1,0,1,1,0,0,1,0,1,0]`, shelf capacity 5, perfect reward.
  - `MazeScene` — `LABRNTH1/2` labyrinth navigation.
  - `ReaderScene` — `READER1/2` flashcards with speech clips.
  - `KeyboardScene` — `KY1-3` type-the-letter.
- **DF extractor** (`tools/df_extract.py`): full chunk-tree walker for
  `EDATA_CD.DF` / `EDATA_HD.DF`; decodes all KWAV resources (delta-encoded
  8-bit, 22050 Hz) to WAV — 2,751 from the CD archive.
- **All 37 movies from the original CD** converted from Smacker `.SMK` to
  H.264/AAC MP4 in `android/app/src/main/assets/video/` (verified decodable
  with `ffprobe`: duration + streams for every file):
  - Opening: `intro` (OPENERS), `opening_full` (OPENERF), `comet` (COMET),
    `tlcin` (TLCIN), `241110`, `mv107a` (MV107A)
  - Clock hours: `clock_01`–`clock_12` (CHSP01–CHSP12)
  - Finale: `finale` (TFINALE), `foj2`, `foj6`, `tfb1`, `tfb2`, `tfb3`,
    `tfmat1`, `tfmat2`, `toj3`
  - Transit/run-in/run-out (video-only in the originals, preserved as such):
    `btrunin`, `btrunout`, `otrunin`, `otrunout`, `ptrunin`, `ptrunout`,
    `rtrunina`, `rtruninb`, `rtrunotc`, `rtrunout`
- **Video Library scene** (`🎥 Video Library` menu button): scroll-free list
  of all 37 movies; tapping a row launches `VideoPlayerActivity`.
- **All 89 speech clips** extracted from the original `.GRP` packs
  (`WS107A`, `WS107AP`, `WS109`, `WS109P`, `WS203`, `WSCOMMON`) into
  `android/app/src/main/assets/audio/speech/` as numbered WAVs
  (`<pack>_<nnn>.wav`). The packs carry no clip-name index, so clips are
  bundled unmapped rather than guessed at.

### Fixed (found by Android emulator log validation)
- **Startup crash**: manifest activity names `.game.ReaderRabbitActivity` /
  `.game.VideoPlayerActivity` resolved to a non-existent
  `com.readerrabbit.game.game.*` class (`ClassNotFoundException`). Changed
  to `.ReaderRabbitActivity` / `.VideoPlayerActivity`.
- **Background music crash**: `SoundManager.playMusic()` called
  `MediaPlayer.start()` before `prepare()` (error `-38`, "start called in
  state 2" on API 36+). Added `prepare()`.
- **Untappable Back button**: drawn at `y=16`, under the ~84 px status bar.
  `Scene.backRect()` now starts at `y=96`.

### Verified on emulator (Android 17 / API 37, `Medium_Phone_API_37.0`)
- Menu → Letter Game → tile taps → Back → Menu ✅
- Menu → Word Building → Back ✅
- Menu → Math → Back ✅
- Menu → Video Library → Clock 1 video plays (non-black frame) ✅
- Menu → Intro Video plays ✅
- Zero `FATAL EXCEPTION`s in the final clean run.

## Earlier
- Initial Kotlin/Android port: Menu, Letter Game, Word Building, Math
  scenes; canvas rendering; extracted art/audio assets.
