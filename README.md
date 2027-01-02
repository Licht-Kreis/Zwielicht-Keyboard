<h1 align="center">Zwielicht Keyboard</h1>

<p align="center"><strong>Windows Phone typing for Android</strong><br>
Choose Metro or Fluent. Flick through suggestions, slide to a tool and steer the cursor with your thumb.</p>

<p align="center">
  <a href="https://github.com/Licht-Kreis/Zwielicht-Keyboard/releases/latest"><strong>Download the APK</strong></a> &nbsp; · &nbsp;
  <a href="#get-started">Setup</a> &nbsp; · &nbsp;
  <a href="#typing-in-japanese">Japanese</a> &nbsp; · &nbsp;
  <a href="#make-it-yours">Appearance</a> &nbsp; · &nbsp;
  <a href="#build-from-source">Build</a>
</p>

<p align="center"><picture>
  <source media="(prefers-color-scheme: light)" srcset="docs/screenshots/fluent-light.png">
  <img src="docs/screenshots/fluent-dark.png" width="660" alt="Fluent keyboard with the suggested word highlighted above the keys">
</picture></p>

<p align="center"><strong>Android 8.0+</strong> &nbsp; · &nbsp; 18 layouts &nbsp; · &nbsp; Offline predictions &nbsp; · &nbsp; <a href="LICENSE">GPL v3 or later</a></p>

## Get started

