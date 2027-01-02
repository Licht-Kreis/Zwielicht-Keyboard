# Zwielicht Keyboard · Prediction quality and performance

Compared with [main at 67376c9](https://github.com/Licht-Kreis/Zwielicht-Keyboard/commit/67376c9d36308358af499af02b25b9f332731822). Measurements use local dictionaries and generated examples. No typing history was collected.

## What changed while typing

The keyboard now asks for stronger evidence before automatically applying a correction when touch likelihoods are available. It still offers uncertain words. A doubled final letter such as the last **o** in **ciaoo** keeps the earlier threshold. All-uppercase input gets extra protection, with a narrow exception for adjacent internal transpositions such as **CAIO → CIAO**.

A name missing from all enabled dictionaries no longer biases prediction toward the smallest dictionary. The tokenizer handles decomposed accents and curly apostrophes. With personalisation enabled, a rejected replacement stays rejected across the active languages.

### Simulated touch errors

Each row uses 2,000 generated typos sampled from the bundled language data. The percentages use all typos as the denominator. Each result shows baseline → revised.

| Language | Wrong automatic replacement | Correct automatic replacement | First suggestion correct |
|---|---:|---:|---:|
| English | 9.7% → 7.5% | 75.1% → 74.1% | 76.2% → 76.2% |
| Italian | 5.9% → 4.3% | 78.0% → 76.4% | 79.2% → 79.2% |

The cost of fewer incorrect changes is more manual selection. The confidence threshold rises from 0.80 to 0.90 for eligible taps. It was tuned on these samples. Results on new users may differ. The test excludes typos that form another dictionary word.

In the separate 4,000-typo ranking test per language, first-choice accuracy with taps held at 70% English, 72% Italian, 70% Spanish, 71% French and 68% German. The next-word top-three rates also held at 86.9% English and 87.5% Italian.

### English and Spanish together

With both primary dictionaries active, the previous build changed JSON, ASUS, UNAM and IMSS. The revision preserved all 40 control words. Both versions offered the intended word in the first three for all 20 handpicked typos. They automatically fixed 17 correctly, left two untouched and made one incorrect English change. This small set covers two fixed contexts without tap data. It does not measure spontaneous language switching.

## Dictionary and conversion costs

The JVM probe measures parsing plus the first 24 frequent results from text already in memory. It excludes file access, extended dictionaries and UI startup. Japanese trials reuse the mapped core dictionary and request nine candidates. The checksum includes rendering candidate strings. Each JVM runs four warmups and nine measured trials. The tables report the median of five JVM medians per version, alternating which version runs first. The first run uses 100 conversions per Japanese trial. A second run uses 1,000 to check timing sensitivity after longer warmup. Allocations count bytes created on the calling thread, including temporary objects. Peak memory and device startup time need separate measurements.

### Short trials

| Work | Median time before → after | Bytes allocated before → after |
|---|---:|---:|
| en parse+firstTop | 168.8 → 147.0 ms | 51,988,728 → 16,814,424 |
| es parse+firstTop | 171.5 → 104.0 ms | 58,859,784 → 23,328,592 |
| はし | 88.2 → 91.6 µs | 29,104 → 23,496 |
| にほんご | 166.3 → 140.9 µs | 35,456 → 32,080 |
| きょうはいいてんきです | 233.1 → 351.9 µs | 69,254 → 68,096 |

### Longer trials

| Work | Median time before → after | Bytes allocated before → after |
|---|---:|---:|
| en parse+firstTop | 160.2 → 156.8 ms | 51,988,728 → 16,814,424 |
| es parse+firstTop | 176.3 → 80.6 ms | 58,859,752 → 23,328,592 |
| はし | 40.9 → 42.1 µs | 29,072 → 23,496 |
| にほんご | 38.2 → 33.9 µs | 34,000 → 31,433 |
| きょうはいいてんきです | 133.7 → 142.1 µs | 66,520 → 59,872 |
Both runs show about 68% fewer allocated bytes for English and 60% fewer for Spanish. Japanese allocated fewer bytes on all three inputs. Two Japanese readings were slower in both comparisons. On the longest one the median penalty dropped from 119 to 8 microseconds with longer trials. Timing varied across processes, so the main benefit here is lower allocation. Checksums agreed between versions within each trial length.


## Animated backgrounds

Fluent now uses 48 curve segments on compact keyboard surfaces through 480 dp and 72 on larger ones. Settings retains 96. A single scene was resized from compact to wide and back, with four warmup frames and 25 timed frames at each size. The table gives median and 95th percentile draw time in milliseconds.

| Surface at density 1 | Metro | Fluent |
|---|---:|---:|
| 360 × 240 | 1.51 / 2.84 | 1.65 / 2.47 |
| 840 × 240 | 2.57 / 3.46 | 3.99 / 6.38 |
| 360 × 240 after resize | 1.14 / 1.55 | 1.28 / 1.77 |

These are Robolectric bitmap draws on a host CPU. They exclude the rest of the keyboard, GPU work and display scheduling. There is no device frame-rate or battery claim. On a Fold, check both themes while unfolding and refolding in an active editor, then open the clipboard and verify that Battery Saver pauses motion.

## Backup compatibility

Choose **Make an encrypted backup** to save a manual .zwkb export. Store the password separately. Restore checks authentication before applying the archive. Wrong-password and truncated-file tests verified that the existing setting was unchanged. The test then restored the original value with the correct password. The compressed archive limit is 16 MiB. Regular ZIP and scheduled exports remain unencrypted. Cancelling after the file picker may leave an empty document.

## Reproducing the checks

Use JDK 21, the Android SDK and the generated Japanese dictionary. In Bash from the repository root, run the following commands.

```bash
bash tools/ja/fetch_and_build.sh
ZWIELICHT_DICTIONARY_BENCHMARK=1 ./gradlew testDebugUnitTest assembleRelease lintDebug
python3 -m unittest discover -s tools -p 'test_*.py'
grep -hE 'MIX |BENCH |SCENE ' app/build/test-results/testDebugUnitTest/TEST-*.xml
```

For the desktop probe, set KOTLIN_STDLIB to the path of the Kotlin standard library JAR. The probe defaults to 1,000 conversions. For the short run change the repetition count in the reading loop to 100. Run the same probe against each checkout after compiling its debug classes. Copy the new probe and multilingual test to the baseline to reproduce the comparison. The control-word assertion is expected to fail on that baseline.

```bash
classes=app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes
mkdir -p build/probe
javac -proc:none -cp "$classes:$KOTLIN_STDLIB" -d build/probe tools/EngineProbe.java
java -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -Xmx512m -cp "build/probe:$classes:$KOTLIN_STDLIB" EngineProbe
```
