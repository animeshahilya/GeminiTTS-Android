# Starling TTS

An Android text-to-speech engine for TalkBack and reading apps powered by the on-device GenAI voices in Google's Speech Services. All synthesis and text processing happen locally on the phone — nothing is sent off-device.

## Features

### Speech, Speed & Audio DSP
- **System TTS engine:** Select **Starling TTS** under *Settings → Accessibility → Text-to-speech output* so TalkBack, book readers, and other apps speak through it immediately (even before opening the app).
- **Wide rate & pitch control (`Sonic`) + Turbo mode:** GenAI models generate speech at a single fixed rate. Starling TTS time-stretches and pitch-shifts PCM audio smoothly across `0.25×`–`4×` (`Base speed` `0.5×`–`3.5×`, `Base pitch` `0.5×`–`2×`), with an optional turbo speed unlock raising `Base speed` to `6×` (`8×` combined output) and optional app speech-rate scaling boost (`100% → 150%`, `200% → 300%`).
- **Exact percentage & multiplier entry:** Every speed, pitch, and volume slider includes an **Edit** dialog accepting locale-aware percentages (`175%`) or multipliers (`1.75×`).
- **Rate, pitch & volume locks:** Optionally ignore app/TalkBack rate, pitch, and caller volume/ducking parameters (`KEY_PARAM_VOLUME`) so speech stays consistent everywhere.
- **Volume boost & true-peak limiter:** Scale output from `25%` to `200%` with a fast-attack, smooth-release clip limiter, slew-rate limiting, and 64-frame raised-cosine de-clicking. When speed, pitch, volume, clarity, and leveler are all at neutral defaults, passthrough remains bit-exact.
- **Smooth mixed-voice resampling & word progress (`UtteranceOutput` / `StreamingResampler`):** Keeps audio format locked across multi-language runs and standard fallbacks with a polyphase windowed-sinc resampler and forwards trimmed/speed-scaled `rangeStart` word progress back to reading apps monotonically.
- **Voice clarity EQ & silence-gated loudness leveler:** Optional `2.5–5 kHz` consonant presence boost (`Off`, `Gentle`, `Voice clarity`, `Outdoor boost`) and dynamic loudness leveling that freezes during pauses to avoid silence pumping and disables automatically on single-character navigation.
- **Leading & tail silence trimming:** Strips initial neural model dead air (`300 ms` max with an `8 ms` pre-roll cushion) with zero live latency penalty across streamed chunks, skips redundant lead trimming on cached clips, trims trailing dead air on cached entries (`12 ms` tail cushion), and preserves sub-threshold soft clips.

### Reading Styles, Languages & Profiles
- **Reading styles:** `Standard`, `Audiobook`, `Calm`, `News`, `Quick`, or a `Custom` style with configurable speed (`0.5×`–`3×`), pitch (`0.5×`–`2×`), sentence pause (`0–1500 ms`), and paragraph pause (`0–3000 ms`).
- **Granular text chunking & closing-quote awareness:** Automatically splits long text across all styles without breaking inside `TtsSpan` ranges or surrogate pairs, handles closing quotes (`." `, `?) `), and adds independent toggles to split on line breaks, sentence endings, or short `130`-character chunks for lower first-audio latency.
- **Script-based multilingual auto-switching & 21+ languages:** Detects mixed-script text (`ScriptDetection`) directly on raw indices (supporting styled Unicode, Japanese Kanji+Kana merging, opening brackets, URLs, and `TtsSpan` protection), lets users configure default languages for shared scripts (`Latin`, `Cyrillic`, `Arabic`, `Devanagari`, `Han`, `Bengali`), supports background auto-downloads, and honors per-language voice/speed/pitch/volume overrides plus whole-utterance `LocaleSpan` switches.
- **Per-app profiles (no `QUERY_ALL_PACKAGES`):** Resolves calling apps via `SynthesisRequest.getCallerUid()` so TalkBack, book readers, and messaging apps can each use their own voice, reading style, speed, pitch, volume, or text preset (`Clean chat & Markdown`, `Developer / Code`, `OTP & verification codes`).
- **Voice presets + Quick Settings tile:** Save full engine configurations as named presets and cycle through them from the app or the **Voice preset** Quick Settings tile.

