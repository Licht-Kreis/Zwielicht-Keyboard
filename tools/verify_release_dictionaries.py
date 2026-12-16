#!/usr/bin/env python3
"""Validate checked-in dictionary assets and, optionally, the actual packaged APK.

The stage-3 assets and input snapshots are pinned, not regenerated at release
time. Japanese is built separately: validate its format and compare its
packaged bytes against the freshly generated file, not against a moving hash.
Python standard library only.
"""
import argparse
import hashlib
import json
import os
import struct
import sys
import tempfile
import unicodedata
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = "tools/dictionaries"
ASSETS = "app/src/main/assets/"
MANIFEST = f"{DATA}/ASSET_MANIFEST.json"
LEXICONS = {f"{ASSETS}dictionaries/{language}.zlex" for language in ("en", "es", "de")}
DE = f"{ASSETS}dictionaries/de.zlex"
GRAMMAR = f"{ASSETS}dictionaries/de.zgram"
JAPANESE = f"{ASSETS}ja/core.mwj"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def signature(stream):
    digest = hashlib.sha256()
    size = 0
    for block in iter(lambda: stream.read(1024 * 1024), b""):
        digest.update(block)
        size += len(block)
    return {"bytes": size, "sha256": digest.hexdigest()}


def file_signature(path):
    with path.open("rb") as stream:
        return signature(stream)


def check_signature(actual, expected, name):
    require(actual["bytes"] == expected["bytes"], f"{name}: unexpected byte length")
    require(actual["sha256"] == expected["sha256"], f"{name}: SHA-256 mismatch")


def validate_lexicon(data):
    require(len(data) >= 12, "Truncated ZLX1 header")
    magic, count, length = struct.unpack_from(">4sII", data)
    require(magic == b"ZLX1" and 0 < count <= 2_000_000 and 0 < length <= 64_000_000,
            "Invalid ZLX1 header")
    base = 12 + 4 * (count + 1)
    require(base + length == len(data), "ZLX1 length mismatch")
    start = struct.unpack_from(">I", data, 12)[0]
    require(start == 0, "ZLX1 first offset must be zero")
    previous = b""
    for i in range(count):
        end = struct.unpack_from(">I", data, 16 + 4 * i)[0]
        require(start < end <= length and end - start <= 160, "Invalid ZLX1 offset")
        word = data[base + start:base + end].decode("utf-8")
        order = word.encode("utf-16-be")
        require(previous < order and len(order) <= 80, "Unsorted or oversized ZLX1 entry")
        require(word == unicodedata.normalize("NFC", word.lower()), "Invalid ZLX1 normalization")
        require(all(c.isalpha() or unicodedata.category(c).startswith("M") or c in "'-’" for c in word),
                "Invalid ZLX1 word characters")
        previous, start = order, end
    require(start == length, "ZLX1 last offset must equal payload size")
    return count


def validate_grammar(data, lexicon_sha, count):
    require(len(data) >= 40 + count + 8 and data[:4] == b"ZDG1", "Invalid ZDG1 header")
    require(data[4:36].hex() == lexicon_sha, "German grammar belongs to a different lexicon")
    require(struct.unpack_from(">I", data, 36)[0] == count, "German grammar entry count mismatch")
    flags = data[40:40 + count]
    require(all(flag in (0, 1, 2, 3, 4, 6) for flag in flags), "Invalid German grammar flags")
    pos = 40 + count
    totals = []
    for maximum in (20_000, 10_000):
        require(pos + 4 <= len(data), "Truncated German grammar table")
        n = struct.unpack_from(">I", data, pos)[0]
        require(n <= maximum, "Oversized German grammar table")
        pos += 4
        previous = b""
        for _ in range(n):
            require(pos + 2 <= len(data), "Truncated German grammar label length")
            length = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            require(0 < length <= 160 and pos + length <= len(data), "Invalid German grammar label")
            word = data[pos:pos + length].decode("utf-8")
            pos += length
            order = word.encode("utf-16-be")
            require(previous < order and word.isalpha() and word == word.lower(), "Invalid German grammar table entry")
            previous = order
        totals.append(n)
    require(pos == len(data), "Trailing German grammar bytes")
    return totals


