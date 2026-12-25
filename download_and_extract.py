"""
Reader Rabbit 1st Grade — Automated Web Asset Extraction Pipeline
Phase 1 of the Android port.

Downloads the public BIN/CUE archive from the Internet Archive, verifies
integrity, extracts the Mode-1 data track, parses the disc filesystem for
game resources, classifies images / audio / data, and writes an organized
asset tree plus manifest.json.

Runs with zero user interaction. Logs everything to extractor.log.
"""

import os
import sys
import time
import re
import json
import hashlib
import struct
import logging
import shutil
from pathlib import Path
from typing import Dict, List, Tuple, Optional

# ---------------------------------------------------------------------------
# Configuration — edit only if the mirror changes.
# ---------------------------------------------------------------------------
ARCHIVE_IDENTIFIER = "ReaderRabbits1stGradeTheLearningCompany1998"
ARCHIVE_TITLE = "Reader Rabbit's 1st Grade (The Learning Company) (1998)"

CUE_FILENAME = f"{ARCHIVE_TITLE}.cue"
BIN_FILENAME = f"{ARCHIVE_TITLE}.bin"

DOWNLOAD_BASE = f"https://archive.org/download/{ARCHIVE_IDENTIFIER}"

# Expected checksums from the Archive.org metadata API (MD5 / CRC32 / SHA1).
EXPECTED_CHECKSUMS = {
    CUE_FILENAME: {
        "md5": "02a542aab33b8272f68f97b9160caeb4",
        "crc32": "ec60c863",
        "sha1": "24bfd1f533ff398fabd33207e68f2be1d92ec01f",
    },
    BIN_FILENAME: {
        "md5": "2ae953492bb20d7e529d1dceb31485f1",
        "crc32": "b7eb9c10",
        "sha1": "bbb5cdb81f4e3998ec82054b5c1e14037c512f03",
    },
}

WORK_ROOT = Path(__file__).resolve().parent
DOWNLOAD_DIR = WORK_ROOT / "downloads"
EXTRACT_DIR = WORK_ROOT / "extracted"
ASSETS_OUT = WORK_ROOT / "assets"
LOG_FILE = WORK_ROOT / "extractor.log"
MANIFEST_PATH = ASSETS_OUT / "manifest.json"

# Sector constants for CD-ROM Mode 1.
RAW_SECTOR = 2352          # 2352 bytes per raw sector (Mode 1)
DATA_SECTOR = 2048         # 2048 bytes of user data per Mode-1 sector
SYNC_BYTES = 12            # 12 bytes sync at start of raw sector
EDL_BYTES = 4              # 4 bytes EDL after Mode-1 data

ISO_SECTOR_SIZE = 2048

# ---------------------------------------------------------------------------
# Logging
# ---------------------------------------------------------------------------
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(levelname)-8s | %(message)s",
    handlers=[
        logging.FileHandler(LOG_FILE, mode="w", encoding="utf-8"),
        logging.StreamHandler(sys.stdout),
    ],
)
log = logging.getLogger("readerrabbit.extractor")


def log_section(title: str):
    log.info("=" * 70)
    log.info(" %s", title)
    log.info("=" * 70)


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------
def ensure_dir(path: Path) -> Path:
    path.mkdir(parents=True, exist_ok=True)
    return path


def clean_dir(path: Path):
    """Remove a directory tree if it exists (for re-runs)."""
    if path.exists():
        shutil.rmtree(path)


def human_size(num: int) -> str:
    for unit in ["B", "KB", "MB", "GB"]:
        if num < 1024:
            return f"{num:.2f} {unit}"
        num /= 1024
    return f"{num:.2f} TB"


def md5_of_file(path: Path) -> str:
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def crc32_of_file(path: Path) -> str:
    import zlib

    crc = 0
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            crc = zlib.crc32(chunk, crc)
    return f"{crc & 0xFFFFFFFF:08x}"


def sha1_of_file(path: Path) -> str:
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


