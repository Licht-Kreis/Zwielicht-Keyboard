#!/usr/bin/env python3
"""Bounded Hunspell candidate expansion, verified by libhunspell 1.7.
Run from any directory; requires Python 3 and libhunspell (Linux/WSL).
Not an exhaustive Hunspell morphology or compound enumerator.
"""
import ctypes as C
import ctypes.util
import re
import unicodedata as U
from collections import defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory
from build_extended_lexicon import compile_lexicon

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / 'tools/dictionaries/sources'
OUT = ROOT / 'app/src/main/assets/dictionaries'

def expand(name, lib):
    aff, dic = SRC / (name+'.aff'), SRC / (name+'.dic')
    enc = 'iso8859-1' if name.startswith('de_') else 'utf-8-sig'
    codec = 'iso8859-1' if name.startswith('de_') else 'utf-8'
    rules = defaultdict(list)
    cross = set()
    for line in aff.read_text(encoding=enc).splitlines():
        p = line.split()
        if not p or p[0] not in ('PFX','SFX'): continue
        if len(p)==4 and p[2] in ('Y','N'):
            if p[2]=='Y': cross.add((p[0],p[1]))
        elif len(p)>=5:
            kind, flag, strip, add, cond = p[:5]
            add, _, cont = add.partition('/')
            pattern = re.compile(('^'+cond) if kind=='PFX' else (cond+'$'))
            rules[flag].append((kind,flag,'' if strip=='0' else strip,'' if add=='0' else add,pattern,cont))
    h = lib.Hunspell_create(str(aff).encode(),str(dic).encode())
    if not h: raise RuntimeError(name)
    seen = set(); accepted = set()
    def check(w):
        if w in seen: return
        seen.add(w)
        if not w or not all(c.isalpha() or U.category(c).startswith('M') or c in "'-’" for c in w): return
        normalized = U.normalize('NFC',w.lower())
        if len(normalized.encode('utf-16-be'))>80: return
        try: raw=w.encode(codec)
        except UnicodeEncodeError: return
        if lib.Hunspell_spell(h,raw): accepted.add(normalized)
    def apply(w, flags, depth, prior=None, original=''):
        if depth==0: return
        for flag in set(flags):
            for kind,f,strip,add,pattern,cont in rules.get(flag,()):
                if prior and kind==prior[0] and flag in original and flag not in prior[2]: continue
                if not pattern.search(w): continue
                if kind=='PFX':
                    if not w.startswith(strip): continue
                    v=add+w[len(strip):]
                else:
                    if not w.endswith(strip): continue
                    v=(w[:-len(strip)] if strip else w)+add
                check(v)
                nxt=cont
                if (kind,f) in cross and prior is None:
                    nxt += ''.join(x for x in original if any(r[0]!=kind and (r[0],x) in cross for r in rules.get(x,())))
                if nxt: apply(v,nxt,depth-1,(kind,f,cont),original)
    try:
        for line in dic.read_text(encoding=enc).splitlines()[1:]:
            if not line.strip(): continue
            token=line.split()[0]
            w,_,flags=token.partition('/')
            check(w)
            apply(w,flags,3,original=flags)
    finally: lib.Hunspell_destroy(h)
    print(name, len(accepted), 'accepted',len(seen),'candidates',flush=True)
    return accepted

def main():
    path=ctypes.util.find_library('hunspell-1.7') or ctypes.util.find_library('hunspell')
    if not path: raise SystemExit('Install libhunspell 1.7 first')
    lib=C.CDLL(path)
    lib.Hunspell_create.argtypes=[C.c_char_p,C.c_char_p]; lib.Hunspell_create.restype=C.c_void_p
    lib.Hunspell_spell.argtypes=[C.c_void_p,C.c_char_p]; lib.Hunspell_spell.restype=C.c_int
    lib.Hunspell_destroy.argtypes=[C.c_void_p]; lib.Hunspell_destroy.restype=None
    for lang,names in [('en',['en_US','en_GB']),('es',['es_ES','es_MX']),('de',['de_DE_frami'])]:
        words=set()
        for name in names: words.update(expand(name,lib))
        with TemporaryDirectory() as tmp:
            p=Path(tmp)/'words.txt'; p.write_text('\n'.join(sorted(words))+'\n',encoding='utf-8')
            compile_lexicon(p,OUT/(lang+'.zlex'))
if __name__=='__main__': main()
