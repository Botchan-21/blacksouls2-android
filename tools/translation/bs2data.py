#!/usr/bin/env python3
"""Helper bersama untuk data RPG Maker VX Ace Black Souls II:
load .rvdata2 (Ruby Marshal 4.8) -> struktur Python biasa.
Dipakai extract-sample.py dan build-dialogue-xlsx.py."""
import sys, os
sys.path.insert(0, '/home/hatch/workspace/black-souls-ii')
from rgss3a_extract import Marshal

DATA_DIR = '/home/hatch/workspace/black-souls-ii/staging/data'

def symkey(k):
    if isinstance(k, tuple) and len(k) == 2 and k[0] == 'sym':
        s = k[1]
        # Nama instance variable Ruby diawali '@' (@events, @list, @code) —
        # buang prefix itu supaya jadi 'events', 'list', 'code'.
        return s[1:] if s.startswith('@') else s
    return k

def norm(obj):
    if isinstance(obj, dict):
        return {symkey(k): norm(v) for k, v in obj.items()}
    if isinstance(obj, tuple) and len(obj) == 3 and obj[0] == 'obj':
        d = {'__class__': symkey(obj[1])}
        d.update(norm(obj[2]))
        return d
    if isinstance(obj, tuple) and len(obj) == 3 and obj[0] == 'user':
        return {'__userclass__': symkey(obj[1]), '__data__': obj[2]}
    if isinstance(obj, tuple) and len(obj) == 2 and obj[0] == 'sym':
        return obj[1]
    if isinstance(obj, list):
        return [norm(x) for x in obj]
    if isinstance(obj, bytes):
        return obj.decode('utf-8', 'replace')
    return obj

def load_rvdata2(path):
    with open(path, 'rb') as f:
        return norm(Marshal(f.read()).parse())

def load_data(name):
    return load_rvdata2(os.path.join(DATA_DIR, name))
