# Stage 4 — validation and release checklist

No new dictionary data or prediction algorithms are introduced by this stage.

## Local Windows checkout

From the repository root (PowerShell; Python 3.9+):

    python tools/verify_release_dictionaries.py --require-japanese
    python -m unittest discover -s tools -p test_verify_release_dictionaries.py
    .\gradlew.bat testDebugUnitTest assembleDebug
    $apk = @(Get-ChildItem app/build/outputs/apk/debug -Filter *.apk)
    if ($apk.Count -ne 1) { throw "Expected exactly one debug APK" }
    python tools/verify_release_dictionaries.py --require-japanese --apk $apk[0].FullName

If the Japanese core has not been generated locally, do so using the existing
tools/ja/fetch_and_build.sh process in Bash/WSL. For a non-Japanese debug-only
check, omit --require-japanese. The release workflow always requires it.

## Optional isolated timing report

Run on the same machine/JDK with no other Gradle builds competing for memory:

    $env:ZWIELICHT_DICTIONARY_BENCHMARK = "1"
    .\gradlew.bat :app:testDebugUnitTest --tests "*ExtendedDictionaryPerformanceTest" --rerun-tasks --info
    Remove-Item Env:\ZWIELICHT_DICTIONARY_BENCHMARK

Review EXTENDED_BENCH lines for single-language load and warmed suggestion
p50/p95/p99/max latencies, plus combined-language suggestions. This is a JVM
benchmark, not a measurement of Android UI frame time or cold APK startup.
It is opt-in and has no fixed timing threshold. Ordinary unit tests skip it
to avoid unnecessary memory pressure. Record the baseline for comparison
after later dictionary changes.

## Device checks

- Cold-open the IME after force-stopping it (avoid clearing saved data).
- Rapidly switch English, Spanish and German; try all three enabled at once.
- Type ordinary words, rare completions and unknown words; verify correction
  remains conservative. Check German capitalization and long compounds.
- Import and remove a replacement dictionary while the keyboard is active;
  confirm the override and restoration. Check personal learning persistence.
- Repeat keyboard opening/closing and switching apps; check for stalls or
  visible delays. Use Android Studio Memory Profiler or adb shell dumpsys
  meminfo com.metrowin.keyboard to compare memory under comparable conditions.
- Check Japanese kana-to-kanji conversion and ordinary smaller languages.

## CI and release

CI checks committed inputs and packaged debug APK bytes, then uploads the
verified APK. The tagged release workflow generates the Japanese core,
validates the input assets before signing, runs the existing unit tests,
builds the release APK and verifies the actual archive contents before
publication. The signed APK, Dictionary-Sources.zip and SHA256SUMS are
published together. The source archive covers the three extended Latin
language datasets and German metadata; the Japanese build inputs remain
managed by their existing scripts and notices.

Before tagging, review the complete upstream notices and distribution terms,
update the app version and documentation as appropriate, and ensure every
local change is committed and pushed. Create the new release tag on that
exact commit. Do not reuse an existing release tag to publish unrelated
changes.
