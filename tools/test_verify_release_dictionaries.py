"""Small adversarial fixtures; independent of Android SDK and large assets."""
import hashlib
import io
import struct
import tempfile
import unittest
import warnings
import zipfile
from pathlib import Path

from verify_release_dictionaries import (
    ASSETS, check_signature, signature, validate_grammar, validate_japanese,
    validate_lexicon, verify_apk,
)


def lexicon(words):
    payload = b""
    offsets = [0]
    for word in words:
        payload += word.encode("utf-8")
        offsets.append(len(payload))
    return (struct.pack(">4sII", b"ZLX1", len(words), len(payload))
            + struct.pack(f">{len(offsets)}I", *offsets) + payload)


class DictionaryVerifierTest(unittest.TestCase):
    def test_valid_lexicon(self):
        self.assertEqual(3, validate_lexicon(lexicon(["able", "café", "zebra"])))

    def test_invalid_lexicon(self):
        for words in (["b", "a"], ["x", "x"], ["a!"], ["ABC"], ["a" * 41]):
            with self.subTest(words=words), self.assertRaises(ValueError):
                validate_lexicon(lexicon(words))
        with self.assertRaises(ValueError):
            validate_lexicon(lexicon(["abc"])[:-1])

    def test_grammar_binds_to_exact_lexicon(self):
        digest = hashlib.sha256(lexicon(["haus"])).digest()
        valid = b"ZDG1" + digest + struct.pack(">I", 1) + b"\x03" + struct.pack(">II", 0, 0)
        self.assertEqual([0, 0], validate_grammar(valid, digest.hex(), 1))
        for malformed in (valid[:-1], valid + b"x", valid[:40] + b"\x05" + valid[41:]):
            with self.subTest(malformed=malformed), self.assertRaises(ValueError):
                validate_grammar(malformed, digest.hex(), 1)
        with self.assertRaises(ValueError):
            validate_grammar(valid, "00" * 32, 1)

    def test_rejects_noncore_japanese_data(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "core.mwj"
            path.write_bytes(b"MWJ1" + bytes(252))
            with self.assertRaises(ValueError):
                validate_japanese(path)

    def test_same_length_corruption_is_rejected(self):
        original = signature(io.BytesIO(b"abc"))
        with self.assertRaises(ValueError):
            check_signature(signature(io.BytesIO(b"abd")), original, "fixture")

    def test_packaging_requires_exactly_one_unchanged_entry(self):
        path = f"{ASSETS}dictionaries/en.zlex"
        name = "assets/dictionaries/en.zlex"
        expected = {path: signature(io.BytesIO(b"abc"))}
        with tempfile.TemporaryDirectory() as temporary:
            apk = Path(temporary) / "fixture.apk"

            def write(entries):
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    with zipfile.ZipFile(apk, "w") as archive:
                        for key, value in entries:
                            archive.writestr(key, value)

            write([(name, b"abc")])
            verify_apk(apk, expected)
            for entries in ([], [(name, b"abd")], [(name, b"ab")],
                            [(name, b"abc"), (name, b"abc")]):
                with self.subTest(entries=entries):
                    write(entries)
                    with self.assertRaises(ValueError):
                        verify_apk(apk, expected)


if __name__ == "__main__":
    unittest.main()
