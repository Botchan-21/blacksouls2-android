#!/usr/bin/env python3
"""Validasi XLSX terjemahan BS2 terhadap mapping JSON hasil ekstraksi.

Cek:
  a. ID di XLSX == ID di JSON (Dialog 12.413, Item&Sistem 4.585)
  b. Kolom Inggris XLSX == english JSON (user tidak boleh mengubah Inggris)
  c. Kode escape di tengah teks harus utuh di terjemahan (multiset sama,
     urutan sama): \\c[n], \\V[n], \\n[n], \\{, \\}, \\., \\^, \\!, \\\\,
     \\G, \\I[n], \\P[n], serta penanda glitch ␎/␏/␡
  d. Jumlah baris (\\n) harus sama (pilihan = wajib 1 baris)
  e. Terjemahan kosong hanya boleh untuk baris yang Inggris-nya kosong
Laporan ditulis ke stdout + JSON ringkas (untuk dipakai installer).
"""
import json
import re
import sys
from collections import Counter

import openpyxl

XLSX = "/home/hatch/workspace/user/files/BS2-Indonesia_LENGKAP_revisi_0_jcyx.xlsx"
JSON = "/home/hatch/workspace/black-souls-ii/bs2-dialogue-extract.json"

# Kode escape RPG Maker di tengah teks (yang harus dipertahankan penerjemah).
# \\n[n] / \\N[n] = nama aktor, \\V[n] = nilai variabel, \\c[n] = warna,
# \\{ \\} = ukuran font, \\. \\^ = jeda, \\! = tunggu input, \\\\ = backslash,
# \\G = mata uang, \\I[n] = ikon, \\P[n] = tunggu n frame.
CODE_RE = re.compile(r"\\(?:[cC]\[\d+\]|[Vv]\[\d+\]|[nN]\[\d+\]|[Gg]|[Ii]\[\d+\]|[Pp]\[\d+\]|[{}\.!^\\])")
GLITCH_RE = re.compile(r"[␎␏␡]")


def codes(text):
    return CODE_RE.findall(text or "")


def glitch(text):
    return GLITCH_RE.findall(text or "")


