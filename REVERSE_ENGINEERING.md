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