### Blind-Friendly Text & Number Pipeline (`TtsSpan`-Safe)
- **Context-aware numbers & OTPs:** Optionally reads OTP/PIN/verification/account codes digit-by-digit near keywords (`OTP`, `PIN`, `2FA`, masked `XXXX1234` / `XXXX-1234` card suffixes) while leaving hyphenated dates (`28-11-2026`, `2026-11-28`) untouched, preserves leading zeros (`007` → `0 0 7`), formats Indian `lakh`/`crore`/`arab` currency & comma grouping, and supports custom digit grouping (`Single`, `Pairs`, `Triplets`, with optional pauses) while protecting both English and Hindi monetary values.
- **Punctuation & SSML control:** Optional **Speak all punctuation** mode (`SpokenSymbols`), plus an **Interpret SSML tags** toggle that cleanly strips blocking `<audio>` tags when active or neutralizes `<speak>` roots for literal reading when disabled.
- **Chat, Markdown & code cleanup:** Normalizes fancy mathematical/fullwidth Unicode letters (`𝐇𝐞𝐥𝐥𝐨` → `Hello`), strips invisible hang-control characters and unpaired surrogates, spaces script punctuation and Hindi visarga colons, collapses repeated emojis (`😂😂😂😂` → `😂, 4`) and symbol dividers, strips Markdown (`**bold**`, headings, horizontal rules, task checkboxes, code fences, links) without breaking arithmetic like `2*3 + 4*5`, optionally silences formatting symbols while preserving `-5`, `3.14`, and emails, splits `CamelCase`/`snake_case`, keeps URL tokens (including query-only URLs, ports, and surrounding parentheses) intact before shortening tracking links, and clarifies common tech acronyms (`UPI`, `OTP`, `JSON`, `ChatGPT`).
- **Pronunciation dictionary & NVDA `.dic` support:** Supports whole-word, substring, case-sensitive, language-scoped, regular expression (with `\1`–`\9` and `$1`–`$9` backreferences), and single-character / Indic akshara spelling rules — all guarded by `SafeRegex` against catastrophic backtracking and empty matches. Import and export standard tab-separated NVDA `.dic` files without overwriting single-character rules.

### Sleep Timer, Recent Speech & Backup
- **Accessibility-safe sleep timer:** Arms a `15–60` minute sleep timer that returns `ERROR_SERVICE` to reading apps when expired while **never** silencing enabled spoken-feedback accessibility services (such as TalkBack).
- **Opt-in Recent speech buffer + Quick Settings tile:** Strictly off by default and memory-only (`15` utterances max, actively pruned from RAM after `5` minutes, never written to disk or backups, and gated behind `KeyguardManager` lock checks). Open via Settings or the **Recent speech** Quick Settings tile to replay at `1×` or `0.6×`, spell character-by-character (`BreakIterator`, announcing whitespace as `space`/`new line`/`tab`, expanded punctuation/currency symbols, and Unicode uppercase letters), or copy with `EXTRA_IS_SENSITIVE`.
- **Backup & restore:** Export and import a single JSON file (`5 MB` bounded import with finite-float, style, and regex validation) covering Settings, custom style, turbo/rate-scale options, script switching settings, per-language overrides, per-app profiles, presets, and dictionary rules via Android's document picker. Device-local items (recent-speech opt-in, active sleep timer, downloaded voice cache metadata) are excluded.
- **Direct Boot & instant phrase cache:** Preferences and dictionary live in device-protected storage for use before first unlock, alongside an `8 MB` RAM / `64 MB` disk phrase cache (validated on read and cleaned of stale `.tmp` files) that invalidates automatically when Google updates its speech engine, plus idle TTS client release under severe low-memory trim.

## App Layout

The interface keeps everyday controls separate from deeper customization while following TalkBack conventions (`48 dp` minimum touch targets, semantic headings, live regions, and explicit state descriptions):

- **Voice tab:** Set your default voice (with localized per-voice preview), pick or tune a Reading Style, switch saved presets, and test your active setup with multi-sample cycling (`Next sample`).
- **Languages tab:** Toggle automatic downloads, configure mixed-script voice switching and shared-script defaults, download offline voices, and tune per-language overrides.
- **Dictionary tab:** Add, edit, search, filter (`All` / `Words` / `Single char`), live-test, and import/export NVDA `.dic` rules in a virtualized list built for large `.dic` imports.
- **Settings (`Settings` in the top bar):** Categorized preference hub covering *Speed, pitch & clarity*, *Text, numbers & OTPs*, *Per-app overrides*, *Voice presets*, *Sleep timer & recent speech*, and *Backup, restore & about*.
- **Quick Settings tiles:** Add **Voice preset** and **Recent speech** directly from Android's Quick Settings edit panel.

## How It Works

ML Kit's `genai-text-to-speech` (`1.0.0-alpha1`) is used solely to discover, check status, and download Google's GenAI voices. Because calling ML Kit's own `synthesize()` plays audio directly through `speak()`, this service instead binds Google's TTS engine (`com.google.android.tts`) via `PlatformSynth`, warms the default voice in the background, and streams raw 16-bit PCM using `synthesizeToFile()` into `/dev/null` (capturing chunks and `onRangeStart` markers via `UtteranceProgressListener`).

```
Caller (TalkBack / App)
  └─▶ GenAiTtsService (Direct Boot prefs, sleep timer & caller UID check)
        └─▶ ScriptDetection ─▶ Per-Run Language & Voice Plan (LocaleSpan ─▶ App profile ─▶ Script/Language override ─▶ Voice)
              └─▶ TextPipeline + SpokenSymbols + Dictionary (TtsSpan-safe) ─▶ Pause & Chunk Splitter
                    ├─ Cache hit ──────────────────────────────────────────────────┐
                    └─ Google TTS (GenAI /dev/null PCM + onRangeStart) ─▶ LeadTrim ▼
                                                                         Sonic ─▶ AudioOptimizer ─▶ StreamingResampler/UtteranceOutput ─▶ SynthesisCallback
```

