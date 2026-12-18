# Japanese on Zwielicht Keyboard

Add **日本語** in *Settings → Languages and dictionaries*. You type rōmaji on the QWERTY keys and it becomes kana as you type
(*konnichiha* → こんにちは, *kitte* → きって, *nn* → ん); a dictionary on the phone turns the kana into kanji. Nothing is sent anywhere.

## Typing

* The first suggestion converts the whole reading. Tap a first-phrase alternative to write just that phrase and continue with
  the remaining kana. Swipe the bar for additional choices. Keep *More suggestions* enabled to see all available forms.
* You can choose hiragana, katakana, the original rōmaji or full-width Latin text. For example, `arigatou` offers ありがとう,
  アリガトウ, arigatou and ａｒｉｇａｔｏｕ. These forms also work while the dictionary is loading.
* In a normal Japanese text field, type `2026` to choose 2026, ２０２６, 二〇二六 or 二千二十六. Space keeps the original
  digits. The grouped form is offered for 2–20 digits without a leading zero. Numeric and phone fields keep their normal input.
* **Reconversion** — Tap Backspace once within five seconds of accepting a whole conversion with Space or a tap to reopen
  the reading. For example, choose 漢字, tap Backspace to restore かんじ, then choose 感じ. A second Backspace removes a
  syllable. Reopening reverses the most recent learning increment for that choice. Script and number shortcuts do not train the dictionary.
  The keyboard keeps one temporary composition in memory, with a limit of 256 UTF-16 units for the displayed reading and result.
  This requires an editor that reports the cursor and supports composing regions. Moving the cursor, switching fields, typing more
  text or changing privacy mode cancels the shortcut. Partial phrases and unchanged text use ordinary Backspace behaviour.
* **Space** writes the first suggestion (no space after it: Japanese is written without them). **、** and **。** write it too, and then
  themselves. **Enter** writes the kana as they are, without a new line. **Backspace** takes back the last syllable.
* When personal learning is enabled, the keyboard remembers accepted conversions to improve their ranking. The backup includes this history.
  Use *Settings → Japanese conversion → Forget what I chose* or *Clear learned data* to erase it.
* Incognito, private apps, disabled personal learning and editors requesting no personalised learning all exclude remembered choices from
  ranking and prevent new choices from being saved. The main dictionary and enabled imports remain available. A phrase affected by these
  restrictions stays private through the end of its composition, including any remaining kana. Earlier history is preserved.
* If the candidates change during a tap, lift your finger and tap the intended candidate again.
* Swipe typing and automatic capitals are off on this layout.

## Context-aware learning

Try accepting 難しい, then type `kanji` and choose 漢字. In a separate example, accept 良い and choose 感じ for
the same reading. Repeating either sequence gives the spelling you used after that particular conversion a ranking
bonus. Without a matching predecessor, the usual dictionary and overall choice counts decide the order.

The keyboard remembers one preceding accepted conversion of up to 24 UTF-16 units. It checks the editor, insertion
point and adjacent text when you begin the next reading. Punctuation, a different field or an unverifiable cursor
breaks the link. Selecting a partial conversion also supplies context for the kana left in the same composition.
The phrase editor uses the preceding draft segment for alternatives and boundary adjustments. Confirming a draft
saves the final sentence as one choice. Previewing or cancelling it does not teach individual segments.

The local history keeps up to 5,000 reading and spelling pairs, with up to eight recent predecessors per pair.
Existing three-column history rows still work. New rows can have extra pairs of columns for preceding text and count.
Backspace reconversion reverses both count changes. Private typing and the existing history controls cover both.

## Expanded candidates

With *More suggestions* enabled, tap the downward chevron beside the suggestion strip while composing Japanese.
The keys give way to a vertically scrollable list. The strip keeps up to 12 choices. The panel starts with those
choices and requests more matches in the background, up to 48 total. Short readings fit more columns on wider screens.
Long conversions can occupy a full row and wrap. A reading with few matches may show the same choices in both places.

Tap a candidate to use it, or tap the upward chevron to return to the keys with the reading intact.
A first-phrase choice leaves the remaining kana ready for conversion. The same privacy and reconversion rules apply
in the strip and panel. Script and number choices work without a dictionary.

## Editing phrases (文節)

For example, type `kyouhaiitenkidesune` and open the expanded candidates. Tap **文節** to edit
**今日はいい天気ですね** before sending any conversion to the app. The editor uses the current
dictionary and the same privacy rules as ordinary conversion.

1. Tap a phrase in the horizontal preview. The selected phrase uses the accent colour. Scroll sideways
   to reach later phrases. Its reading appears between the boundary controls.
