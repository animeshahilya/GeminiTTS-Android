# Changelog

## Unreleased

*   **Identity & preview**: Rebranded the app to Starling TTS (while preserving upgrades cleanly for existing users), expanded the built-in test area with multi-sample language test passages and a "Next sample" button, and synced the sample text automatically when picking a test language.
*   **Multilingual switching**: Added automatic script-based language switching when text mixes writing systems (for example English inside Hindi or Russian), keeping brackets, URLs and Japanese kanji phrases grouped together, along with per-script default language pickers and smooth sample-rate transition handling.
*   **Speed & controls**: Added an optional turbo speed unlock (raising base speed up to 6x and combined output up to 8x), optional boosting of TalkBack and app speech-rate scaling (100% becomes 150%, 200% becomes 300%), and an exact percentage/multiplier typing dialog on speed, pitch and volume controls.
*   **Punctuation, SSML & chunking**: Added a "Speak all punctuation" option, a toggle for literal vs interpreted SSML (while skipping blocking audio tags), and independent toggles to split speech on line breaks, sentence boundaries (including closing quotes), or short 130-character chunks for faster first sound.
*   **Feedback & memory**: Forwarded word-by-word progress highlights back to reading apps accurately across trimmed pauses, speed changes and language switches, and released idle background engine memory under severe memory pressure.
*   **Interface**: Split the crowded home and settings screens into one file per tab and settings section. Navigation titles and shared slider descriptions now live in string resources, and the expandable test panel is announced as a button to TalkBack.
*   **Reliability**: Engine failures and the sleep timer now always finish the utterance so reading apps don't get stuck. Waveform DSP keeps its timing at extreme rate/pitch pairs, and the audio cache cannot resurrect a clip after "clear".
*   **Privacy**: The Recent speech tile no longer re-enables capture after you turn it off, and both entry points hide speech recorded before you opened the viewer. Only text about to be spoken is recorded.
*   **Reading & settings**: OTP/PIN codes attached with `:` or `-`, Indian decimal amounts, lowercase `lakh` shorthand, and restored language tags with underscores are handled correctly. Short words like "Hi." no longer swallow sentence pauses, and pronunciation regexes cannot inject text at zero-width matches. TalkBack announces switches, checkboxes and radio rows once, with their state.
*   **Screen reader polish**: Dropdowns announce the selected option, voice previews announce speaking/idle state, completed language downloads are announced without reading every progress tick, and the text-processing preview is a live region. Dialog drafts survive rotation, and the Sleep timer summary updates when the timer expires. Settings rows are announced as buttons with their state, and the remaining screen copy has moved into string resources so the interface can be translated.
*   **Privacy & data safety**: Android auto-backup no longer restores the Recent speech opt-in. Recent speech cannot be replayed or copied while the phone is locked or capture is off, and only speech that actually played is recorded. The sleep timer now applies even when a caller's identity cannot be resolved. Imports are capped and validated before replacing settings, so a malformed backup cannot silently wipe your dictionary.
*   **Interface review**: Quick Settings changes and TTS start-up failures no longer leave the screen stuck in the wrong state; speech has a timeout if the engine never calls back, and Stop cannot be overtaken by a queued utterance. Recent speech and app-picker rows now have proper TalkBack labels, dropdowns keep their menu role, editor dialogs survive rotation, and the sleep-timer summary stops ticking once the timer expires. Repeated identical confirmations now each show a snackbar, and a stale dismissal cannot hide a newer message.
*   **Stability**: Backups are applied only after every value validates. Text, dictionary rules, symbol lists and regex repeat counts are bounded so a hostile or malformed client cannot pin a synthesis thread. Stop no longer holds a lock across a remote engine call, the wake lock survives overlapping requests, and huge utterances have a piece/time budget. Speech queued while the engine starts is cancelled by Stop, failed TTS initialisation clears the stuck UI, and clipboard failures are reported instead of crashing. Remote speech-engine calls now have hard timeouts on daemon workers, connection state is per-connection so a stale callback cannot mark a dead engine ready, warm-up cannot monopolise the synthesis lock, and Quick Settings tile changes are reflected immediately in the app.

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
