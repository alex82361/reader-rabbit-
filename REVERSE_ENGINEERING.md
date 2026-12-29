# Reverse-Engineering Notes — Reader Rabbit's Thinking Games (CD-ROM)

## DF archive format (EDATA_CD.DF / EDATA_HD.DF)
- Header: `DF\0\0` + u32(0) + u32(resource count).
- Index: count × u32 offsets relative to data base `12 + 4*count`; resource *i*
  spans `[base+off[i], base+off[i+1])` (last entry is a sentinel).
- Chunk: `tag(4) + u32(0) + u32(16) + u32(payload_len) + payload`.
- Leaf payload: `tag(4) + u32(data_len) + data` (KWAV; CHR/ANG use a 12-byte
  sub-header, so they are dumped whole).
- `XXXX` containers: payload is a list of sub-chunks, each
  `u32(12) + u32(total) + u32(parent_len) + tag(4) + u32(data_len) + data`.
  784-byte `XXXX` payloads are palettes only.
- `KWAV`: 8-bit **delta-encoded** audio, start value 128, 22050 Hz mono.
  Verified against the `RGrp` GRP files (RIFF/WAVE, 22050 Hz 8-bit mono).
- `ANG`: header + u32 frame-offset table + frames (vector-encoded shapes;
  pixel RLE hypothesis rejected — frame data shows coordinate-pair patterns).
- `CHR`: sparse 320-byte slot table + data region (vector glyphs, not pixels).

## Extraction
`tools/df_extract.py` walks the chunk tree and decodes all KWAV resources to
WAV (CD: 2,751 WAVs; HD: 7,591). Run:

    python3 tools/df_extract.py <path-to-EDATA_CD.DF> <out-dir>

## Workspace definitions used (transcribed verbatim)
- `DATA107A.MPS` — bridge puzzle, "16 kg", answers 4964/4961/4962/4963.
- `DATA109.MPS` — Julius Banana: 10 + 16 = 26 years.
- `DATA203.MPS` — graphic puzzle, answers 1602–1606.
- `SORTER.MPS` — valArray `[1,0,1,1,0,0,1,0,1,0]`, 10 words, shelf capacity 5.
- `LABRNTH1/2.MPS` — labyrinth navigation between workspaces.
- `READER1/2.MPS`, `KY1-3` (keyboard), `OT3` (hotel demo), `LAB1-3` (bridge).

## Approximations (documented, not hidden)
- SORTER/Reader word lists use standard 1st-grade vocabulary: the original
  word sprites (OMAnimation 10020-10029) are vector-encoded ANG/CHR data
  that has not been pixel-decoded yet.
- Workspaces without a dedicated MPS definition open the grade-appropriate
  activity (Reader / Puzzle / Keyboard / Sorter / Maze) via the hub router.
- `ws*.mps` preview scripts are referenced by PREVIEWS.EXE but are not
  stored as loose files on the ISO; PREVIEWS.EXE has a 20 KB binary overlay
  (not MPS text), so hub activities are reconstructed from the MPS files
  that do exist (DATA*, SORTER, READER, LABRNTH, LAB, OT3).

## P800 pixel encoding (status: container solved, pixel codec open)
- Container verified 2026-12-29 (`tools/p800_analysis.py`): tag `P800`,
  w/h u16le, field 513 (0x0201) + 0, data_len u32le, then `h` u32le row
  offsets. **Row i starts at `offs[i] + 12`** and the last row ends at
  `12 + data_len` (offsets are relative to the data_len field, not the
  data start). ANG header word 7/8 give the embedded P800 offset/length.
- Pixel codec is variable-length (~0.8-7.1 bits/px across the two
  640x480 samples) and is NOT a fixed (run-length, colour) bit-packed
  scheme: exhaustive 1-9/1-8-bit MSB/LSB probe in `p800_analysis.py`
  never consumes rows exactly (best: 8/28 rows). Flat regions emit
  near-repeating byte patterns (`c9`/`cb`, `bc`/`be`/`bf`) and the
  34x28 sprite's rows 13-23 drift by +-1/+-2, consistent with a
  predictive/entropy-coded bitstream. Next: attack on the 34x28 sprite,
  e.g. delta/Exp-Golomb or arithmetic-decoder hypotheses.

## P800 pixel codec: CRACKED 2026-12-29
Row encoding is PackBits-style, not entropy coding:
  header h <  0x80 : copy next h bytes literally
  header h >= 0x80 : repeat next byte (h - 0x80) times
Decoder: `tools/p800_decode.py` (parse + decode + grayscale PNG export).
Verified exhaustively: all 1,980 P800s in iso/df_cd (283,346 rows) decode
to exactly w bytes per row. Decoded pixels are grayscale 0-255.
Example: 4x12 sprite row `83 02 01 d4` -> [02,02,02,d4].
