#!/usr/bin/env python3
"""Patch biner file .rvdata2 (Ruby Marshal 4.8) TANPA re-serialisasi.

Prinsip: Marshal memakai '@'-link berbasis INDEKS OBJEK, bukan offset byte,
jadi mengganti isi sebuah string + memperbaiki prefix panjangnya TIDAK
merusak objek lain (stream bergeser, tapi tidak ada yang menunjuk ke offset).
Setiap string diganti dengan cara splice pada span-nya:
  [len_field | content]  ->  [encode_long(len_baru) | content_baru]
Prefix panjang Marshal ("long"): 0 -> 0x00; 1..122 -> satu byte (n+5);
>=123 -> byte k (1..4) + n little-endian k byte.

SpanMarshal: turunan parser rgss3a_extract.Marshal yang mencatat span
setiap objek string (key = id(bytes) -> (len_off, len_w, content_off, n)).
Karena parser mengembalikan OBJEK BYTES YANG SAMA yang ia simpan di
objects[] (dan '@'-link mengembalikan objek yang sama), id() adalah kunci
yang tepat — tidak perlu mengandalkan urutan traversal.

light_norm: seperti bs2data.norm tapi string tetap bytes (bukan str),
supaya identitas objek (dan span-nya) terjaga; simbol jadi str (tidak
punya span, diabaikan traversal).
"""
import sys

sys.path.insert(0, '/home/hatch/workspace/black-souls-ii')
from rgss3a_extract import Marshal


def encode_long(n):
    """Kebalikan Marshal.read_long untuk n >= 0."""
    if n == 0:
        return b'\x00'
    if 1 <= n <= 122:
        return bytes([n + 5])
    k = (n.bit_length() + 7) // 8
    assert 1 <= k <= 4, n
    return bytes([k]) + n.to_bytes(k, 'little')


class SpanMarshal(Marshal):
    def __init__(self, data):
        super().__init__(data)
        # id(bytes_obj) -> (len_field_off, len_field_width, content_off, n)
        self.spans = {}

    def parse(self):
        # Intip byte tipe tanpa mengonsumsi: hanya cabang string ('"') dan
        # user-marshal ('u') yang perlu mencatat span (cabang lain
        # didelegasikan ke induk).
        if self.p < len(self.d) and chr(self.d[self.p]) == '"':
            self.byte()  # konsumsi '"'
            len_off = self.p
            n = self.read_long()
            len_w = self.p - len_off
            content_off = self.p
            s = self.d[self.p:self.p + n]
            self.p += n
            self.objects.append(s)
            self.spans[id(s)] = (len_off, len_w, content_off, n)
            return s
        if self.p < len(self.d) and chr(self.d[self.p]) == 'u':
            self.byte()  # konsumsi 'u'
            cls = self.parse()
            len_off = self.p
            n = self.read_long()
            len_w = self.p - len_off
            content_off = self.p
            s = self.d[self.p:self.p + n]
            self.p += n
            self.objects.append(s)
            self.spans[id(s)] = (len_off, len_w, content_off, n)
            return ('user', cls, s)
        return super().parse()


def symkey(k):
    if isinstance(k, tuple) and len(k) == 2 and k[0] == 'sym':
        s = k[1]
        return s[1:] if s.startswith('@') else s
    return k


def light_norm(obj):
    """Normalisasi ringan: kunci simbol -> str, ('obj', cls, dict) -> dict
    dengan '__class__', ('user', cls, data) -> dict; string TETAP bytes."""
    if isinstance(obj, dict):
        return {symkey(k): light_norm(v) for k, v in obj.items()}
    if isinstance(obj, tuple) and len(obj) == 3 and obj[0] == 'obj':
        d = {'__class__': symkey(obj[1])}
        d.update(light_norm(obj[2]))
        return d
    if isinstance(obj, tuple) and len(obj) == 3 and obj[0] == 'user':
        return {'__userclass__': symkey(obj[1]), '__data__': obj[2]}
    if isinstance(obj, tuple) and len(obj) == 2 and obj[0] == 'sym':
        return obj[1]
    if isinstance(obj, list):
        return [light_norm(x) for x in obj]
    return obj


def splice_patch(data, replacements):
    """replacements: iterable (len_off, len_w, content_off, content_len, new_bytes).
    Kembalikan bytes baru. Gagal (assert) bila span tumpang-tindih / di luar file."""
    reps = sorted(replacements, key=lambda r: r[0])
    out = bytearray()
    pos = 0
    for len_off, len_w, content_off, content_len, new_bytes in reps:
        assert 0 <= len_off < content_off, (len_off, content_off)
        assert content_off + content_len <= len(data), (content_off, content_len)
        assert len_off >= pos, 'span tumpang-tindih / tidak urut'
        out += data[pos:len_off]
        out += encode_long(len(new_bytes))
        out += new_bytes
        pos = content_off + content_len
    out += data[pos:]
    return bytes(out)
