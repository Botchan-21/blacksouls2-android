#!/usr/bin/env python3
"""Repack Game.rgss3a (RGSSAD v3) dengan file Data yang sudah diterjemahkan.

Format (dari rgss3a_extract.py, cerminan mkxp-z rgssad.cpp):
- Header 8 byte: 'RGSSAD' + \\x00 + \\x03, lalu 4 byte base (u32 LE).
- base_magic = (base*9+3) & 0xFFFFFFFF.
- Tabel: per entri 16 byte (offset, size, magic, name_len — masing-masing
  XOR base_magic) + nama (tiap byte XOR (base_magic >> (8*(i%4))) & 0xFF).
  Diakhiri terminator 16 byte (offset ter-decode == 0).
- Data: tiap entri di-offset-nya, dienkripsi XOR dword-wise dengan rantai
  magic (m = magic; per dword: p = d ^ m; m = (m*7+3) & MASK); XOR itu
  simetris, jadi fungsi decrypt == encrypt.
- Layout asli: data berurutan sesuai urutan tabel, tanpa gap.

Writer: salin header+base+terminator asli; tabel ditulis ulang dengan
offset/size baru; entri yang tidak diganti disalin ENKRIPSI-nya verbatim
(dijamin byte-identik); entri yang diganti dienkripsi dari file patch.
Verifikasi: tabel sama (nama+magic), byte enkripsi entri tak tersentuh
identik, entri pengganti ter-dekripsi == file patch + bisa di-parse Marshal.
"""
import sys
import os
import struct

sys.path.insert(0, '/home/hatch/workspace/black-souls-ii')
from rgss3a_extract import parse_table, decrypt_entry, MASK

WS = '/home/hatch/workspace/black-souls-ii'
ORIG = os.path.join(WS, 'Game.rgss3a')
PATCHED_DIR = os.path.join(WS, 'staging/data-id')
OUT = os.path.join(WS, 'Game-id.rgss3a')


def xor_name(name_bytes, base_magic):
    return bytes(b ^ ((base_magic >> (8 * (i % 4))) & 0xFF)
                 for i, b in enumerate(name_bytes))


def encrypt_entry(plain, magic):
    """Enkripsi (== dekripsi, XOR simetris) satu entri."""
    size = len(plain)
    out = bytearray(size)
    m = magic
    n_full = size // 4
    for i in range(n_full):
        d = struct.unpack_from('<I', plain, i * 4)[0]
        p = d ^ m
        m = (m * 7 + 3) & MASK
        struct.pack_into('<I', out, i * 4, p)
    tail = size % 4
    if tail:
        for j in range(tail):
            out[n_full * 4 + j] = plain[n_full * 4 + j] ^ ((m >> (8 * j)) & 0xFF)
    return bytes(out)


