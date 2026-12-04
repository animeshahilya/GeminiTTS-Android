# Changelog

## Unreleased

*  **New name**: Gemini TTS is now Starling TTS. Your settings carry over.
*  **Languages**:
   *  Text mixing writing systems, like Hindi with Russian, switches to the right voice for each part. English words inside Hindi or other text stay with the same voice, so there are no pauses or voice changes mid-sentence.
   *  Choose which language reads each writing system.
   *  Sample passages in every language, with a Next sample button.
*  **Speed and control**:
   *  Optional turbo mode for speeds up to 6x.
   *  Optional boost for TalkBack's speech rate.
   *  Type an exact value for speed, pitch and volume.
   *  The language list fills in faster when the app opens.
*  **Reading**:
   *  Option to speak all punctuation.
   *  Option to read SSML markup or read it out as text.
   *  Options to split speech at line breaks, sentences or short pieces for a faster start.
   *  Long articles are read to the end instead of stopping after about three minutes.
   *  OTP codes after ":" or "-", and Indian amounts with decimals, are read correctly.
   *  "1.5 l" is read as litres, not lakh.
*  **TalkBack and reading apps**:
   *  Word highlighting in reading apps follows the speech accurately.
   *  Switches, dropdowns, checkboxes and settings rows are announced once, with their state.
   *  Download progress and status messages are announced without repeating.
   *  Apps that share a system ID now follow your speed lock and appear in Recent speech.
*  **Privacy**:
   *  Recent speech stays off once you turn it off and can't be opened while the phone is locked.
   *  Android backup no longer restores settings; use the app's own backup file.
*  **Fixes**:
   *  Reading apps no longer get stuck after an error or when the sleep timer stops speech.
   *  A broken backup file no longer wipes your settings or pronunciations.
   *  Clearing the audio cache really clears it.
   *  The screen no longer gets stuck after a Quick Settings change or a failed start.
   *  Less memory used when the phone is short of it.
   *  Voice previews use your phone's own language variant, like US English, even when units such as Celsius are set in Regional preferences.

## 1.1

*   **Clearer sound**: Optional clarity boost for phone speakers and noisy places, an even-loudness option, and volume up to 200% without crackling. Short silences before speech are trimmed, so it starts sooner.
*   **Your own speed, pitch and volume**: Set them for Gemini TTS as a whole, for each language, and for each app. You can also keep apps from changing them.
*   **Voice presets**: Save your favourite setup and switch between presets from a Quick Settings tile.
*   **Easier reading**: Optional clean-up of chat and Markdown text, codes and one-time passwords read digit by digit, Indian lakh and crore numbers, digit grouping, shorter web links, and words like CamelCase split up. Fancy Unicode letters and long rows of repeated emoji are read sensibly.
*   **Better pronunciations**: Rules can match whole words or anywhere, follow case, apply to one language, or use patterns. Import and export NVDA dictionary files, search your rules, and try a phrase before saving.
*   **Sleep timer**: Reading apps stop after 15 to 60 minutes. TalkBack keeps talking.
*   **Recent speech**: Optional Quick Settings tile to hear the last few things again slowly, spell them, or copy them. Nothing is saved to storage.
*   **Backup**: Save all your settings and pronunciations to a file and restore them later.
*   **Settings**: Reorganised into clear sections.

## 1.0

*   **Speech engine**: Use Google's on-device GenAI voices with TalkBack, book readers and any app that speaks. Nothing leaves your phone.
*   **Languages**: 21 languages. Each one downloads by itself in the background the first time an app reads it (you can turn that off), and the Languages tab shows which ones Google can speak right now. Your chosen voice is used in all of them, and text in another language is still read by a GenAI voice.
*   **Reading styles**: Standard, Audiobook, Calm, News, Quick, or your own Custom speed, pitch and pauses. One style applies everywhere.
*   **Speed and pitch**: Follows the speed and pitch each app asks for, from very slow to very fast.
*   **Quick start**: The voice is ready before the first sentence, and phrases you hear often start instantly. Saved phrases are cleared when Google updates its voices.
*   **Pronunciations**: Teach it how to say words, names and abbreviations.
*   **Works right away**: The GenAI voice is used even if you only pick Gemini TTS in Android's text-to-speech settings, without opening the app.
*   **Accessibility**: Built for TalkBack, with clear labels and headings throughout.
