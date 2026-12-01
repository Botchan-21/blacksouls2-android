#!/usr/bin/env python3
"""Pasang terjemahan Indonesia (XLSX owner) kembali ke data game BS2.

Cara kerja: patch BINER file .rvdata2 (bukan re-serialisasi Marshal) —
setiap string diganti isinya di span-nya (lihat marshal_patch.py).
Lookup memakai mapping JSON hasil ekstraksi + kolom Indonesia dari XLSX.

- Dialog: blok 101/401 & 105/405 (baris per baris, karena tiap baris 401
  adalah satu objek string); Pilihan 102 (satu string per opsi).
  Kode tepi + baris kosong tepi dipasang ulang dari JSON (prefix/suffix/
  blank_prefix/blank_suffix); penanda glitch ␎/␏/␡ dikembalikan ke byte
  kontrol \x0e/\x0f/\x7f. Jumlah baris terjemahan == asli (sudah divalidasi).
- Item & Sistem: ganti utuh string nama/deskripsi/julukan/profil/istilah/
  mata uang (lookup lewat (source, jenis) persis seperti builder).
- Baris dengan Indonesia kosong di XLSX dilewati (tetap Inggris) — itu
  benar untuk 4 nama musuh pemisah (==Nameless Forest== dst).
- Konflik (satu objek string dipakai dua blok dengan terjemahan berbeda)
  dicatat dan baris itu dilewati (aman: tetap Inggris).

Keluaran: ~/workspace/black-souls-ii/staging/data-id/<file>.rvdata2
(hanya file yang berubah) + data-id.zip + laporan JSON.
"""
import sys
import os
import json
import glob
import zipfile
import hashlib
from collections import defaultdict

sys.path.insert(0, '/home/hatch/workspace/black-souls-ii')
from marshal_patch import SpanMarshal, light_norm, splice_patch
from rgss3a_extract import Marshal
import openpyxl

WS = '/home/hatch/workspace/black-souls-ii'
DATA_DIR = os.path.join(WS, 'staging/data')
OUT_DIR = os.path.join(WS, 'staging/data-id')
JSON_PATH = os.path.join(WS, 'bs2-dialogue-extract.json')
XLSX_PATH = '/home/hatch/workspace/user/files/BS2-Indonesia_LENGKAP_revisi_0_jcyx.xlsx'
PACK_VERSION = '1'

GLITCH_UNMAP = {'␎': '\x0e', '␏': '\x0f', '␡': '\x7f'}


def unmap_glitch(s):
    return ''.join(GLITCH_UNMAP.get(c, c) for c in s)


def dec(b):
    """bytes -> str (sama seperti bs2data.norm: UTF-8, replace)."""
    if isinstance(b, bytes):
        return b.decode('utf-8', 'replace')
    return b if isinstance(b, str) else ''


def load_lookups():
    mapping = json.load(open(JSON_PATH, encoding='utf-8'))
    wb = openpyxl.load_workbook(XLSX_PATH, read_only=True, data_only=True)
    id_x = {r[0]: r[5] for r in wb['Dialog & Narasi'].iter_rows(min_row=2, values_only=True)}
    sys_x = {r[0]: r[4] for r in wb['Item & Sistem'].iter_rows(min_row=2, values_only=True)}
    dialog = {}
    for r in mapping['rows']:
        indo = id_x.get(r['id'])
        if indo in (None, ''):
            continue
        dialog[(r['type'], r['speaker'], r['raw'])] = {
            'indo': indo, 'prefix': r['prefix_codes'], 'suffix': r['suffix_codes'],
            'bp': r['blank_prefix'], 'bs': r['blank_suffix'], 'id': r['id'],
        }
    syslk = {}
    for r in mapping['sysRows']:
        indo = sys_x.get(r['id'])
        if indo in (None, ''):
            continue
        syslk[(r['source'], r['jenis'])] = {'indo': indo, 'id': r['id'], 'english': r['english']}
    return dialog, syslk


