#!/usr/bin/env python3
"""Build ZDG1 from the stage-3 German ZLX1 and the original frami Hunspell sources.

Requires Python 3 and libhunspell 1.7 (Linux/WSL). No network fetches.
ZDG1 is bound to the exact de.zlex bytes by SHA-256. Keep both assets together.
This is a conservative subset of Hunspell compound rules, not a Hunspell runtime.
The grammar data are derived from de_DE_frami (igerman98, Björn Jacke and
contributors, GPLv2/GPLv3); distribute the original sources, notices and
applicable license materials alongside the generated data.
"""
import ctypes as C
import ctypes.util
import hashlib
import re
import struct
import unicodedata as U
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "tools/dictionaries/sources"
ASSETS = ROOT / "app/src/main/assets/dictionaries"
AFF = SRC / "de_DE_frami.aff"
DIC = SRC / "de_DE_frami.dic"
LEX = ASSETS / "de.zlex"
OUT = ASSETS / "de.zgram"
TITLE, END, ALTERNATE = 1, 2, 4
MIN_PART, MAX_PART = 3, 40


def normal(word):
    return U.normalize("NFC", word.lower())


def letters(word):
    return MIN_PART <= len(word) <= MAX_PART and word.isalpha()


def title(word):
    return word[:1].upper() + word[1:]


def source_parts():
    """Use the actual frami roles (j = start, k/e = middle, z = end).
    j and k occur on paired upper/lower stems, including linking forms.
    Endings may carry one ordinary suffix; exclude special/compound-only
    suffix continuations and verify the title form against Hunspell below.
    """
    aff = AFF.read_text(encoding="iso8859-1")
    for directive in ("COMPOUNDBEGIN x", "COMPOUNDMIDDLE y", "COMPOUNDEND z",
                      "FORBIDDENWORD d", "ONLYINCOMPOUND o", "NEEDAFFIX h"):
        if directive not in aff.splitlines():
            raise ValueError(f"Unexpected frami rules: {directive}")
    rules = defaultdict(list)
    for line in aff.splitlines():
        p = line.split()
        if len(p) >= 5 and p[0] == "SFX":
            _, flag, strip, add, condition = p[:5]
            if "/" in add or flag in "jeg":  # special compound/continuation rules
                continue
            rules[flag].append(("" if strip == "0" else strip,
                                "" if add == "0" else add,
                                re.compile(condition + "$")))
    starts, middles, ends, forbidden, upper_roots = set(), set(), set(), set(), set()
    for line in DIC.read_text(encoding="iso8859-1").splitlines()[1:]:
        if not line.strip():
            continue
        raw, _, flags = line.split()[0].partition("/")
        w = normal(raw)
        if "d" in flags:
            if w.isalpha():
                forbidden.add(w)
            continue
        if raw == title(w) and raw != w and w.isalpha():
            upper_roots.add(w)
        if not letters(w) or "w" in flags:
            continue
        if raw == title(w) and "j" in flags:
            starts.add(w)
        if raw == w and "k" in flags and "e" in flags:
            middles.add(w)
        if raw != w or "z" not in flags or "h" in flags:
            continue
        ends.add(w)
        for flag in set(flags):
            for strip, add, pattern in rules.get(flag, ()):
                if pattern.search(w) and w.endswith(strip):
                    v = (w[:-len(strip)] if strip else w) + add
                    if letters(v):
                        ends.add(v)
    return (starts & middles) - forbidden, ends - forbidden, forbidden, upper_roots - forbidden


def lexicon():
    data = LEX.read_bytes()
    magic, count, length = struct.unpack_from(">4sII", data)
    if magic != b"ZLX1" or not 0 < count <= 2_000_000:
        raise ValueError("Unexpected de.zlex format")
    offsets = struct.unpack_from(f">{count + 1}I", data, 12)
    base = 12 + 4 * (count + 1)
    if offsets[0] != 0 or offsets[-1] != length or base + length != len(data):
        raise ValueError("Invalid de.zlex offsets")
    return data, count, (data[base + offsets[i]:base + offsets[i + 1]].decode("utf-8")
                         for i in range(count))


def spellchecker():
    path = ctypes.util.find_library("hunspell-1.7") or ctypes.util.find_library("hunspell")
    if not path:
        raise SystemExit("Install libhunspell 1.7 first")
    lib = C.CDLL(path)
    lib.Hunspell_create.argtypes = [C.c_char_p, C.c_char_p]
    lib.Hunspell_create.restype = C.c_void_p
    lib.Hunspell_spell.argtypes = [C.c_void_p, C.c_char_p]
    lib.Hunspell_spell.restype = C.c_int
    lib.Hunspell_destroy.argtypes = [C.c_void_p]
    lib.Hunspell_destroy.restype = None
    handle = lib.Hunspell_create(str(AFF).encode(), str(DIC).encode())
    if not handle:
        raise RuntimeError("Could not open German Hunspell dictionary")

    def spell(word):
        try:
            return bool(lib.Hunspell_spell(handle, word.encode("iso8859-1")))
        except UnicodeEncodeError:
            return False
    return spell, lambda: lib.Hunspell_destroy(handle)


def write_words(out, words):
    sorted_words = sorted(words, key=lambda w: w.encode("utf-16-be"))
    out.write(struct.pack(">I", len(sorted_words)))
    for w in sorted_words:
        encoded = w.encode("utf-8")
        out.write(struct.pack(">H", len(encoded)))
        out.write(encoded)


def main():
    fragments, endings, forbidden, upper_roots = source_parts()
    data, count, words = lexicon()
    print(f"Prepared {len(fragments):,} begin/middle stems and {len(endings):,} possible endings", flush=True)
    flags = bytearray(count)
    spell, close = spellchecker()
    try:
        for i, w in enumerate(words):
            if i % 100000 == 0:
                print(f"Checking spelling case: {i:,}/{count:,}", flush=True)
            # Capitalize only plain alphabetic tokens with a standard titlecase spelling.
            if not w.isalpha() or len(w) < 2 or w in forbidden or w[0].upper() == w[0] or len(w[0].upper()) != 1:
                continue
            if not spell(title(w)):
                continue
            if not spell(w):
                flags[i] |= TITLE
            elif w in upper_roots or w in endings:
                # Lowercase is valid too; explicit uppercase source/compound-noun
                # evidence permits a manual case alternative, never an automatic fix.
                flags[i] |= ALTERNATE
            if w in endings:
                flags[i] |= END
    finally:
        close()
    with OUT.open("wb") as out:
        out.write(b"ZDG1")
        out.write(hashlib.sha256(data).digest())
        out.write(struct.pack(">I", count))
        out.write(flags)
        write_words(out, fragments)
        write_words(out, forbidden)
    print(f"Title-only: {sum(bool(f & TITLE) for f in flags):,}; ambiguous capital forms: {sum(bool(f & ALTERNATE) for f in flags):,}; compound endings: {sum(bool(f & END) for f in flags):,}; forbidden: {len(forbidden):,}; {OUT.stat().st_size:,} bytes", flush=True)


if __name__ == "__main__":
    main()
