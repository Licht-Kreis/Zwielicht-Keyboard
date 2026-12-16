# German grammar metadata (Stage 3.5)

`app/src/main/assets/dictionaries/de.zgram` is tied to the exact bytes of the
Stage 3 German `de.zlex` asset (SHA-256 is embedded in the header). It is
generated from the existing frami German Hunspell sources, not from a new corpus.

## Regeneration

With Python 3 and libhunspell 1.7 installed (e.g. on Linux/WSL), run from the
repository root:

    python3 tools/build_german_grammar.py

The generator expects the Stage 3 `de.zlex` and the original
`tools/dictionaries/sources/de_DE_frami.aff` and `.dic`.
Regenerate this companion asset whenever the German lexicon is rebuilt.
Neither Hunspell nor Python is required on the Android device.

## Scope

- Title-only words: verify titlecase and lowercase separately against Hunspell.
  Only title-only entries qualify for automatic case-only correction.
- Ambiguous case forms: lowercase is valid, with explicit uppercase source or
  compound-ending evidence. Offer the alternate spelling, never auto-apply it.
- Compounds: use only paired frami begin/middle stems (including linking forms)
  and verified end forms, with explicit forbidden-word exclusions. Recognition
  is bounded to 2–3 constituents, each 3–40 letters, up to 48 letters overall.
  A newly recognized compound is preserved and can be manually capitalized.
  This is not the complete Hunspell compound algorithm or a syntax parser.
- The grammar layer is loaded only for the built-in German dictionary; imported
  dictionaries retain their overriding behavior. A missing/mismatched grammar
  asset disables this layer without discarding the ordinary dictionary.
- The grammar layer does not change frequency counts or generate new compound
  completions. Swipe decoding, phrase generation, and other languages retain
  their existing algorithms.

## Origin

Data derived from `de_DE_frami` (igerman98/frami; Björn Jacke and
contributors; source affix header specifies GPLv2/GPLv3).
Retain the original Stage 3 German sources, their notices and applicable
license texts, and this regeneration script when distributing the asset.
Review the repository's complete third-party notices before publishing.