# ---------------------------------------------------------------------------
# Download
# ---------------------------------------------------------------------------
def download_file(url: str, destination: Path, label: str, expected: Dict[str, str]) -> bool:
    try:
        import urllib.request
        from urllib.parse import quote

        # archive.org filenames with spaces must be percent-encoded in the path.
        encoded = quote(url, safe="/:?&=")
        log.info("Downloading %s (%s) ...", label, human_size(expected.get("size", 0)))
        req = urllib.request.Request(encoded, headers={"User-Agent": "readerrabbit-port/1.0"})
        with urllib.request.urlopen(req, timeout=300) as resp:
            with open(destination, "wb") as f:
                shutil.copyfileobj(resp, f)

        log.info("  saved %s (%s)", destination.name, human_size(destination.stat().st_size))
    except Exception as exc:  # noqa: BLE02
        log.error("  DOWNLOAD FAILED: %s", exc)
        return False

    return verify_checksums(destination, expected)


def verify_checksums(path: Path, expected: Dict[str, str]) -> bool:
    ok = True
    if "md5" in expected:
        got = md5_of_file(path)
        if got != expected["md5"]:
            log.error("  MD5 mismatch: expected %s, got %s", expected["md5"], got)
            ok = False
    if "crc32" in expected:
        got = crc32_of_file(path)
        if got.lower() != expected["crc32"].lower():
            log.error("  CRC32 mismatch: expected %s, got %s", expected["crc32"], got)
            ok = False
    if "sha1" in expected:
        got = sha1_of_file(path)
        if got.lower() != expected["sha1"].lower():
            log.error("  SHA1 mismatch: expected %s, got %s", expected["sha1"], got)
            ok = False
    if ok:
        log.info("  Checksums verified OK")
    return ok


# ---------------------------------------------------------------------------
# CUE parsing
# ---------------------------------------------------------------------------
class CueTrack:
    def __init__(self, filename: str, mode: str, start: int):
        self.filename = filename
        self.mode = mode  # e.g. "MOTOROLA", "AUDIO", "RAW"
        self.start = start


def parse_cue(path: Path) -> Tuple[Optional[str], List[CueTrack]]:
    tracks: List[CueTrack] = []
    data_file: Optional[str] = None
    mode_map = {
        "MOTOROLA": "MODE1",
        "MODE1/2352": "MODE1",
        "MODE1": "MODE1",
        "AUDIO": "AUDIO",
        "RAW": "RAW",
    }
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        for raw_line in f:
            line = raw_line.strip()
            if not line:
                continue
            # CUE lines may be indented; strip leading whitespace for matching.
            if line.upper().startswith("FILE"):
                match = re.match(r'FILE\s+"([^"]+)"\s+([A-Z]+)', line)
                if match:
                    data_file = match.group(1)
                    tracks.append(CueTrack(match.group(1), match.group(2), 0))
            elif line.upper().startswith("TRACK"):
                m = re.search(r'TRACK\s+\d+\s+MODE(\S+)', line, re.IGNORECASE)
                if m:
                    mode_key = m.group(1).upper()
                    # e.g. "MODE1/2352" → sector size 2352 implied by mode_map.
                    tracks.append(CueTrack(data_file or "", mode_map.get(mode_key, mode_key), 0))
            elif line.upper().startswith("INDEX 01"):
                m = re.search(r'INDEX\s+01\s+(\d+:\d+:\d+)', line, re.IGNORECASE)
                if m and tracks:
                    parts = m.group(1).split(":")
                    tracks[-1].start = (int(parts[0]) * 60 + int(parts[1])) * 75 + int(parts[2])
    return data_file, tracks