### Hardware Acceleration Note
`com.google.mlkit:genai-text-to-speech:1.0.0-alpha1` delegates audio synthesis to `com.google.android.tts` and exposes no NPU/accelerator selection API. Whether a GenAI voice executes on NPU/TPU (via AICore / LiteRT delegates) or CPU on a given chipset is controlled entirely by Google's `com.google.android.tts` updates; `Starling TTS` inherits any latency or efficiency gains automatically without app changes.

## Project Structure

```
app/src/main/kotlin/com/animeshahilya/geminitts/
├── MainActivity.kt, TtsDataActivity.kt          # Launcher, TTS settings & system language/sample hooks
├── service/                                     # Android TTS service, caller UID resolution & QS tiles
│   ├── GenAiTtsService.kt, CallerTracker.kt
│   └── RecentSpeechTile.kt, VoicePresetTile.kt, TileUtils.kt
├── engine/PlatformSynth.kt                      # Synchronized com.google.android.tts /dev/null PCM bridge
├── audio/                                       # Streaming PCM DSP pipeline & format resampler
│   ├── PcmProcessor.kt, Sonic.kt, UtteranceOutput.kt
│   ├── AudioOptimizer.kt, PcmTrim.kt, StreamingResampler.kt
├── data/                                        # Voices, script detection, text normalization, cache, prefs & backup
│   ├── GenAiVoices.kt, Voices.kt, ScriptDetection.kt, ReadingStyle.kt, TestPassages.kt
│   ├── TextPipeline.kt, SpokenSymbols.kt, NumberReading.kt, Dictionary.kt, SafeRegex.kt, SpanEditor.kt
│   └── AudioCache.kt, RecentSpeech.kt, TtsModels.kt, TtsPrefs.kt, BackupRestore.kt, JsonCodec.kt
└── ui/                                          # Material 3 Compose UI & Recent Speech dialog
    ├── RecentSpeechActivity.kt, theme/Theme.kt
    ├── main/ (MainScreen, MainScreenViewModel, UiComponents, PercentageInput)
    ├── main/home/ (VoiceTab, LanguagesTab, DictionaryTab, DictionaryDialogs)
    └── main/settings/ (SettingsNavigation, SettingsHub, per-section pages, SettingsDialogs)
```

## Privacy & Permissions

- **Offline only:** Requests no `INTERNET` permission; voice downloads are delegated to Google Play services / Speech Services via ML Kit.
- **Minimal permissions:** Uses only `WAKE_LOCK` (`60 s`-bounded per synthesis request) and package `<queries>` restricted to TTS services, launcher activities, and enabled accessibility services (no `QUERY_ALL_PACKAGES`).
- **Ephemeral Recent speech:** Captured only when explicitly enabled, stored only in process RAM and pruned after `5` minutes, hidden while locked, and cleared immediately when turned off or when the Quick Settings tile is removed.

## Requirements

- **Android 8.0+ (API 26)**; compiled and targeted against **Android 17 (SDK 37 / 37.2)**.
- **Google Speech Services (`com.google.android.tts`)** on a device offering on-device GenAI voices (falls back cleanly to the engine's standard voices elsewhere).
- Originally benchmarked by the project author on a Galaxy S25 Ultra (Android 17): voices synthesize ~4× real time on CPU with ~0.4 s cold first-audio latency and instant playback on cached phrases.

## Building & Verification

Requires JDK 17 and Android SDK platform `37.2` (the Gradle wrapper handles all dependencies).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew assembleRelease   # signed when keystore.properties is present
```

Release signing reads a gitignored `keystore.properties` at the repository root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); without it, the release APK is built unsigned with R8 minification and resource shrinking enabled.

### Test Coverage Notes
- `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease` runs **65 JVM unit tests across 8 suites** (`AudioOptimizerAndTrimTest`, `DictionaryAndBackupTest`, `DictionaryTest`, `PcmProcessorTest`, `ReadingStyleTest`, `StarlingFeaturesTest`, `TextPipelineAndNumberTest`, and `VoicesTest`) alongside Android Lint (`lintDebug`, `lintVitalRelease`) and full R8 release packaging.
- Unit tests run with `unitTests.isReturnDefaultValues = true` and `FakeSpanned` for `TtsSpan` boundary coverage; Android ART `SpannableStringBuilder`, Quick Settings tiles (`TileService`), and live on-device TalkBack synthesis require manual or instrumented testing on hardware.

## Disclaimer & License

Independent project — not affiliated with, endorsed by, or supported by Google. "Google", "Gemini", "Android", and "TalkBack" are trademarks of Google LLC. No voice weights or model files are bundled in this repository.

Licensed under the Apache License 2.0. See [LICENSE](LICENSE).