2. Tap **−** or **+** to move the end of that phrase one syllable left or right. Combined kana such
   as きょ stay together. Shortening the final phrase splits it. Extending over the entire next
   phrase merges the two. The two changed spans are converted again. Other choices stay in place.
3. Tap a candidate to change the preview. You can return to earlier phrases and choose again.
4. Tap **確定** to commit the complete result once. **取消** or the Back key returns to the
   keyboard with the original reading. A rejected commit leaves the preview open for retry.

The button appears with *More suggestions* and Japanese conversion enabled, a ready dictionary and
at least two complete kana syllables. A final n can become ん in the preview. Finish any other
pending consonant first. Numbers keep their ordinary conversion panel. Intermediate choices are
never learned. The final sentence follows the normal learning limits and immediate Backspace rules.

## The dictionary

The conversion uses the method of Mozc and other dictionary-based input methods: every word of the dictionary that reads a part of what you
typed is a node of a lattice, each word and each pair of neighbouring parts of speech has a cost, and the cheapest path is the conversion
(the next cheapest give the other suggestions). The data is Mozc's open source dictionary and its connection costs, plus extra words (names,
places, newer words) that at least three of six public dictionaries agree on. The list of sources and their licences is in
[THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

**The dictionary file is not in the repository** (it is about 40 MB). Build it once:

```
tools/ja/fetch_and_build.sh        # downloads the sources (about 100 MB), writes app/src/main/assets/ja/core.mwj; needs python3, curl, bunzip2
```

`core.mwj` is ignored by git. Build the app after that and it is inside the APK (about 13 MB of it, once zipped). The first time Japanese is
used the file is unpacked to the app's storage and read in place (memory mapped), which takes a moment; until then the bar offers kana only.
Without the file the keyboard still types Japanese as kana; the dictionary can also be imported on the phone (below) instead of bundled.

### Choosing and adding dictionaries

*Settings → Japanese conversion* shows the main dictionary and lets you add more, each with its own switch:

| You add | It is |
|---|---|
| a **SKK dictionary** (`SKK-JISYO.L` and the like) | read as text; words without okurigana are used |
| a **Mozc or Google Japanese Input user dictionary** (`よみ ⇥ 単語 ⇥ 品詞 ⇥ コメント`) | read as text; a list of up to 5000 words is taken as your own and its words win over the usual ones; "抑制単語" entries are left out |
| a **Mozc dictionary file** (`よみ ⇥ 左id ⇥ 右id ⇥ コスト ⇥ 単語`, also the `mozcdic-ut-*` files) | read as text, costs and ids kept |
| a **pack** made by `build_dictionary.py --pack` | used in place, not loaded into memory: this is how to add big dictionaries |
| a **whole dictionary** made by `build_dictionary.py` | replaces the main one (*Use the dictionary of the app again* undoes it) |

Everything you add is kept in your backup. A format is recognised by what is in the file, not by its name.

Examples of packs, built from the same public sources:

```
PACK=names  tools/ja/fetch_and_build.sh      # person names               -> build/ja/pack-names.mwj
PACK=places tools/ja/fetch_and_build.sh      # places and addresses       -> build/ja/pack-places.mwj
CONSENSUS=2 PACK=all tools/ja/fetch_and_build.sh   # many more words (large)
```

### Changing what is bundled

`tools/ja/build_dictionary.py --help` says what can be changed: which words are taken (`--consensus`, `--max-cost`), the cost the extras
get (`--agree-bonus`), words to rank higher (`--boost tools/ja/boost.tsv`). Why the defaults are what they are:

| Dictionary | Size in the APK (zipped) | Long-tail test (names, titles) | Everything |
|---|---|---|---|
| Mozc and the boost list only | 12.8 MB | 20 / 25 | 163 / 172 |
| + words that ≥ 3 of the six sources have *(default)* | 13.3 MB | 24 / 25 | 167 / 172 |
| + words that ≥ 2 have | 23.7 MB | 25 / 25 | 169 / 172 |

(The figures are on `tools/ja/eval.tsv`: 172 conversions of sentences, single words, places, names, newer words and rare names, which I wrote
to be representative; the five misses of the default are 置く chosen for おきます, 感じ for かんじ in one sentence, a tie between 上/神/髪/紙 for
かみ, "SNS" which no dictionary has, and the title 葬送のフリーレン, which is too new for these sources. It is a small test: it shows the direction, not a precise percentage.)
To measure a change: see the top of `tools/ja/Eval.kt`.

A conversion takes about a millisecond on a desktop; on a phone, a few. What is **not** there: segmentation with a language model of whole
sentences (so "感じ" and "漢字" are told apart by cost, not by what the sentence is about: tap the other one and it is remembered), numbers
and dates written as digits by rule, and the kana (flick) keyboard.