class Installer:
    def __init__(self, dialog_lk, sys_lk):
        self.dlk = dialog_lk
        self.slk = sys_lk
        self.repl = {}      # id(bytes) -> new bytes (per file, direset tiap file)
        self.spans = None   # SpanMarshal.spans untuk file aktif
        self.misses = []    # blok tidak ketemu di mapping
        self.conflicts = []  # satu objek, dua terjemahan berbeda
        self.skipped_empty = 0
        self.stats = defaultdict(int)

    def replace(self, old_bytes, new_str, where):
        """Catat penggantian satu objek string. new_str = str (akan di-encode UTF-8)."""
        if not isinstance(old_bytes, bytes):
            return
        new_bytes = unmap_glitch(new_str).encode('utf-8')
        if new_bytes == old_bytes:
            return  # no-op
        oid = id(old_bytes)
        if oid in self.repl:
            if self.repl[oid] != new_bytes:
                self.conflicts.append({'where': where, 'old': dec(old_bytes)[:80],
                                       'a': dec(self.repl[oid])[:80], 'b': dec(new_bytes)[:80]})
            return
        if oid not in self.spans:
            self.misses.append({'where': where, 'alasan': 'objek string tanpa span',
                                'teks': dec(old_bytes)[:80]})
            return
        self.repl[oid] = new_bytes
        self.stats['penggantian'] += 1

    def dialog_block(self, lines, tipe, speaker, where):
        """lines: list objek bytes (satu per perintah 401/405)."""
        raw = '\n'.join(dec(x) for x in lines)
        key = (tipe, speaker, raw)
        row = self.dlk.get(key)
        if row is None:
            self.misses.append({'where': where, 'tipe': tipe, 'pembicara': speaker,
                                'raw': raw[:120]})
            return
        disp = row['indo'].split('\n')
        disp[0] = ''.join(row['prefix']) + disp[0]
        disp[-1] = disp[-1] + ''.join(row['suffix'])
        full = [''] * row['bp'] + disp + [''] * row['bs']
        if len(full) != len(lines):
            self.misses.append({'where': where, 'tipe': tipe, 'alasan': 'jumlah baris tidak cocok',
                                'baris_asli': len(lines), 'baris_terjemahan': len(full),
                                'id': row['id']})
            return
        for old_b, new_line in zip(lines, full):
            self.replace(old_b, new_line, f"{where} [{row['id']}]")

    def scan_list(self, cmdlist, fname):
        i = 0
        n = len(cmdlist)
        while i < n:
            cmd = cmdlist[i]
            if not isinstance(cmd, dict):
                i += 1
                continue
            code = cmd.get('code')
            params = cmd.get('parameters') or []
            if code == 101:
                face = dec(params[0]) if params and isinstance(params[0], bytes) else ''
                lines = []
                j = i + 1
                while j < n and isinstance(cmdlist[j], dict) and cmdlist[j].get('code') == 401:
                    p = cmdlist[j].get('parameters') or [b'']
                    lines.append(p[0] if p and isinstance(p[0], bytes) else b'')
                    j += 1
                if lines:
                    self.dialog_block(lines, 'Dialog', face, f'{fname} cmd#{i}')
                i = j
                continue
            if code == 102:
                opts = params[0] if params and isinstance(params[0], list) else []
                for oi, opt in enumerate(opts):
                    if not isinstance(opt, bytes) or dec(opt).strip() == '':
                        continue
                    key = ('Pilihan', '', dec(opt))
                    row = self.dlk.get(key)
                    if row is None:
                        self.misses.append({'where': f'{fname} cmd#{i} opsi{oi}',
                                            'tipe': 'Pilihan', 'raw': dec(opt)[:120]})
                        continue
                    new_opt = ''.join(row['prefix']) + row['indo'] + ''.join(row['suffix'])
                    self.replace(opt, new_opt, f"{fname} cmd#{i} opsi{oi} [{row['id']}]")
                i += 1
                continue
            if code == 105:
                lines = []
                j = i + 1
                while j < n and isinstance(cmdlist[j], dict) and cmdlist[j].get('code') == 405:
                    p = cmdlist[j].get('parameters') or [b'']
                    lines.append(p[0] if p and isinstance(p[0], bytes) else b'')
                    j += 1
                if lines:
                    self.dialog_block(lines, 'Dialog', '', f'{fname} cmd#{i}')
                i = j
                continue
            i += 1

    def sys_field(self, obj_bytes, source, jenis, where):
        row = self.slk.get((source, jenis))
        if row is None:
            # Tidak ada baris di mapping (mis. deskripsi kosong di game) -> lewati diam-diam
            return
        if dec(obj_bytes) != row['english']:
            self.misses.append({'where': where, 'alasan': 'teks game != english mapping',
                                'game': dec(obj_bytes)[:80], 'mapping': row['english'][:80],
                                'id': row['id']})
            return
        self.replace(obj_bytes, row['indo'], f"{where} [{row['id']}]")

    def patch_file(self, fname):
        """Patch satu file .rvdata2. Kembalikan (patched_bytes|None, n_repl)."""
        path = os.path.join(DATA_DIR, fname)
        data = open(path, 'rb').read()
        sm = SpanMarshal(data)
        tree = light_norm(sm.parse())
        self.repl = {}
        self.spans = sm.spans
        self.stats['file_diproses'] += 1

        if fname.startswith('Map') and fname.endswith('.rvdata2'):
            events = tree.get('events') or {}
            for ev_id, ev in events.items():
                if not isinstance(ev, dict):
                    continue
                for pno, page in enumerate(ev.get('pages') or []):
                    self.scan_list(page.get('list') or [], f'{fname} ev{ev_id} hal{pno}')
        elif fname == 'CommonEvents.rvdata2':
            for ev_id, ev in enumerate(tree):
                if isinstance(ev, dict):
                    self.scan_list(ev.get('list') or [], f'{fname} ev{ev_id}')
        elif fname == 'Troops.rvdata2':
            for tr_id, troop in enumerate(tree):
                if not isinstance(troop, dict):
                    continue
                for pno, page in enumerate(troop.get('pages') or []):
                    self.scan_list(page.get('list') or [], f'{fname} troop{tr_id} hal{pno}')
        elif fname in ('Items.rvdata2', 'Weapons.rvdata2', 'Armors.rvdata2',
                       'Skills.rvdata2', 'States.rvdata2', 'Enemies.rvdata2', 'Classes.rvdata2'):
            kinds = {'Items.rvdata2': ('Item: nama', 'Item: deskripsi'),
                     'Weapons.rvdata2': ('Senjata: nama', 'Senjata: deskripsi'),
                     'Armors.rvdata2': ('Armor: nama', 'Armor: deskripsi'),
                     'Skills.rvdata2': ('Skill: nama', 'Skill: deskripsi'),
                     'States.rvdata2': ('State: nama',),
                     'Enemies.rvdata2': ('Musuh: nama',),
                     'Classes.rvdata2': ('Class: nama',)}[fname]
            for idx, item in enumerate(tree):
                if not isinstance(item, dict):
                    continue
                name = item.get('name')
                if isinstance(name, bytes) and dec(name) != '':
                    self.sys_field(name, f'{fname}, id {idx}', kinds[0], f'{fname} id{idx} nama')
                if len(kinds) > 1:
                    desc = item.get('description')
                    if isinstance(desc, bytes) and dec(desc).strip() != '':
                        self.sys_field(desc, f'{fname}, id {idx}', kinds[1], f'{fname} id{idx} deskripsi')
        elif fname == 'Actors.rvdata2':
            for idx, a in enumerate(tree):
                if not isinstance(a, dict):
                    continue
                name = a.get('name')
                if isinstance(name, bytes) and dec(name) != '':
                    self.sys_field(name, f'Actors.rvdata2, id {idx}', 'Actor: nama', f'Actors id{idx} nama')
                nick = a.get('nickname')
                if isinstance(nick, bytes) and dec(nick).strip() != '':
                    self.sys_field(nick, f'Actors.rvdata2, id {idx}', 'Actor: julukan', f'Actors id{idx} julukan')
                prof = a.get('profile')
                if isinstance(prof, bytes) and dec(prof).strip() != '':
                    self.sys_field(prof, f'Actors.rvdata2, id {idx}', 'Actor: profil', f'Actors id{idx} profil')
        elif fname == 'System.rvdata2':
            terms = tree.get('terms') or {}
            for field, jenis in (('basic', 'Sistem: dasar'), ('params', 'Sistem: parameter'),
                                 ('commands', 'Sistem: perintah')):
                for j, t in enumerate(terms.get(field) or []):
                    if isinstance(t, bytes) and dec(t).strip() != '':
                        self.sys_field(t, f'System.rvdata2, terms.{field}[{j}]', jenis,
                                       f'System terms.{field}[{j}]')
            cu = tree.get('currency_unit')
            if isinstance(cu, bytes) and dec(cu).strip() != '':
                self.sys_field(cu, 'System.rvdata2, currency_unit', 'Sistem: mata uang', 'System currency_unit')
        else:
            return None, 0

        if not self.repl:
            return None, 0
        reps = []
        for oid, new_b in self.repl.items():
            lo, lw, co, cl = self.spans[oid]
            reps.append((lo, lw, co, cl, new_b))
        patched = splice_patch(data, reps)
        # Verifikasi: file hasil patch harus bisa di-parse ulang
        Marshal(patched).parse()
        # Verifikasi: semua string baru ada di file hasil patch
        leaves = []
        def _collect(o):
            if isinstance(o, bytes):
                leaves.append(o)
            elif isinstance(o, list):
                for x in o:
                    _collect(x)
            elif isinstance(o, dict):
                for k, v in o.items():
                    _collect(k)
                    _collect(v)
        _collect(light_norm(Marshal(patched).parse()))
        leaf_set = set(leaves)
        for new_b in self.repl.values():
            assert new_b in leaf_set, f'string baru hilang setelah patch: {new_b[:60]}'
        return patched, len(self.repl)


