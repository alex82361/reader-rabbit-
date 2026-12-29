#!/usr/bin/env python3
"""Generate assets/images/p800/*.png + manifest.json from the DF extract.

Scans every *_ANG.bin / *_P800.bin in iso/df_cd for P800 blobs (validated by
the 513 field), decodes them with p800_decode and writes one PNG per unique
blob (sha256 of the raw P800 bytes), named <res>_<offset>.png, plus a
manifest.json mapping each asset back to its source. Run from repo root:

    python3 tools/p800_to_assets.py [df_cd_dir] [assets_dir]
"""
import glob, hashlib, json, os, struct, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from p800_decode import parse_p800, write_png_gray

def main():
    base = sys.argv[1] if len(sys.argv) > 1 else \
        os.path.expanduser('~/.hermes/profiles/rea/cache/scratch/reader-rabbit-work/iso/df_cd')
    out = sys.argv[2] if len(sys.argv) > 2 else \
        os.path.join(os.path.dirname(os.path.abspath(__file__)), '..',
                     'android/app/src/main/assets/images/p800')
    os.makedirs(out, exist_ok=True)
    seen, manifest = {}, []
    for f in sorted(glob.glob(os.path.join(base, '*'))):
        d = open(f, 'rb').read(); idx = 0
        while True:
            idx = d.find(b'P800', idx)
            if idx < 0: break
            try:
                w, h, rows = parse_p800(d[idx:])
                if not w or not h: idx += 4; continue
                dlen = struct.unpack('<I', d[idx+12:idx+16])[0]
                blob = d[idx:idx+12+dlen]
                if len(blob) != 12 + dlen: idx += 4; continue
            except Exception:
                idx += 4; continue
            key = hashlib.sha256(blob).hexdigest()
            if key not in seen:
                seen[key] = True
                name = f"{os.path.basename(f).split('_')[0]}_{idx}.png"
                # decode via p800_decode helpers (re-decode rows to bytes)
                sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
                from p800_decode import decode_row
                dec = [decode_row(r, w) for r in rows]
                write_png_gray(os.path.join(out, name), w, h, dec)
                manifest.append({'file': name, 'source': os.path.basename(f),
                                 'offset': idx, 'w': w, 'h': h})
            idx += 4
    manifest.sort(key=lambda m: (m['source'], m['offset']))
    with open(os.path.join(out, 'manifest.json'), 'w') as fh:
        json.dump(manifest, fh, indent=1)
    print(f'wrote {len(manifest)} unique P800 PNGs + manifest.json to {out}')
    total = sum(os.path.getsize(os.path.join(out, m['file'])) for m in manifest)
    print(f'total PNG bytes: {total:,}')

if __name__ == '__main__':
    main()
