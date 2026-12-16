#!/usr/bin/env python3
"""Compile a vetted, expanded one-word-per-line UTF-8 list into ZLX1.
Does not expand Hunspell affixes or fetch sources; those belong to stage 3.
"""
import argparse
import struct
import unicodedata
from pathlib import Path


def compile_lexicon(source: Path, output: Path):
    words = set()
    for raw in source.read_text(encoding='utf-8-sig').splitlines():
        word = unicodedata.normalize('NFC', raw.strip().lower())
        if not word or word.startswith('#'):
            continue
        if len(word.encode('utf-16-be')) > 80 or not all(c.isalpha() or unicodedata.category(c).startswith('M') or c in "'-’" for c in word):
            raise ValueError(f'Invalid lexical entry: {raw!r}')
        words.add(word)
    # Kotlin String.compareTo compares UTF-16 code units.
    entries = [w.encode('utf-8') for w in sorted(words, key=lambda w: w.encode('utf-16-be'))]
    offsets = [0]
    for entry in entries:
        offsets.append(offsets[-1] + len(entry))
    if len(entries) > 2_000_000 or offsets[-1] > 64_000_000:
        raise ValueError('Lexicon exceeds runtime bounds')
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(struct.pack('>4sII', b'ZLX1', len(entries), offsets[-1]) + struct.pack(f'>{len(offsets)}I', *offsets) + b''.join(entries))
    print(f'{len(entries):,} entries; {output.stat().st_size:,} bytes')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    compile_lexicon(args.source, args.output)