def main():
    only = sys.argv[1:] or None
    dlk, slk = load_lookups()
    print(f'lookup dialog: {len(dlk)} | lookup sys: {len(slk)}')
    inst = Installer(dlk, slk)
    os.makedirs(OUT_DIR, exist_ok=True)
    files = sorted(os.path.basename(p) for p in glob.glob(os.path.join(DATA_DIR, '*.rvdata2')))
    if only:
        files = [f for f in files if f in only]
    changed = []
    for fname in files:
        patched, n = inst.patch_file(fname)
        if patched is not None:
            out_path = os.path.join(OUT_DIR, fname)
            with open(out_path, 'wb') as f:
                f.write(patched)
            changed.append((fname, len(open(os.path.join(DATA_DIR, fname), 'rb').read()),
                            len(patched), n))
            inst.stats['file_berubah'] += 1
    print(f"file diproses: {inst.stats['file_diproses']} | berubah: {len(changed)} | "
          f"penggantian string: {inst.stats['penggantian']}")
    print(f"misses: {len(inst.misses)} | konflik: {len(inst.conflicts)}")
    for m in inst.misses[:20]:
        print('  MISS:', json.dumps(m, ensure_ascii=False)[:220])
    for c in inst.conflicts[:20]:
        print('  KONFLIK:', json.dumps(c, ensure_ascii=False)[:220])
    for fname, old_sz, new_sz, n in changed[:15]:
        print(f'  {fname}: {old_sz:,} -> {new_sz:,} byte ({n} string)')
    if len(changed) > 15:
        print(f'  ... +{len(changed) - 15} file lagi')
    total_old = sum(c[1] for c in changed)
    total_new = sum(c[2] for c in changed)
    print(f'total ukuran file berubah: {total_old:,} -> {total_new:,} byte')

    # Pack data-id.zip (hanya bila bukan uji satu file)
    if not only and changed:
        xlsx_sha = hashlib.sha256(open(XLSX_PATH, 'rb').read()).hexdigest()
        version_text = (f'version={PACK_VERSION}\n'
                        f'files={len(changed)}\n'
                        f'replacements={inst.stats["penggantian"]}\n'
                        f'xlsx_sha256={xlsx_sha}\n'
                        f'source=BS2-Indonesia_LENGKAP_revisi_0_jcyx.xlsx\n')
        zpath = os.path.join(WS, 'data-id.zip')
        with zipfile.ZipFile(zpath, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for fname, _, _, _ in changed:
                z.write(os.path.join(OUT_DIR, fname), f'Data/{fname}')
            z.writestr('version.txt', version_text)
        print(f'pack: {zpath} ({os.path.getsize(zpath):,} byte, {len(changed)} file + version.txt)')
        # File versi terpisah untuk aset APK (dibaca installer tanpa membuka ZIP)
        vpath = os.path.join(WS, 'data-id-version.txt')
        with open(vpath, 'w', encoding='utf-8') as f:
            f.write(version_text)
        print(f'version: {vpath}')
    report = {'stats': dict(inst.stats), 'changed': changed,
              'misses': inst.misses, 'conflicts': inst.conflicts}
    json.dump(report, open(os.path.join(WS, 'translation-install-report.json'), 'w'),
              ensure_ascii=False, indent=1)
    print('laporan:', os.path.join(WS, 'translation-install-report.json'))


if __name__ == '__main__':
    main()