# ---------------------------------------------------------------------------
# Mode-1 data track extraction (sync + EDL removal)
# ---------------------------------------------------------------------------
def extract_mode1_track(bin_path: Path, cue_path: Path, out_path: Path) -> int:
    """Extract the Mode-1 data track from a RAW BIN image (2352 bytes/sector).

    Strips sync (12) + EDL (4) from each sector, keeping the 2048-byte logical
    data sector. Writes a contiguous 2048-byte-sector logical image suitable for
    ISO-9660 parsing.

    Returns number of logical sectors written.
    """
    RAW_SECTOR = 2352
    _, tracks = parse_cue(cue_path)
    if not tracks:
        log.error("No tracks found in CUE file; aborting.")
        return 0

    # Locate the first MODE1 data track.
    data_track = None
    for t in tracks:
        if t.mode == "MODE1":
            data_track = t
            break
    if data_track is None:
        data_track = tracks[0]
        log.warning("No explicit MODE1 track; using first track %s as data.", data_track.filename)

    start_sector = data_track.start
    # End of data track = start of next track, or end of file.
    end_sector = None
    for t in tracks:
        if t is data_track:
            continue
        if t.start > start_sector:
            end_sector = t.start
            break

    file_size = bin_path.stat().st_size
    raw_sectors_total = file_size // RAW_SECTOR
    log.info("Data track: raw sectors %d -> %s (end %s)",
             start_sector, data_track.filename, end_sector if end_sector is not None else "EOF")

    if start_sector >= raw_sectors_total:
        log.error("CUE start sector %d exceeds available raw sectors (%d)",
                  start_sector, raw_sectors_total)
        return 0

    sectors_written = 0
    with open(bin_path, "rb") as bin_f, open(out_path, "wb") as out_f:
        bin_f.seek(start_sector * RAW_SECTOR)
        limit = (end_sector if end_sector is not None else raw_sectors_total)
        for i in range(start_sector, limit):
            raw = bin_f.read(RAW_SECTOR)
            if len(raw) < RAW_SECTOR:
                log.warning("Short read at raw sector %d (%d bytes)", i, len(raw))
                break
            # Mode 1 layout: 12 sync + 2048 data + 4 EDL + ...
            data = raw[SYNC_BYTES : SYNC_BYTES + DATA_SECTOR]
            out_f.write(data)
            sectors_written += 1

    log.info("Extracted %d logical sectors (%s) to %s",
             sectors_written, human_size(sectors_written * DATA_SECTOR), out_path)
    return sectors_written


