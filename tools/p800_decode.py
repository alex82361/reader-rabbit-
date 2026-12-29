#!/usr/bin/env python3
"""Decode Reader Rabbit P800 images (DF / ANG resources).

Container (verified on all 1,980 P800s in iso/df_cd):
    tag     4s  'P800'
    w, h    u16le
    field   u16le = 513 (0x0201), then u16le 0
    data_len u32le
    offs    h x u32le  -- row i starts at offs[i] + 12, last row ends at
            12 + data_len

Row pixel encoding (PackBits-style, cracked 2026-12-29):
    header byte h:
      h <  0x80 : copy next h bytes literally
      h >= 0x80 : repeat next byte (h - 0x80) times
    Rows decode to exactly w bytes each (grayscale 0-255).
"""
import struct, zlib, sys
from pathlib import Path

def u32(b, o): return struct.unpack('<I', b[o:o+4])[0]

def parse_p800(blob):
    if blob[:4] != b'P800':
        raise ValueError('not P800')
    w, h = struct.unpack('<HH', blob[4:8])
    if struct.unpack('<H', blob[8:10])[0] != 513:
        raise ValueError('bad P800 field')
    dlen = u32(blob, 12)
    offs = [u32(blob, 16 + 4*i) for i in range(h)]
    starts = [o + 12 for o in offs] + [12 + dlen]
    rows = [blob[starts[i]:starts[i+1]] for i in range(h)]
    return w, h, rows

def decode_row(r, w):
    out = bytearray(); i = 0
    while i < len(r):
        hdr = r[i]; i += 1
        if hdr < 0x80:
            if i + hdr > len(r): raise ValueError('literal overrun')
            out += r[i:i+hdr]; i += hdr
        else:
            if i >= len(r): raise ValueError('run overrun')
            out += bytes([r[i]]) * (hdr - 0x80); i += 1
    if len(out) != w: raise ValueError(f'row decoded to {len(out)} != {w}')
    return bytes(out)

def decode_image(blob):
    w, h, rows = parse_p800(blob)
    return w, h, [decode_row(r, w) for r in rows]

def write_png_gray(path, w, h, rows):
    raw = b''.join(b'\x00' + r for r in rows)
    def chunk(t, data):
        c = t + data
        return struct.pack('>I', len(data)) + c + struct.pack('>I', zlib.crc32(c) & 0xffffffff)
    png = (b'\x89PNG\r\n\x1a\n'
           + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 0, 0, 0, 0))
           + chunk(b'IDAT', zlib.compress(raw))
           + chunk(b'IEND', b''))
    Path(path).write_bytes(png)

if __name__ == '__main__':
    base = Path(sys.argv[1] if len(sys.argv) > 1 else
                '/home/alexs/.hermes/profiles/rea/cache/scratch/reader-rabbit-work/iso/df_cd')
    outdir = Path(sys.argv[2] if len(sys.argv) > 2 else '/tmp/p800_png')
    outdir.mkdir(parents=True, exist_ok=True)
    n = 0
    for f in sorted(base.glob('*_P800.bin')):
        w, h, rows = decode_image(f.read_bytes())
        write_png_gray(outdir / f'{f.stem}.png', w, h, rows)
        n += 1
        print(f.name, f'{w}x{h}')
    # embedded P800 in res00203_ANG.bin (offset/length from ANG header words 7,8)
    d = (base / 'res00203_ANG.bin').read_bytes()
    hdr = struct.unpack('<10I', d[:40])
    w, h, rows = decode_image(d[hdr[7]:hdr[8]])
    write_png_gray(outdir / 'res00203_P800.png', w, h, rows)
    print('res00203_ANG.bin embedded', f'{w}x{h}')
    print(f'wrote {n + 1} PNGs to {outdir}')
