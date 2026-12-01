# tools/translation

Scripts that build the installable Indonesian translation pack (`data-id.zip`)
from the private translation spreadsheet (Coffin dialogue format, `.xlsx` —
**not in this repo**), and verify it.

- `install-translation.py` — applies the spreadsheet to a staging copy of
  `Data/`, writes `data-id.zip` + `data-id-version.txt`.
- `marshal_patch.py` + `bs2data.py` — binary Ruby Marshal 4.8 patcher
  (replaces strings, fixes length prefixes, keeps `@`-links aligned).
- `rgss3a_pack.py` — RGSSAD v3 writer (repacks `Game.rgss3a` with the
  patched `Data/` entries; untouched entries copied encrypted, verbatim).
- `validate-translation.py` — checks coverage (dialogue 12,413 rows,
  Item & System 4,581/4,585) and that codes (`\c[n]`, `\V[n]`) survive.
- `Rgss3aPacker.java` / `Rgss3aPackerTest.java` — the Java port of the
  RGSSAD v3 writer that runs on the phone (in the app); the test verifies
  it produces a byte-identical archive to the Python reference.

The pack itself (`data-id.zip`) is a derivative of the game's Data files
and is **never committed** — builders regenerate it from their own copy
of the spreadsheet. See the main README, section "Language".