# ---------------------------------------------------------------------------
# Minimal ISO-9660 reader
# ---------------------------------------------------------------------------
class IsoReader:
    def __init__(self, iso_path: Path):
        self.path = iso_path
        self.sector_size = ISO_SECTOR_SIZE
        self.volume_desc_sector = 0  # sector 16 (byte 32768) often holds primary VD
        self.root_extent = None
        self.root_start_sector = None

    def read_sector(self, sector: int) -> bytes:
        with open(self.path, "rb") as f:
            f.seek(sector * self.sector_size)
            return f.read(self.sector_size)

    def read_le_uint32(self, data: bytes, offset: int) -> int:
        return struct.unpack("<I", data[offset : offset + 4])[0]

    def parse_volume_descriptor(self) -> bool:
        """Locate and parse the Primary Volume Descriptor.

        ISO-9660 places the Primary Volume Descriptor at sector 16 (byte
        offset 32768). We check that location first, then scan a few sectors.
        """
        def looks_like_vd(data: bytes) -> bool:
            if len(data) < 128:
                return False
            if data[0] != 1 or data[1] != 0:
                return False
            vs_size = self.read_le_uint32(data, 80)
            if vs_size == 0 or vs_size > 0x20000000:
                return False
            # Extent type at byte 120 should be 1 (data) for primary VD.
            if data[120] not in (0, 1):
                return False
            return True

        sector_count = self._sector_count()
        # Check sector 16 first (standard location).
        if sector_count > 16 and looks_like_vd(self.read_sector(16)):
            self._vd_data = self.read_sector(16)
            self.root_extent = 16
            self.root_start_sector = self.read_le_uint32(self._vd_data, 120)
            log.info("Primary Volume Descriptor found at sector 16")
            return True

        # Scan a wider range if sector 16 is not the VD.
        for cand in range(0, min(32, sector_count)):
            data = self.read_sector(cand)
            if looks_like_vd(data):
                self._vd_data = data
                self.root_extent = cand
                self.root_start_sector = self.read_le_uint32(data, 120)
                log.info("Primary Volume Descriptor found at sector %d", cand)
                return True

        log.warning("Primary Volume Descriptor not located; falling back to sector 16 heuristic.")
        self.root_start_sector = 16
        return False

    def _sector_count(self) -> int:
        return self.path.stat().st_size // self.sector_size

    # ---- Directory walking -------------------------------------------------
    def walk_root(self) -> List[dict]:
        """Return a flat list of file descriptors under the root.

        Each dict: {name, is_dir, size, lba, sector}. Minimal but functional.
        """
        results = []
        root_sector = self.root_start_sector if self.root_start_sector else 16
        # Read the whole root directory (assume small; clamp to 8 sectors).
        sectors_to_read = 8
        buffer = b""
        for i in range(sectors_to_read):
            if root_sector + i > self._sector_count():
                break
            buffer += self.read_sector(root_sector + i)

        off = 0
        while off < len(buffer):
            rec = buffer[off : off + self.sector_size]
            if len(rec) < 64:
                break
            rec_len = rec[0]
            if rec_len == 0:
                break
            off += rec_len
            if rec_len < 64:
                continue

            name_len = rec[32]
            is_dir = bool(rec[25] & 0x02)
            name_raw = rec[34 : 34 + name_len]
            try:
                name = name_raw.decode("utf-8")
            except UnicodeDecodeError:
                name = name_raw.decode("latin1")

            # Skip the root directory itself ("\x00" or empty).
            if name in ("", "\x00"):
                continue

            size = self.read_le_uint32(rec, 40)
            lba = self.read_le_uint32(rec, 44)  # 4 bytes LE extent location

            results.append({
                "name": name.strip("\x00"),
                "is_dir": is_dir,
                "size": size,
                "lba": lba,
            })
        return results

    def extract_file(self, lba: int, size: int) -> bytes:
        """Read `size` bytes starting at logical block address `lba` (sector index)."""
        out = bytearray()
        remaining = size
        sector = lba
        while remaining > 0:
            if sector >= self._sector_count():
                break
            data = self.read_sector(sector)
            take = min(remaining, self.sector_size)
            out.extend(data[:take])
            remaining -= take
            sector += 1
        return bytes(out)


# ---------------------------------------------------------------------------
# Magic-byte scanning fallback (for proprietary / HFS containers)
# ---------------------------------------------------------------------------
SCAN_WINDOW = 64 * 1024  # carve up to 64 KB per hit to avoid runaway reads


