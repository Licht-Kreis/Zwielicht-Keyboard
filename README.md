<h1 align="center">Zwielicht Keyboard</h1>

<p align="center"><strong>Windows Phone typing for Android</strong><br>
Flat keys, a flickable suggestion strip and a pointing stick under your thumb.</p>

<p align="center">
  <a href="https://github.com/Licht-Kreis/Zwielicht-Keyboard/releases/latest"><strong>Download the APK</strong></a> &nbsp; · &nbsp;
  <a href="#get-started">Setup</a> &nbsp; · &nbsp;
  <a href="#typing-in-japanese">Japanese</a> &nbsp; · &nbsp;
  <a href="#make-it-yours">Appearance</a> &nbsp; · &nbsp;
  <a href="#build-from-source">Build</a>
</p>

<p align="center"><img src="docs/screenshots/classic.png" width="680" alt="Classic dark keyboard with English word completions and a blue pointing stick"></p>

<p align="center"><strong>Android 8.0+</strong> &nbsp; · &nbsp; 18 layouts &nbsp; · &nbsp; Offline predictions &nbsp; · &nbsp; <a href="LICENSE">GPL v3 or later</a></p>

## Get started

1. Download the APK from the [latest stable release](https://github.com/Licht-Kreis/Zwielicht-Keyboard/releases/latest) and open it on your phone.
2. Open **Zwielicht Keyboard**. Follow the setup prompts to enable it in Android and select it as your keyboard.
3. Open **Settings → Languages and dictionaries** and choose your layouts. Try the tutorial in the app or open **Help** from the keyboard.

Already using MetroWin? The two keyboards install side by side and keep separate data. Use **Backup** to move your settings. **Settings → Updates** checks this fork for new releases. Tap a version notice in the suggestion strip to review it.

## Type with both thumbs

![Wide split keyboard with a number row and English and Spanish enabled](docs/screenshots/split.png)

**Split layout** brings the keys within reach on a tablet or unfolded phone. Automatic mode switches at a smallest screen width of 600 dp. Adjust the centre gap, force a split on a smaller display or dock a narrower keyboard to either side. Portrait and landscape can have different key heights, spacing and number rows.

**Suggestions** combine up to four active languages. Swipe sideways through as many as twelve candidates, tap a correction or keep your spelling. Swipe across the letters to type a word, hold a key for accents and symbols, or type `:dog` to find an emoji.

| Try this | What happens |
| --- | --- |
| Hold Space and slide to a tool | **SpaceTask** opens it when you lift your thumb. |
| Slide up over the globe | Pick a language directly. Release on the globe to cycle. |
| Type `@` and part of a name | Optional contact suggestions put matching favourites first. |
| Enable speed and counts | The space bar shows your pace and the current field’s word and letter counts. |
| Run calibration | A short typing exercise tunes touch detection while the key positions stay fixed. Live calibration can continue adjusting as you type. |

<details>
<summary><strong>Layouts and dictionaries</strong></summary>

The interface is in English. The bundled layouts cover Arabic, Czech, Dutch, English, French, German, Greek, Hebrew, Italian, Japanese, Polish, Portuguese, Romanian, Russian, Spanish, Swedish, Turkish and Ukrainian.

English, Spanish and German include extended offline dictionaries, with additional compound handling for German. French, Italian and Portuguese include starter lists. Import a word list, frequency list or Hunspell dictionary to expand coverage, or [create a layout](docs/LAYOUTS.md). Japanese uses its own conversion dictionary.

</details>

## Move the cursor and select text

<p align="center"><img src="docs/screenshots/compass.png" width="620" alt="Cursor compass with a bearing tape, speed rail, SEL 6 and the editing action row"></p>

Hold the dot near **Shift** and pull in the direction you want to move. Pull farther to speed up. Keep a second finger on the keyboard to extend a selection, then lift that finger to move normally.

Turn on **Settings → Typing → Cursor compass** to see the bearing tape and speed rail. The keys dim while the stick is active. **SEL** shows the selection length when the editor supplies it and the field allows it. Move the stick to the right or give it its own colour. [Cursor controls and accessibility](docs/CURSOR_COMPASS.md)

## Typing in Japanese

| Compose in kana | Choose a conversion |
| :---: | :---: |
| ![Japanese keyboard with conversion suggestions for kanji](docs/screenshots/kana.png) | ![Expanded candidates for the reading かんじ](docs/screenshots/kanji.png) |

Type `kanji` to compose **かんじ**. Press Space to accept the first candidate or tap the chevron to browse up to 48 choices, including **漢字** and **感じ**. In a compatible editor, Backspace within five seconds of a whole conversion reopens the reading and undoes that learning step.

For longer sentences, open **文節**. Move a phrase boundary by one syllable, change just that phrase and confirm the sentence once. Personal learning can use the preceding accepted conversion to rank the next one. You can also choose katakana, full-width Latin text and Japanese number forms. [Japanese guide and dictionary setup](docs/JAPANESE.md)

## Make it yours

| Modern Glass | Modern Droid |
| :---: | :---: |
| ![Spanish keys in Modern Glass](docs/screenshots/glass.png) | ![Light Modern Droid keyboard with a violet accent](docs/screenshots/droid.png) |

Choose **Classic**, **Modern Glass** or **Modern Droid**. Pick a Metro accent, use a custom colour or take one from a background photo. Switch between light, dark and pure black, follow Android’s theme or schedule dark hours. Save profiles and set overrides for individual apps.

### Motion and feedback

<p align="center"><picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/rainbow.png">
  <img src="docs/screenshots/motion.gif" width="620" alt="Individual keys slide in, then rotate into place on the next entrance. Presses leave short trails of colour.">
</picture></p>

In **Settings → Appearance → Key animations**, choose how the keyboard arrives.

| Motion | Individual keys | Whole keyboard |
| --- | --- | --- |
| **Turnstile** | Each key swings around a randomly chosen edge. | The page turns when switching layouts or returning from a panel. |
| **Slide** | Each key glides in from its own direction with a short stagger. | The suggestion strip and keys slide up together. |

Tap to start typing immediately. Add a **touch ripple** or a fading **afterglow**. For RGB lighting, choose a static rainbow, a moving wave or a random colour on each press. Adjust brightness, speed and fade time independently.

<details>
<summary><strong>See the static rainbow and explore sound options</strong></summary>

![Static rainbow lighting on a dark keyboard](docs/screenshots/rainbow.png)

Choose the synthesised click, Android sounds or your own audio. Assign different sounds to letters, Space, Backspace, Enter and function keys. Adjust vibration separately. High contrast turns off decorative key effects.

</details>

## Tools above the keys

| Clipboard | Editing |
| :---: | :---: |
| ![Clipboard history with a masked sample code, link and note](docs/screenshots/clipboard.png) | ![Editing panel with selection and clipboard commands](docs/screenshots/edit.png) |

- **Clipboard** keeps text and pictures, with search, tags, pins and expiry controls. Recognised codes, IBANs and long card-like numbers show only their ending in previews. Hold a card to reveal it. Masking changes the preview only.
- **Editing** puts undo, redo, selection and quick settings in reach. A separate action row can appear automatically when you select text.
- **Emoji and GIFs** have searchable panels. Scroll through emoji categories, or search a local GIF folder or a configured provider while the keyboard stays available.
- **Translation** works with selected text, the field or the clipboard. Review the result before replacing, inserting or copying it.
- **Dictation** shows live speech feedback. Choose how typing interrupts it and whether to use on-device recognition where available.

<details>
<summary><strong>See the scrollable emoji categories</strong></summary>

![Emoji grid with a horizontally scrolling category row and fixed search and delete buttons](docs/screenshots/emoji.png)

</details>

## Privacy and backup

No account, ads or analytics. Predictions, touch calibration and personal conversion history work on the device. Incognito and private-app rules let you turn off personal learning. The keyboard skips clipboard items marked sensitive by Android.

Online GIF search and translation send the query or text to the provider you select. Live translation can send text while you type when enabled. Dictation uses your phone’s speech recogniser. Automatic update checks contact GitHub and can be disabled. Microphone, contacts and adaptive colour access are optional.

Keep exported backups private. They can contain clipboard entries, learned words, conversion history and service keys. [Privacy and permissions](PRIVACY.md) · [Report a security issue](SECURITY.md)

## Build from source

Use JDK 17, Android SDK platform 35 and Build Tools 36.0.0. The repository includes the Gradle wrapper. Use `gradlew.bat` in PowerShell.

```sh
git clone https://github.com/Licht-Kreis/Zwielicht-Keyboard.git
cd Zwielicht-Keyboard
./gradlew testDebugUnitTest assembleDebug
```

Find the debug APK under `app/build/outputs/apk/debug/`. For the full Japanese dictionary, run the following from the repository root in Bash or WSL with Python 3, curl and bzip2 installed.

```sh
bash tools/ja/fetch_and_build.sh
python3 tools/verify_release_dictionaries.py --require-japanese
./gradlew testDebugUnitTest assembleRelease
```

The generated Japanese core is excluded from Git. The [release workflow](.github/workflows/release.yml) builds it and checks the packaged dictionaries. Local release builds are unsigned without signing configuration. Keep `keystore.properties` and your signing key outside version control. [Dictionary checks](tools/dictionaries/RELEASE_CHECKLIST.md) · [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

## Credits

Zwielicht Keyboard is an independent fork of [MetroWin Keyboard](https://github.com/developerkenshi-coder/MetroWin-Keyboard) by developerkenshi-coder. The Android app ID is `com.zwielicht.keyboard`. The Kotlin namespace remains `com.metrowin.keyboard`.

The screenshots and motion sample use Zwielicht’s input service and Android views rendered with Robolectric native graphics and sample text.

[GPL v3 or later](LICENSE) · [Open Sans, dictionaries and other third-party notices](THIRD_PARTY_NOTICES.md)

Windows Phone is a Microsoft trademark. This project is independent of Microsoft and Google.
