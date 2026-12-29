#!/usr/bin/env python3
"""P800 container parser + encoding probes (Reader Rabbit 1st Grade DF resources).

Container (verified against res00203_ANG.bin embedded P800, res05076/res00809):
    tag     4s   'P800'
    w, h    u16le x2
    field   u16le = 513 (0x0201) in all samples; next u16 = 0
    data_len u32le
    offs    h x u32le  -- row i starts at offs[i] + 12 (NOT data start)
    rows    row i = data[12+offs[i] : 12+offs[i+1]], last ends at 12+data_len

Pixel encoding inside a row: UNCRACKED as of 2026-12-29.
Evidence gathered by this script:
  * row byte counts imply variable-length coding: 19 bytes for a 640-px flat
    row (res05076) vs ~530 bytes for a photographic row (res00809);
    ~0.8-7.1 bits/px overall.
  * fixed (run-length, colour) bit-packed schemes (1-9 bit lengths, 1-8 bit
    colours, MSB/LSB, either field order, len or len+1) never consume the
    row exactly -- see probe_fixed_run_colour().
  * smooth rows (34x28 sprite rows 13-23) increment/decrement slowly, and
    flat regions emit near-repeating byte patterns (c9/cb, bc/be/bf), i.e.
    a predictive / entropy-coded bitstream, not byte-aligned RLE.
"""
import struct, sys
from pathlib import Path

def u32(b, o): return struct.unpack('<I', b[o:o+4])[0]

def parse_p800(blob):
    assert blob[:4] == b'P800', blob[:4]
    w, h = struct.unpack('<HH', blob[4:8])
    field = struct.unpack('<H', blob[8:10])[0]
    dlen = u32(blob, 12)
    offs = [u32(blob, 16 + 4*i) for i in range(h)]
    starts = [o + 12 for o in offs] + [12 + dlen]
    rows = [blob[starts[i]:starts[i+1]] for i in range(h)]
    return dict(w=w, h=h, field=field, dlen=dlen, offs=offs, rows=rows)

def parse_ang(blob):
    """ANG: u32 header fields, then embedded P800 at the 7th header word."""
    hdr = struct.unpack('<10I', blob[:40])
    # verified: res00203 -> hdr[6]=68 (count?), hdr[7]=94 (P800 offset)
    return hdr, blob[hdr[7]:hdr[8]]

def probe_fixed_run_colour(rows, w):
    """Return best (exact-row count) over fixed run/colour bit schemes."""
    def bits_msb(d): return ''.join(f'{b:08b}' for b in d)
    def bits_lsb(d): return ''.join(f'{b:08b}'[::-1] for b in d)
    best = (0, None)
    for name, bf in (('msb', bits_msb), ('lsb', bits_lsb)):
        for lb in range(1, 10):
            for cb in range(1, 9):
                for order in ('len_then_col', 'col_then_len'):
                    ok = 0
                    for r in rows:
                        bits, pos, px = bf(r), 0, 0
                        try:
                            while px < w:
                                if pos + lb + cb > len(bits): raise ValueError
                                if order == 'len_then_col':
                                    ln = int(bits[pos:pos+lb], 2); pos += lb + cb
                                else:
                                    pos += cb; ln = int(bits[pos:pos+lb], 2); pos += lb
                                px += ln + 1
                            if px == w and len(bits) - pos < lb + cb: ok += 1
                        except Exception: pass
                    if ok > best[0]: best = (ok, (name, lb, cb, order))
    return best

if __name__ == '__main__':
    base = Path(sys.argv[1] if len(sys.argv) > 1 else
                '/home/alexs/.hermes/profiles/rea/cache/scratch/reader-rabbit-work/iso/df_cd')
    for name in ('res05076_P800.bin', 'res00809_P800.bin'):
        p = parse_p800((base / name).read_bytes())
        print(name, p['w'], 'x', p['h'], 'field', p['field'], 'dlen', p['dlen'],
              'row lens', [len(r) for r in p['rows'][:3]], '...', [len(r) for r in p['rows'][-3:]])
    hdr, p800 = parse_ang((base / 'res00203_ANG.bin').read_bytes())
    p = parse_p800(p800)
    print('res00203_ANG.bin hdr', hdr, 'P800', p['w'], 'x', p['h'], 'dlen', p['dlen'])
    print('row lens', [len(r) for r in p['rows']])
    print('rows 2-8 identical:', len({p['rows'][i] for i in range(2, 9)}) == 1)
    print('best fixed run/colour scheme:', probe_fixed_run_colour(p['rows'], p['w']))