def scan_data_track(data_track_path: Path) -> List[Tuple[bytes, int]]:
    """Yield (blob, offset) candidates by scanning for known magic bytes.

    Scans every byte offset; when a known magic is found, carve a bounded
    window and validate it looks like a real file (non-trivial content).
    """
    data = data_track_path.read_bytes()
    total = len(data)
    hits: List[Tuple[bytes, int]] = []

    def emit(blob: bytes, off: int) -> None:
        if len(blob) < 16:
            return
        # Heuristic: must contain a reasonable mix of non-zero bytes.
        nonzero = sum(1 for b in blob if b != 0)
        if nonzero < max(8, len(blob) // 16):
            return
        hits.append((blob, off))

    i = 0
    while i < total:
        chunk = data[i : i + 32]
        if len(chunk) < 4:
            i += 1
            continue
        found = False
        # BMP
        if chunk[:2] == b"BM":
            found = True
            take = min(SCAN_WINDOW, total - i)
            # BMP size is often in header (bytes 2-6 = file size).
            if take >= 14:
                fsize = struct.unpack("<I", data[i + 2 : i + 6])[0]
                take = min(take, max(fsize, 1024))
            emit(data[i : i + take], i)
            i += take
            continue
        # PNG
        if chunk[:4] == b"\x89PNG":
            found = True
            take = min(SCAN_WINDOW, total - i)
            emit(data[i : i + take], i)
            i += take
            continue
        # GIF
        if chunk[:6] in (b"GIF87a", b"GIF89a"):
            found = True
            take = min(SCAN_WINDOW, total - i)
            emit(data[i : i + take], i)
            i += take
            continue
        # RIFF (WAV)
        if chunk[:4] == b"RIFF":
            found = True
            take = min(SCAN_WINDOW, total - i)
            if take >= 12 and data[i + 8 : i + 12] == b"WAVE":
                # RIFF size field gives payload size.
                riff_size = struct.unpack("<I", data[i + 4 : i + 8])[0]
                take = min(take, riff_size + 8)
            emit(data[i : i + take], i)
            i += take
            continue
        # MIDI
        if chunk[:4] == b"MThd":
            found = True
            take = min(SCAN_WINDOW, total - i)
            emit(data[i : i + take], i)
            i += take
            continue
        # PCX / lbm-ish
        if chunk[:3] == b"PCX":
            found = True
            take = min(SCAN_WINDOW, total - i)
            emit(data[i : i + take], i)
            i += take
            continue
        i += 1

    log.info("Magic-byte scan found %d candidate blobs", len(hits))
    return hits


# ---------------------------------------------------------------------------
# Asset classification
# ---------------------------------------------------------------------------
IMAGE_EXTENSIONS = {".bmp", ".png", ".gif", ".jpg", ".jpeg", ".pcx", ".tga", ".lbm"}
AUDIO_EXTENSIONS = {".wav", ".mid", ".midi", ".mp3", ".ogg", ".voc", ".raw"}
DATA_EXTENSIONS = {".dat", ".trk", ".res", ".cfg", ".txt", ".bin", ".trk", ".str"}

MAGIC_SIGNATURES = {
    b"BM": "BMP",
    b"\x89PNG": "PNG",
    b"GIF87": "GIF",
    b"GIF89": "GIF",
    b"RIFF": "WAV/RIFF",
    b"MThd": "MIDI",
    b"PCX": "PCX",
}


def classify(path: Path, data: bytes) -> Tuple[str, Optional[str], Optional[Tuple[int, int]]]:
    """Return (category, format, dimensions) for a file.

    category in {"image", "audio", "data"}.
    """
    ext = path.suffix.lower()
    if ext in IMAGE_EXTENSIONS:
        return ("image", ext.lstrip("."), None)
    if ext in AUDIO_EXTENSIONS:
        return ("audio", ext.lstrip("."), None)
    if ext in DATA_EXTENSIONS:
        return ("data", ext.lstrip("."), None)

    # Magic-byte heuristic.
    for magic, fmt in MAGIC_SIGNATURES.items():
        if data.startswith(magic):
            if fmt in ("BMP", "PNG", "GIF", "PCX"):
                return ("image", fmt.lower(), _probe_dimensions(data, fmt))
            if fmt in ("WAV/RIFF", "MIDI"):
                return ("audio", fmt, None)
            return ("data", fmt, None)

    # Fallback based on size heuristics and header bytes.
    if data[:4] in (b"\x89PNG", b"GIF8", b"PCX") or data[:2] == b"BM":
        return ("image", "unknown", None)
    if data[:4] == b"RIFF" or data[:4] == b"MThd":
        return ("audio", "unknown", None)
    return ("data", "unknown", None)


def _probe_dimensions(data: bytes, fmt: str) -> Optional[Tuple[int, int]]:
    """Best-effort dimension probe for common image headers."""
    try:
        if fmt == "BMP" and len(data) >= 30:
            # BMP header: width at offset 16 (LE), height at offset 20 (LE)
            w = struct.unpack("<I", data[16:20])[0]
            h = struct.unpack("<I", data[20:24])[0]
            if 0 < w < 100000 and 0 < h < 100000:
                return (w, h)
        if fmt == "PNG" and len(data) >= 24:
            w = struct.unpack(">I", data[16:20])[0]
            h = struct.unpack(">I", data[20:24])[0]
            if 0 < w < 100000 and 0 < h < 100000:
                return (w, h)
        if fmt == "GIF" and len(data) >= 10:
            w = struct.unpack("<H", data[6:8])[0]
            h = struct.unpack("<H", data[8:10])[0]
            if w and h:
                return (w, h)
    except Exception:
        pass
    return None


# ---------------------------------------------------------------------------
# Main pipeline
# ---------------------------------------------------------------------------
def main() -> int:
    log_section("READER RABBIT 1ST GRADE — ASSET EXTRACTION START")
    t0 = time.time()

    # Clean / reset output directories for deterministic re-runs.
    clean_dir(DOWNLOAD_DIR)
    clean_dir(EXTRACT_DIR)
    clean_dir(ASSETS_OUT)
    ensure_dir(ASSETS_OUT)
    (ASSETS_OUT / "images").mkdir(parents=True, exist_ok=True)
    (ASSETS_OUT / "audio").mkdir(parents=True, exist_ok=True)
    (ASSETS_OUT / "data").mkdir(parents=True, exist_ok=True)

    # ---- Step 1: Download CUE and BIN -------------------------------------
    log_section("STEP 1 — DOWNLOAD FROM INTERNET ARCHIVE")
    ensure_dir(DOWNLOAD_DIR)

    cue_path = DOWNLOAD_DIR / CUE_FILENAME
    bin_path = DOWNLOAD_DIR / BIN_FILENAME

    cues_ok = download_file(
        f"{DOWNLOAD_BASE}/{CUE_FILENAME}", cue_path, CUE_FILENAME,
        EXPECTED_CHECKSUMS[CUE_FILENAME],
    )
    bins_ok = download_file(
        f"{DOWNLOAD_BASE}/{BIN_FILENAME}", bin_path, BIN_FILENAME,
        EXPECTED_CHECKSUMS[BIN_FILENAME],
    )

    if not cues_ok or not bins_ok:
        log.error("Aborting: required archive files could not be verified.")
        return 1

    # ---- Step 2: Extract Mode-1 data track --------------------------------
    log_section("STEP 2 — EXTRACT MODE-1 DATA TRACK")
    ensure_dir(EXTRACT_DIR)
    data_track_path = EXTRACT_DIR / "data_track.bin"
    sectors = extract_mode1_track(bin_path, cue_path, data_track_path)
    if sectors == 0:
        log.error("Aborting: data track extraction failed.")
        return 1

    # ---- Step 3: Parse ISO-9660 filesystem --------------------------------
    log_section("STEP 3 — PARSE DISC FILESYSTEM (ISO-9660)")
    iso_reader = IsoReader(data_track_path)
    iso_reader.parse_volume_descriptor()
    entries = iso_reader.walk_root()

    log.info("Root directory entries: %d", len(entries))
    dirs = [e for e in entries if e["is_dir"]]
    files = [e for e in entries if not e["is_dir"]]
    log.info("  directories: %d | files: %d", len(dirs), len(files))
    for d in dirs[:20]:
        log.info("  DIR  %s", d["name"])

    # ---- Step 4: Extract & classify files ---------------------------------
    log_section("STEP 4 — EXTRACT & CLASSIFY GAME RESOURCES")
    image_count = audio_count = data_count = 0
    manifest: Dict[str, dict] = {}
    counter = {"image": 0, "audio": 0, "data": 0}

    def process_blob(blob: bytes, source_name: str, source_tag: str) -> None:
        nonlocal image_count, audio_count, data_count, counter

        if len(blob) == 0:
            return

        # Sanitize the original name for safe filesystem use.
        safe_source = re.sub(r"[\x00\x01-\x08\x0b\x0c\x0e-\x1f]", "_", source_name)
        safe_source = re.sub(r"[^A-Za-z0-9._-]", "_", safe_source) or f"asset_{counter['data']}"

        # Persist raw blob to data staging for magic-byte detection.
        staging = EXTRACT_DIR / "staging" / safe_source
        staging.parent.mkdir(parents=True, exist_ok=True)
        staging.write_bytes(blob)

        category, fmt, dims = classify(Path(safe_source), blob)

        dest_dir = ASSETS_OUT / category
        dest_dir.mkdir(parents=True, exist_ok=True)
        display_name = source_name if source_name and all(c.isprintable() and c not in "\x00" for c in source_name) else f"asset_{counter[category]}"
        safe_name = re.sub(r"[^A-Za-z0-9._-]", "_", display_name) or f"file_{counter[category]}"
        dest_path = dest_dir / safe_name
        if dest_path.exists():
            dest_path = dest_dir / f"{safe_name}_{counter[category]}"
        dest_path.write_bytes(blob)

        rel = f"assets/{category}/{dest_path.name}"
        manifest[rel] = {
            "source_name": display_name,
            "category": category,
            "format": fmt,
            "size_bytes": len(blob),
            "resolution": list(dims) if dims else None,
            "md5": hashlib.md5(blob).hexdigest(),
            "extracted_from": source_tag,
            "offset": None,
        }
        counter[category] += 1
        if category == "image":
            image_count += 1
        elif category == "audio":
            audio_count += 1
        else:
            data_count += 1

        log.info("  [%s] %s -> %s (%s, %s bytes)",
                 category.upper(), display_name, rel, fmt,
                 human_size(len(blob)))

    # Use ISO-9660 entries when present.
    iso_entries: List[Tuple[bytes, str, int, int]] = []
    for entry in files:
        name = entry["name"]
        size = entry["size"]
        lba = entry["lba"]
        if size == 0:
            log.info("  SKIP (empty) %s", name)
            continue
        try:
            blob = iso_reader.extract_file(lba, size)
        except Exception as exc:  # noqa: BLE02
            log.error("  CORRUPT read %s (lba=%d size=%d): %s", name, lba, size, exc)
            continue
        iso_entries.append((blob, name, lba, size))

    if iso_entries:
        for blob, name, lba, size in iso_entries:
            process_blob(blob, name, "iso-9660")
    else:
        # Fallback: magic-byte scan of the raw data track (HFS / proprietary).
        log.warning("ISO-9660 yielded no files; running magic-byte fallback scan.")
        data_track_path = EXTRACT_DIR / "data_track.bin"
        hits = scan_data_track(data_track_path)
        seen: set = set()
        for blob, off in hits:
            # Deduplicate overlapping carves.
            key = (off, len(blob))
            if key in seen:
                continue
            seen.add(key)
            process_blob(blob, f"scan_{off:08x}", "magic-scan")

    # ---- Step 5: Manifest -------------------------------------------------
    log_section("STEP 5 — WRITE MANIFEST")
    manifest["_summary"] = {
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        "source_iso": ARCHIVE_TITLE,
        "archive_identifier": ARCHIVE_IDENTIFIER,
        "data_track_sectors": sectors,
        "images": image_count,
        "audio": audio_count,
        "data_files": data_count,
        "total_extracted": image_count + audio_count + data_count,
    }
    MANIFEST_PATH.write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    log.info("Manifest written: %s (%s)", MANIFEST_PATH,
             human_size(MANIFEST_PATH.stat().st_size))

    dt = time.time() - t0
    log.info("EXTRACTION COMPLETE — %s images | %s audio | %s data | %.2fs",
             image_count, audio_count, data_count, dt)

    if image_count == 0 and audio_count == 0 and data_count == 0:
        log.warning("WARNING: No assets classified. The disc may use a proprietary "
                    "container; check extractor.log and re-run with magic-scan enabled.")
        return 0  # not a hard failure; partial manifest exists
    return 0


if __name__ == "__main__":
    sys.exit(main())