def validate_japanese(path):
    size = path.stat().st_size
    with path.open("rb") as stream:
        header = stream.read(256)
    require(len(header) == 256, "Truncated MWJ1 header")
    magic, version, keys, entries, surfaces, ids, key_block, blocks, surf_block = struct.unpack_from("<4s8I", header)
    require(magic == b"MWJ1" and version == 1 and 0 < keys <= entries
            and entries >= 100_000 and 0 < surfaces <= entries and ids > 0
            and key_block > 0 and surf_block > 0, "Invalid or incomplete MWJ1 core dictionary")
    require(blocks == (keys + key_block - 1) // key_block, "MWJ1 key block count mismatch")
    lengths = (keys, keys, 4 * blocks, 4 * blocks, None, 3 * entries, 2 * entries,
               2 * entries, 2 * entries, surfaces, 4 * ((surfaces + surf_block - 1) // surf_block),
               None, ids, 2 * ids * ids)
    end = 256
    for i, expected in enumerate(lengths):
        offset, length = struct.unpack_from("<II", header, 64 + 8 * i)
        require(offset == end and length > 0 and offset + length <= size,
                f"Invalid MWJ1 section {i}")
        if expected is not None:
            require(length == expected, f"MWJ1 section {i} length mismatch")
        end = (offset + length + 3) & ~3
    require(end == size, "Truncated or trailing MWJ1 data")
    return entries


def verify_checkout(root, require_japanese=False):
    manifest = json.loads((root / MANIFEST).read_text(encoding="utf-8"))
    require(manifest["schema"] == 1, "Unsupported dictionary manifest")
    require(set(manifest["assets"]) == LEXICONS | {GRAMMAR}, "Incomplete extended asset manifest")
    source_names = {f"{DATA}/sources/{lang}.{ext}" for lang in
                    ("en_US", "en_GB", "es_ES", "es_MX", "de_DE_frami") for ext in ("aff", "dic")}
    require(set(manifest["sources"]) == source_names, "Incomplete dictionary source manifest")
    for name, expected in manifest["sources"].items():
        check_signature(file_signature(root / name), expected, name)
    legacy = {}
    for line in (root / DATA / "SHA256SUMS").read_text(encoding="ascii").splitlines():
        digest, name = line.split()
        require(name not in legacy, f"Duplicate dictionary source: {name}")
        legacy[name] = digest
    require(legacy == {Path(name).name: info["sha256"] for name, info in manifest["sources"].items()},
            "Source checksums and asset manifest disagree")
    notice_dir = root / ASSETS / "dictionary_notices"
    notice_names = {f"{ASSETS}dictionary_notices/{p.name}" for p in (root / DATA / "licenses").iterdir() if p.is_file()}
    notice_names.add(f"{ASSETS}dictionary_notices/README.txt")
    require(set(manifest["notices"]) == notice_names, "Incomplete bundled notices manifest")
    require({f"{ASSETS}dictionary_notices/{p.name}" for p in notice_dir.iterdir() if p.is_file()} == notice_names,
            "Unexpected or missing bundled notices")
    for name, expected in manifest["notices"].items():
        check_signature(file_signature(root / name), expected, name)
        if Path(name).name != "README.txt":
            check_signature(file_signature(root / DATA / "licenses" / Path(name).name), expected, name)
    for name, expected in manifest["assets"].items():
        check_signature(file_signature(root / name), expected, name)
    for name in sorted(LEXICONS):
        count = validate_lexicon((root / name).read_bytes())
        require(count == manifest["assets"][name]["entries"], f"{name}: entry count mismatch")
        print(f"{Path(name).name}: {count:,} entries verified")
    de = manifest["assets"][DE]
    stems, forbidden = validate_grammar((root / GRAMMAR).read_bytes(), de["sha256"], de["entries"])
    print(f"de.zgram: matching German lexicon, {stems:,} stems, {forbidden:,} blocked compound forms")
    expected = {**manifest["assets"], **manifest["notices"]}
    if require_japanese or (root / JAPANESE).exists():
        entries = validate_japanese(root / JAPANESE)
        expected[JAPANESE] = file_signature(root / JAPANESE)
        print(f"core.mwj: {entries:,} entries; MWJ1 structure verified")
    else:
        print("Japanese core not built (allowed for debug CI only)")
    return expected


def verify_apk(apk, expected):
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        for name, info in expected.items():
            # APK paths are relative to app/src/main, not the repository root.
            asset = name.removeprefix("app/src/main/")
            require(names.count(asset) == 1, f"{apk.name}: missing or duplicated {asset}")
            require(archive.getinfo(asset).file_size == info["bytes"], f"{asset}: unexpected APK byte length")
            with archive.open(asset) as stream:
                check_signature(signature(stream), info, asset)
    print(f"{apk.name}: all {len(expected)} expected dictionary/notice files match the checkout")


def source_archive(root, output):
    names = [MANIFEST, f"{DATA}/SHA256SUMS", f"{DATA}/README.md", f"{DATA}/GERMAN_GRAMMAR.md",
             f"{DATA}/RELEASE_CHECKLIST.md", f"{DATA}/.gitattributes",
             "tools/build_full_dictionaries.py", "tools/build_extended_lexicon.py",
             "tools/build_german_grammar.py", "tools/verify_release_dictionaries.py",
             "tools/test_verify_release_dictionaries.py", "app/src/main/.gitattributes",
             "THIRD_PARTY_NOTICES.md", "LICENSE"]
    names.extend(p.relative_to(root).as_posix() for p in (root / ASSETS / "dictionary_notices").iterdir() if p.is_file())
    for folder in ("sources", "licenses"):
        names.extend(p.relative_to(root).as_posix() for p in (root / DATA / folder).iterdir() if p.is_file())
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=output.parent, delete=False) as temp:
        temporary = Path(temp.name)
    try:
        with zipfile.ZipFile(temporary, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for name in sorted(names):
                entry = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_DEFLATED
                entry.external_attr = 0o100644 << 16
                archive.writestr(entry, (root / name).read_bytes())
        os.replace(temporary, output)
    finally:
        temporary.unlink(missing_ok=True)
    print(f"Source archive created: {output}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, help="APK to check after packaging")
    parser.add_argument("--require-japanese", action="store_true", help="Require the generated full Japanese dictionary")
    parser.add_argument("--source-archive", type=Path, help="Create the extended dictionary source ZIP")
    args = parser.parse_args()
    try:
        expected = verify_checkout(ROOT, args.require_japanese)
        if args.apk is not None:
            verify_apk(args.apk, expected)
        if args.source_archive is not None:
            source_archive(ROOT, args.source_archive)
    except (OSError, ValueError, KeyError, TypeError, struct.error, zipfile.BadZipFile) as error:
        print(f"Dictionary verification failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