def pack(orig_path, patched_dir, out_path):
    with open(orig_path, 'rb') as f:
        entries = parse_table(f)  # dict (urutan baca dipertahankan)
        f.seek(0)
        header = f.read(8)
        base_raw = f.read(4)
        base = struct.unpack('<I', base_raw)[0]
        base_magic = (base * 9 + 3) & MASK
        # ukuran tabel + terminator asli
        table_size = sum(16 + len(n.encode('utf-8')) for n in entries)
        f.seek(12 + table_size)
        terminator = f.read(16)
        assert len(terminator) == 16, 'terminator tidak ditemukan'
        # data asli (untuk salin verbatim entri tak tersentuh)
        orig_data = open(orig_path, 'rb')
    # file patch: nama arsip (Data\X) -> path lokal
    patch_map = {}
    for fn in os.listdir(patched_dir):
        if fn.endswith('.rvdata2'):
            patch_map[fn] = os.path.join(patched_dir, fn)
    # hitung layout baru
    new_entries = []  # (nama, offset_baru, size_baru, magic, name_len)
    data_start = 12 + table_size + 16
    off = data_start
    for name, (o_off, o_size, o_magic) in entries.items():
        base_name = name.split('\\')[-1]
        if base_name in patch_map:
            new_size = os.path.getsize(patch_map[base_name])
        else:
            new_size = o_size
        new_entries.append((name, off, new_size, o_magic, len(name.encode('utf-8'))))
        off += new_size
    total_size = off
    print(f'entri: {len(entries)} | diganti: {len(patch_map)} | ukuran baru: {total_size:,} byte '
          f'(asli {os.path.getsize(orig_path):,})')
    with open(out_path, 'wb') as out:
        out.write(header)
        out.write(base_raw)
        for name, n_off, n_size, magic, name_len in new_entries:
            out.write(struct.pack('<IIII',
                                  n_off ^ base_magic, n_size ^ base_magic,
                                  magic ^ base_magic, name_len ^ base_magic))
            out.write(xor_name(name.encode('utf-8'), base_magic))
        out.write(terminator)
        assert out.tell() == data_start, (out.tell(), data_start)
        for (name, n_off, n_size, magic, _), (o_name, (o_off, o_size, o_magic)) in zip(new_entries, entries.items()):
            assert name == o_name and magic == o_magic
            assert out.tell() == n_off, (name, out.tell(), n_off)
            base_name = name.split('\\')[-1]
            if base_name in patch_map:
                with open(patch_map[base_name], 'rb') as pf:
                    plain = pf.read()
                assert len(plain) == n_size
                out.write(encrypt_entry(plain, magic))
            else:
                # salin enkripsi verbatim (streaming, 1 MB)
                orig_data.seek(o_off)
                remaining = o_size
                while remaining > 0:
                    chunk = orig_data.read(min(1 << 20, remaining))
                    if not chunk:
                        raise IOError(f'EOF saat menyalin {name}')
                    out.write(chunk)
                    remaining -= len(chunk)
    orig_data.close()
    assert os.path.getsize(out_path) == total_size
    print('repack selesai:', out_path)
    return entries, new_entries


def verify(orig_path, new_path, patched_dir):
    from rgss3a_extract import Marshal
    with open(orig_path, 'rb') as f:
        orig_entries = parse_table(f)
    with open(new_path, 'rb') as f:
        new_entries = parse_table(f)
    assert list(orig_entries) == list(new_entries), 'urutan/nama entri berubah'
    assert len(orig_entries) == len(new_entries) == 2591
    patch_map = {fn: os.path.join(patched_dir, fn)
                 for fn in os.listdir(patched_dir) if fn.endswith('.rvdata2')}
    n_replaced = n_untouched = 0
    bad = []
    with open(orig_path, 'rb') as fo, open(new_path, 'rb') as fn:
        for name, (o_off, o_size, o_magic) in orig_entries.items():
            n_off, n_size, n_magic = new_entries[name]
            assert o_magic == n_magic, f'magic berubah: {name}'
            base_name = name.split('\\')[-1]
            if base_name in patch_map:
                n_replaced += 1
                # dekripsi entri baru, bandingkan dengan file patch + parse Marshal
                new_plain = decrypt_entry(fn, (n_off, n_size, n_magic))
                patch_bytes = open(patch_map[base_name], 'rb').read()
                if new_plain != patch_bytes:
                    bad.append(f'pengganti tidak cocok: {name}')
                try:
                    Marshal(new_plain).parse()
                except Exception as e:
                    bad.append(f'pengganti gagal parse Marshal: {name}: {e}')
                if n_size != len(patch_bytes):
                    bad.append(f'ukuran pengganti salah: {name}')
            else:
                n_untouched += 1
                if n_size != o_size:
                    bad.append(f'ukuran tak tersentuh berubah: {name}')
                    continue
                # bandingkan byte ENKRIPSI langsung (tanpa dekripsi)
                fo.seek(o_off)
                fn.seek(n_off)
                remaining = o_size
                while remaining > 0:
                    k = min(1 << 20, remaining)
                    if fo.read(k) != fn.read(k):
                        bad.append(f'byte tak tersentuh berubah: {name}')
                        break
                    remaining -= k
    print(f'verifikasi: diganti {n_replaced} | tak tersentuh {n_untouched} | masalah {len(bad)}')
    for b in bad[:20]:
        print('  MASALAH:', b)
    return not bad


def main():
    entries, new_entries = pack(ORIG, PATCHED_DIR, OUT)
    ok = verify(ORIG, OUT, PATCHED_DIR)
    print('VERIFIKASI:', 'LOLOS' if ok else 'GAGAL')
    if not ok:
        sys.exit(1)


if __name__ == '__main__':
    main()