1. Download the APK from the [latest stable release](https://github.com/Licht-Kreis/Zwielicht-Keyboard/releases/latest) and open it on your phone.
2. Open **Zwielicht Keyboard**. Follow the setup prompts to enable it in Android and select it as your keyboard.
3. Open **Settings → Languages and dictionaries** and choose your layouts. Try the tutorial in the app or open **Help** from the keyboard.

Already using MetroWin? The two keyboards install side by side and keep separate data. Use **Backup** to move your settings. **Settings → Updates** checks this fork for new releases. Tap a version notice in the suggestion strip to review it.

## Type with both thumbs

![Split Fluent keyboard with a language key, a cursor dot between Z and X, and English and Spanish enabled](docs/screenshots/split.png)

**Split layout** brings the keys within reach on a tablet or unfolded phone. Automatic mode switches at a smallest screen width of 600 dp. Adjust the centre gap, force a split on a smaller display or dock a narrower keyboard to either side. Portrait and landscape can have different key heights, spacing and number rows.

**Suggestions** combine up to four active languages. Swipe sideways through as many as twelve candidates, tap a correction or keep your spelling. Swipe across the letters to type a word, hold a key for accents and symbols, or type `:dog` to find an emoji.

An **underline** in the strip shows the correction or shortcut that Space will insert. Tap the original spelling to keep it, or press Backspace immediately after a correction to undo it. Pressing Space again keeps the restored word even with learning off.

Select a single word to see alternatives. Tap one to replace just that word. The keyboard leaves partial words and multi-word selections alone.

| Try this | What happens |
| --- | --- |
| Hold Space and slide to a tool | **SpaceTask** opens it when you lift your thumb. |
| Tap **ENG**, **SPA** or another language key | Cycle through enabled layouts. Hold the key to choose one by name. Hide it under **Size and layout** for more space. |
| Release on the SpaceTask globe | Open the language list. You can also slide up to a language if the shortcuts fit. |
| Type `@` and part of a name | Optional contact suggestions put matching favourites first. |
| Enable speed and counts | The space bar shows your pace and the current field’s word and letter counts. |
| Run calibration | A short typing exercise tunes touch detection while the key positions stay fixed. Live calibration can continue adjusting as you type. |

| Hold Space | Hold the language key |
| :---: | :---: |
| ![SpaceTask showing nine tools including GIFs and Help](docs/screenshots/spacetask.png) | ![Spanish selected in the in-keyboard layout chooser](docs/screenshots/languages.png) |

<details>
<summary><strong>Layouts and dictionaries</strong></summary>

The interface is in English. The bundled layouts cover Arabic, Czech, Dutch, English, French, German, Greek, Hebrew, Italian, Japanese, Polish, Portuguese, Romanian, Russian, Spanish, Swedish, Turkish and Ukrainian.

English, Spanish and German include extended offline dictionaries, with additional compound handling for German. French, Italian and Portuguese include starter lists. Import a word list, frequency list or Hunspell dictionary to expand coverage, or [create a layout](docs/LAYOUTS.md). Japanese uses its own conversion dictionary.

</details>

## Move the cursor and select text

<p align="center"><img src="docs/screenshots/compass.png" width="620" alt="Cursor compass with a bearing tape, speed rail, SEL 6 and the editing action row"></p>

Hold the dot between **Z** and **X** on QWERTY and pull in the direction you want to move. Pull farther to speed up. Keep a second finger on the keyboard to extend a selection, then lift that finger to move normally.

Turn on **Settings → Typing → Cursor compass** to see the bearing tape and speed rail. The keys dim while the stick is active. **SEL** shows the selection length when the editor supplies it and the field allows it. Move the stick to the right or give it its own colour. [Cursor controls and accessibility](docs/CURSOR_COMPASS.md)

## Typing in Japanese

| Compose in kana | Choose a conversion |
| :---: | :---: |
| ![Japanese keyboard with conversion suggestions for kanji](docs/screenshots/kana.png) | ![Expanded candidates for the reading かんじ](docs/screenshots/kanji.png) |

Type `kanji` to compose **かんじ**. Press Space to accept the first candidate or tap the chevron to browse up to 48 choices, including **漢字** and **感じ**. In a compatible editor, Backspace within five seconds of a whole conversion reopens the reading and undoes that learning step.

For longer sentences, open **文節**. Move a phrase boundary by one syllable, change just that phrase and confirm the sentence once. Personal learning can use the preceding accepted conversion to rank the next one. You can also choose katakana, full-width Latin text and Japanese number forms. [Japanese guide and dictionary setup](docs/JAPANESE.md)

## Make it yours

| Metro | Fluent |
| :---: | :---: |
| ![Metro keyboard with flat tiles and a cyan accent](docs/screenshots/metro-dark.png) | ![Fluent keyboard with rounded keys and gold accents](docs/screenshots/fluent-dark.png) |
| Flat tiles, light lettering and swipeable settings pages | Layered keys, a highlighted suggestion and grouped settings |

**Metro** is the default. Tap **Try Fluent** on the start page to change the keyboard and settings together. To switch back, tap **Metro** at the top of Fluent settings. Both options are also under **Appearance → Theme**.

<p align="center">
  <img src="docs/screenshots/metro-settings.png" width="32%" alt="Metro Start tiles over the blue panorama">
  <img src="docs/screenshots/settings-dark.png" width="32%" alt="Fluent home with search and theme controls">
  <img src="docs/screenshots/appearance-light.png" width="32%" alt="Light Appearance page with live keyboard preview">
  <img src="docs/screenshots/settings-dark-wide.png" width="67%" alt="Two columns of settings on a wide screen">
</p>

**Appearance → App icon** lets you choose from 34 home screen icons. Pick a design and tap **Apply**. Choose **Essentials → Zwielicht** to restore the original. The choice stays on this device and is independent of your keyboard theme and backup. Launchers may briefly cache the old icon or use system colours when themed icons are enabled. If a pinned home screen shortcut disappears, add the new icon from the app drawer.

The palette and finish options take inspiration from [Twine](https://github.com/msasikanth/twine). The keyboard and glint artwork is drawn for Zwielicht.

**Appearance** shows a live preview. Choose one of 20 accents, enter a custom colour or sample a background picture. Fluent also supports Android wallpaper colours on Android 12 and later. Follow the system, schedule dark hours or choose light or dark manually. Pure black and high contrast are available in both themes.

The keyboard keeps the same touch targets when you change themes. On a wide display, Fluent puts setup and personalisation beside typing tools and management. The split keyboard has its own independent setting.

### Built-in backgrounds

Open **Appearance** and set **Keyboard background** and **Settings background** independently. Both offer **None**, **Static** and **Animated**. The keyboard starts plain. The settings app starts animated.

A single scene runs behind the suggestions, keys and tools. Open Clipboard, Edit, Quick, emoji or GIFs to see the same background continue. Fluent uses translucent gradients and fine edges on its keys and suggestion strip. The effect only uses the keyboard’s own colours and artwork.

| Metro · Live tiles | Fluent · Silk |
| :---: | :---: |
| ![Blue tiles behind Metro keys](docs/screenshots/metro-static.png) | ![Overlapping silk folds behind Fluent keys](docs/screenshots/fluent-static.png) |

The [Licht Kreis archive](https://licht-kreis.github.io/archive/) inspired both scenes. Metro opens with a diagonal sweep of flipping tiles over a blue mosaic. Smaller groups turn together between pauses. Fluent unfolds three translucent waves in violet, blue and gold. Each moves at its own pace. The artwork adapts to the shape of the window. Both run offline. Light mode uses a brighter palette. If Android disables animations, the scene holds still. High contrast and pure black in dark mode hide built-in scenes.

**Your picture** is a separate keyboard option. It takes priority while enabled. Switch off **Picture behind the keys** to see the previous built-in choice again. In Fluent, **About and links** contains **Privacy and about** and **On GitHub** on both phones and wide displays.

<details>
<summary><strong>Upgrading from an earlier version</strong></summary>

Classic becomes Metro. Modern Glass and Modern Droid become Fluent. The same mapping applies when you load an older profile or restore a backup. Custom accents carry over. Use **Accent colour → Back to the theme colour** to return to the default. If your background picture supplies the accent, turn off **Accent colour from the picture** as well.

</details>

### Motion and feedback

<p align="center"><picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/rainbow.png">
  <img src="docs/screenshots/motion.gif" width="620" alt="Individual keys slide in, then rotate into place on the next entrance. Presses leave short trails of colour.">
</picture></p>

In **Settings → Appearance → Key animations**, choose how the keyboard arrives.

| Animation | How the keys move |
| --- | --- |
| **Turnstile** | Each key swings around a randomly chosen edge. |
| **Random slide** | Each key glides in from its own direction with a short stagger. |

Older whole-keyboard choices switch to their corresponding individual-key animation. Hiding, switching or resizing the keyboard clears an unfinished entrance.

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
- **Editing** puts Undo, Redo, Cut, Copy and Paste in the first row on most phones. Scroll down for cursor movement and modifier keys. The layout adjusts to the width and text size.
- **Quick** shows switches for typing preferences and arrows for controls that cycle through options. The **This app only** heading separates the current app’s overrides from general preferences.
- **Panel shortcuts** let you switch tools. Tap the pencil beside the clipboard filters to open Edit, or the clipboard in Edit to go back. Android handles selections by default. To add the keyboard’s icon row, choose **Typing → Editing row above the keys**.
- **Emoji and GIFs** have searchable panels. Scroll through emoji categories, or search a local GIF folder or a configured provider while the keyboard stays available.
- **Translation** works with selected text, the field or the clipboard. Review the result before replacing, inserting or copying it.

| Pick a dictation language | Speak in Fluent |
| :---: | :---: |
| ![English, Spanish and Japanese in the dictation picker](docs/screenshots/dictation.png) | ![Fluent voice waveform and microphone meter](docs/screenshots/speech.png) |

- **Dictation** shows when the recogniser is waiting, hearing speech or processing a phrase. Tap the language code to choose another dictation language without changing the keyboard. Metro shows a level history. Fluent draws a continuous curve. Choose how typing interrupts it and whether to use on-device recognition where available.

<details>
<summary><strong>See the scrollable emoji categories</strong></summary>

![Emoji grid with a horizontally scrolling category row and fixed search and delete buttons](docs/screenshots/emoji.png)

</details>

## Multilingual typing

With multiple languages active, an unfamiliar name carries no weight when the keyboard estimates which language you are using. When personalisation is enabled, rejecting a correction in one active language also stops another from applying that same replacement. Uncertain touch corrections remain available in the suggestion bar.

See the [prediction and performance measurements](docs/Prediction-quality.md) for examples, limitations and test instructions.

## Privacy and backup

No account, ads or analytics. Predictions, touch calibration and personal conversion history work on the device. Incognito and private-app rules let you turn off personal learning. The keyboard skips clipboard items marked sensitive by Android.

Online GIF search and translation send the query or text to the provider you select. Live translation can send text while you type when enabled. Dictation uses your phone’s speech recogniser. Automatic update checks contact GitHub and can be disabled. Microphone, contacts and adaptive colour access are optional.

**Battery Saver** pauses animated keyboard backgrounds and turns the moving RGB wave into a still rainbow. Both return to your chosen settings when Battery Saver ends.

**Editing** supports Ctrl+Backspace on physical keyboards. Restore deleted text before leaving the current field. Private fields and apps that request no personalised learning disable this temporary buffer.

**Settings backups** include named profiles. Older backups preserve profiles already on the phone.

For a password-protected copy, choose **Make an encrypted backup** and save the `.zwkb` file. Use at least 12 characters and keep your password safe. There is no recovery option. Choose the same restore command for either format. Encrypted exports support up to 16 MiB of compressed data. If yours is larger, choose fewer parts. Ordinary ZIP and scheduled backups remain unencrypted.

Keep exported backups private. They can contain clipboard entries, learned words, conversion history and service keys. [Privacy and permissions](PRIVACY.md) · [Report a security issue](SECURITY.md)

## Build from source

Use JDK 17, Android SDK platform 35 and Build Tools 36.0.0. The repository includes the Gradle wrapper. Use `gradlew.bat` in PowerShell.

```sh
git clone https://github.com/Licht-Kreis/Zwielicht-Keyboard.git
cd Zwielicht-Keyboard
./gradlew testDebugUnitTest assembleDebug lintDebug
```

To compare a debug build with an installed release, run `./gradlew -PpreviewInstall=true assembleDebug`. Android lists the second keyboard as **Zwielicht Preview** (`com.zwielicht.keyboard.preview`). It has separate settings and learned words. If an earlier preview is already installed, use `./gradlew -PpreviewInstall=archive assembleDebug` to install **Zwielicht Archive** (`com.zwielicht.keyboard.preview.archive`) alongside it. The polish build uses `-PpreviewInstall=polish` and installs as **Zwielicht Polish**. All preview options affect debug builds only. To regenerate the theme screenshots, run `./gradlew testDebugUnitTest --tests '*SurfaceTest'` and look in `app/build/showcase/`.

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
