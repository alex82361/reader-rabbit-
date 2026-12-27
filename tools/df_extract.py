#!/usr/bin/env python3
"""Extract a Reader Rabbit EDATA_*.DF archive.

Format (reverse-engineered from EDATA_CD.DF / EDATA_HD.DF):
  Header: 'DF\\0\\0' + u32(0) + u32(count)
  Index:  count x u32 offsets, relative to data base (12 + 4*count).
  Resource i spans [base+off[i], base+off[i+1]) (last entry = sentinel).
  Chunk:  tag(4) + u32(0) + u32(16) + u32(payload_len) + payload
  Leaf payload:  tag(4) + u32(data_len) + data
  XXXX containers: payload is a list of sub-chunks, each:
      u32(12) + u32(total) + u32(parent_len) + tag(4) + u32(data_len) + data
  KWAV data: 8-bit delta-encoded samples (start 128), 22050 Hz mono.
"""
import json, struct, sys, wave, os

def parse_df(path):
    d = open(path, 'rb').read()
    assert d[:4] == b'DF\x00\x00', 'bad magic'
    count = struct.unpack('<I', d[8:12])[0]
    base = 12 + 4 * count
    offs = list(struct.unpack(f'<{count}I', d[12:12 + 4 * count]))
    offs.append(len(d) - base)  # sentinel
    return d, base, offs

def kwav_to_wav(data, out_path):
    out = bytearray()
    v = 128
    for b in data:
        v = (v + (b if b < 128 else b - 256)) & 0xFF
        out.append(v)
    with wave.open(out_path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(1); w.setframerate(22050)
        w.writeframes(bytes(out))
    return len(out)

def walk_leaf(buf, pos, outdir, prefix, index):
    """Parse one leaf payload at pos: tag + u32 len + data. Returns end pos."""
    tag = buf[pos:pos + 4].decode('latin1').strip('\x00')
    ln = struct.unpack('<I', buf[pos + 4:pos + 8])[0]
    data = buf[pos + 8:pos + 8 + ln]
    entry = {'tag': tag, 'len': ln, 'path': f'{prefix}{tag}_{ln}'}
    if tag == 'KWAV':
        p = os.path.join(outdir, f'{prefix}KWAV.wav')
        kwav_to_wav(data, p)
        entry['path'] = p
    else:
        p = os.path.join(outdir, f'{prefix}{tag}.bin')
        open(p, 'wb').write(data)
        entry['path'] = p
    index.append(entry)
    return pos + 8 + ln

def walk_xxxx(payload, outdir, prefix, index):
    """XXXX payload = list of sub-chunks."""
    p = 0
    while p + 12 <= len(payload):
        hdr, total, parent = struct.unpack('<III', payload[p:p + 12])
        if hdr != 12 or total <= 0:
            break
        # sub-chunk body at p+12: tag + u32 len + data
        p = walk_leaf(payload, p + 12, outdir, prefix, index)
        # safety: never run past declared total from sub-chunk start
        # (walk_leaf already consumed tag+len+data)

def extract(path, outdir):
    os.makedirs(outdir, exist_ok=True)
    d, base, offs = parse_df(path)
    index = []
    for i in range(len(offs) - 1):
        s, e = base + offs[i], base + offs[i + 1]
        if e <= s:
            continue
        tag = d[s:s + 4].decode('latin1')
        hdr_size = struct.unpack('<I', d[s + 8:s + 12])[0]
        payload = d[s + hdr_size:e]
        rec = {'res': i, 'tag': tag, 'offset': s, 'size': e - s}
        if tag == 'XXXX':
            # distinguish palette (784 bytes, no sub-chunks) from container
            if len(payload) >= 12 and struct.unpack('<I', payload[:4])[0] == 12:
                walk_xxxx(payload, outdir, f'res{i:05d}_', index)
                rec['children'] = len(index)
            else:
                p = os.path.join(outdir, f'res{i:05d}_XXXX.bin')
                open(p, 'wb').write(payload)
                rec['path'] = p
        elif tag in ('KWAV',):
            # leaf: payload = tag + u32 len + data
            walk_leaf(payload, 0, outdir, f'res{i:05d}_', index)
        else:
            # CHR/ANG/FNT0/P800/SNCM: dump full payload (sub-header included)
            safe = tag.strip('\x00')
            p = os.path.join(outdir, f'res{i:05d}_{safe}.bin')
            open(p, 'wb').write(payload)
            rec['path'] = p
        index.append(rec)
    with open(os.path.join(outdir, 'index.json'), 'w') as f:
        json.dump(index, f, indent=1)
    return index

if __name__ == '__main__':
    idx = extract(sys.argv[1], sys.argv[2])
    from collections import Counter
    print('resources:', len(idx))
    print(Counter(r['tag'] for r in idx))
    print('files written:', len(os.listdir(sys.argv[2])))