def main():
    mapping = json.load(open(JSON))
    wb = openpyxl.load_workbook(XLSX, read_only=True, data_only=True)

    report = {"dialog": [], "sys": [], "summary": {}}
    n_code_bad = n_line_bad = n_en_bad = n_empty = 0

    # --- Dialog & Narasi ---
    jrows = {r["id"]: r for r in mapping["rows"]}
    xrows = {}
    for r in wb["Dialog & Narasi"].iter_rows(min_row=2, values_only=True):
        xrows[r[0]] = r
    missing = sorted(set(jrows) - set(xrows))
    extra = sorted(set(xrows) - set(jrows))
    for rid in sorted(jrows):
        jr = jrows[rid]
        xr = xrows.get(rid)
        if xr is None:
            continue
        en_x, id_x = xr[4], xr[5]
        if en_x != jr["english"]:
            n_en_bad += 1
            report["dialog"].append({"id": rid, "masalah": "Inggris berubah",
                                     "json": jr["english"][:120], "xlsx": (en_x or "")[:120]})
        if id_x in (None, ""):
            n_empty += 1
            report["dialog"].append({"id": rid, "masalah": "Terjemahan kosong",
                                     "english": jr["english"][:120]})
            continue
        # kode tengah teks (prefix/suffix sudah disimpan terpisah di JSON,
        # jadi yang dicek di sini hanya kode yang ada di kolom Inggris)
        if codes(jr["english"]) != codes(id_x):
            n_code_bad += 1
            report["dialog"].append({"id": rid, "masalah": "Kode escape berubah",
                                     "english": jr["english"][:160],
                                     "terjemahan": id_x[:160],
                                     "kode_asli": codes(jr["english"]),
                                     "kode_terjemahan": codes(id_x)})
        if glitch(jr["english"]) != glitch(id_x):
            n_code_bad += 1
            report["dialog"].append({"id": rid, "masalah": "Penanda glitch berubah",
                                     "english": jr["english"][:160],
                                     "terjemahan": id_x[:160]})
        if (jr["english"] or "").count("\n") != (id_x or "").count("\n"):
            n_line_bad += 1
            report["dialog"].append({"id": rid, "masalah": "Jumlah baris berubah",
                                     "english": jr["english"][:160],
                                     "terjemahan": id_x[:160],
                                     "baris_asli": (jr["english"] or "").count("\n") + 1,
                                     "baris_terjemahan": (id_x or "").count("\n") + 1})
        if jr["type"] == "Pilihan" and "\n" in (id_x or ""):
            report["dialog"].append({"id": rid, "masalah": "Pilihan jadi multi-baris",
                                     "terjemahan": id_x[:160]})

    # --- Item & Sistem ---
    srows = {r["id"]: r for r in mapping["sysRows"]}
    xsys = {}
    for r in wb["Item & Sistem"].iter_rows(min_row=2, values_only=True):
        xsys[r[0]] = r
    missing_s = sorted(set(srows) - set(xsys))
    extra_s = sorted(set(xsys) - set(srows))
    n_sys_code = n_sys_line = n_sys_en = n_sys_empty = 0
    for sid in sorted(srows):
        sr = srows[sid]
        xr = xsys.get(sid)
        if xr is None:
            continue
        en_x, id_x = xr[3], xr[4]
        if en_x != sr["english"]:
            n_sys_en += 1
            report["sys"].append({"id": sid, "masalah": "Inggris berubah",
                                  "json": sr["english"][:120], "xlsx": (en_x or "")[:120]})
        if id_x in (None, ""):
            n_sys_empty += 1
            if (sr["english"] or "") != "":
                report["sys"].append({"id": sid, "masalah": "Terjemahan kosong",
                                      "english": sr["english"][:120]})
            continue
        if codes(sr["english"]) != codes(id_x):
            n_sys_code += 1
            report["sys"].append({"id": sid, "masalah": "Kode escape berubah",
                                  "english": sr["english"][:160],
                                  "terjemahan": id_x[:160],
                                  "kode_asli": codes(sr["english"]),
                                  "kode_terjemahan": codes(id_x)})
        if (sr["english"] or "").count("\n") != (id_x or "").count("\n"):
            n_sys_line += 1
            report["sys"].append({"id": sid, "masalah": "Jumlah baris berubah",
                                  "english": sr["english"][:160],
                                  "terjemahan": id_x[:160]})

    report["summary"] = {
        "dialog_total": len(jrows), "dialog_xlsx": len(xrows),
        "dialog_id_hilang": missing, "dialog_id_asing": extra,
        "dialog_inggris_berubah": n_en_bad, "dialog_kosong": n_empty,
        "dialog_kode_berubah": n_code_bad, "dialog_baris_berubah": n_line_bad,
        "sys_total": len(srows), "sys_xlsx": len(xsys),
        "sys_id_hilang": missing_s, "sys_id_asing": extra_s,
        "sys_inggris_berubah": n_sys_en, "sys_kosong_nonempty": n_sys_empty,
        "sys_kode_berubah": n_sys_code, "sys_baris_berubah": n_sys_line,
    }
    print(json.dumps(report["summary"], indent=1, ensure_ascii=False))
    print("---PELANGGARAN DIALOG---", len(report["dialog"]))
    for v in report["dialog"][:40]:
        print(json.dumps(v, ensure_ascii=False))
    print("---PELANGGARAN SYS---", len(report["sys"]))
    for v in report["sys"][:40]:
        print(json.dumps(v, ensure_ascii=False))
    json.dump(report, open("/home/hatch/workspace/black-souls-ii/translation-validation.json", "w"),
              ensure_ascii=False, indent=1)
    print("Laporan lengkap: ~/workspace/black-souls-ii/translation-validation.json")


if __name__ == "__main__":
    main()
