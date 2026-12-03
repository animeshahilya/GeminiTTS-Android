package com.animeshahilya.geminitts.data

import com.animeshahilya.geminitts.audio.ClarityPreset

/**
 * Backup & restore for user settings, per-language/app overrides, presets, and dictionary rules,
 * plus NVDA `.dic` import/export. Device-local bookkeeping (downloaded voice list, engine version,
 * seen apps, active sleep timer, recent speech toggle) is intentionally never exported or imported.
 */
object BackupRestore {

    const val BACKUP_VERSION = 1
    const val MAX_IMPORT_CHARS = 5 * 1024 * 1024
    const val MAX_RULES = 500
    const val MAX_PRESETS = 50
    const val MAX_OVERRIDES = 100
    const val MAX_PROFILES = 100
    const val MAX_SCRIPT_LANGUAGES = 64

    private fun checkCount(size: Int, max: Int, label: String) {
        require(size <= max) { "Too many $label in this file (max $max)." }
    }

    fun exportBackupJson(prefs: TtsPrefs): String {
        val custom = prefs.customStyle
        val root = linkedMapOf<String, Any?>(
            "version" to BACKUP_VERSION,
            "voiceId" to prefs.voiceId,
            "cacheEnabled" to prefs.cacheEnabled,
            "autoDownload" to prefs.autoDownload,
            "styleId" to prefs.styleId,
            "customStyle" to linkedMapOf(
                "speed" to custom.speed,
                "pitch" to custom.pitch,
                "sentencePauseMs" to custom.sentencePauseMs,
                "paragraphPauseMs" to custom.paragraphPauseMs
            ),
            "baseSpeed" to prefs.baseSpeed,
            "basePitch" to prefs.basePitch,
            "volumePercent" to prefs.volumePercent,
            "unlockHigherRate" to prefs.unlockHigherRate,
            "boostCallerRateScale" to prefs.boostCallerRateScale,
            "lockSpeed" to prefs.lockSpeed,
            "lockPitch" to prefs.lockPitch,
            "lockVolume" to prefs.lockVolume,
            "clarity" to prefs.clarityPreset.id,
            "leveler" to prefs.levelerEnabled,
            "trimSilence" to prefs.trimSilence,
            "scriptAutoSwitch" to prefs.scriptAutoSwitch,
            "scriptLanguages" to prefs.scriptLanguages,
            "textOptions" to prefs.textOptions.toMap(),
            "languageOverrides" to prefs.languageOverrides.values.map { it.toMap() },
            "appProfiles" to prefs.appProfiles.values.map { it.toMap() },
            "presets" to prefs.presets.map { it.toMap() },
            "dictionary" to prefs.rules.map { it.toMap() }
        )
        return JsonCodec.stringify(root, pretty = true)
    }

    data class ImportResult(val ruleCount: Int, val skippedRules: Int)

    /** Restores a JSON backup and returns restored and skipped dictionary rule counts. */
    fun importBackupJson(prefs: TtsPrefs, raw: String): ImportResult {
        require(raw.length <= MAX_IMPORT_CHARS) { "Backup file exceeds 5 MB limit." }
        val cleaned = raw.removePrefix("\uFEFF")
        val root = JsonCodec.parseObject(cleaned) ?: throw IllegalArgumentException("Unreadable JSON backup file.")

        // Collect writes first: a validation failure must not leave settings half-restored.
        val pending = ArrayList<() -> Unit>()
        if ("voiceId" in root) pending += { prefs.voiceId = root["voiceId"]?.toString()?.takeIf { it.isNotBlank() }?.let(::voiceId) }
        if ("cacheEnabled" in root) pending += { prefs.cacheEnabled = root.bool("cacheEnabled", prefs.cacheEnabled) }
        if ("autoDownload" in root) pending += { prefs.autoDownload = root.bool("autoDownload", prefs.autoDownload) }
        if ("styleId" in root) pending += { prefs.styleId = ReadingStyle.sanitizeId(root.str("styleId", ReadingStyle.STANDARD)) }

        @Suppress("UNCHECKED_CAST")
        (root["customStyle"] as? Map<String, Any?>)?.let { cs ->
            pending += {
                val cur = prefs.customStyle
                prefs.customStyle = ReadingStyle.custom(
                    cs.float("speed", cur.speed),
                    cs.float("pitch", cur.pitch),
                    cs.int("sentencePauseMs", cur.sentencePauseMs),
                    cs.int("paragraphPauseMs", cur.paragraphPauseMs)
                )
            }
        }

        if ("unlockHigherRate" in root) pending += { prefs.unlockHigherRate = root.bool("unlockHigherRate", prefs.unlockHigherRate) }
        if ("boostCallerRateScale" in root) pending += { prefs.boostCallerRateScale = root.bool("boostCallerRateScale", prefs.boostCallerRateScale) }
        if ("baseSpeed" in root) pending += { prefs.baseSpeed = root.float("baseSpeed", prefs.baseSpeed) }
        if ("basePitch" in root) pending += { prefs.basePitch = root.float("basePitch", prefs.basePitch) }
        if ("volumePercent" in root) pending += { prefs.volumePercent = root.int("volumePercent", prefs.volumePercent) }
        if ("lockSpeed" in root) pending += { prefs.lockSpeed = root.bool("lockSpeed", prefs.lockSpeed) }
        if ("lockPitch" in root) pending += { prefs.lockPitch = root.bool("lockPitch", prefs.lockPitch) }
        if ("lockVolume" in root) pending += { prefs.lockVolume = root.bool("lockVolume", prefs.lockVolume) }
        if ("clarity" in root) pending += { prefs.clarityPreset = ClarityPreset.fromId(root.str("clarity", prefs.clarityPreset.id)) }
        if ("leveler" in root) pending += { prefs.levelerEnabled = root.bool("leveler", prefs.levelerEnabled) }
        if ("trimSilence" in root) pending += { prefs.trimSilence = root.bool("trimSilence", prefs.trimSilence) }
        if ("scriptAutoSwitch" in root) pending += { prefs.scriptAutoSwitch = root.bool("scriptAutoSwitch", prefs.scriptAutoSwitch) }

        @Suppress("UNCHECKED_CAST")
        (root["scriptLanguages"] as? Map<String, Any?>)?.let { langs ->
            checkCount(langs.size, MAX_SCRIPT_LANGUAGES, "script languages")
            val cleaned = LinkedHashMap<String, String>()
            for ((script, tag) in langs) {
                val s = script.trim().uppercase().take(32)
                val t = tag?.toString()?.trim().orEmpty().take(32)
                if (s.isNotEmpty() && t.isNotEmpty()) cleaned[s] = t
            }
            pending += { prefs.scriptLanguages = cleaned }
        }

        @Suppress("UNCHECKED_CAST")
        (root["textOptions"] as? Map<String, Any?>)?.let { opts ->
            pending += { prefs.textOptions = TextOptions.fromMap(opts) }
        }

        // Validate every collection before writing anything, so a malformed backup cannot
        // leave the user's existing settings silently replaced with empty collections.
        val overrides = (root["languageOverrides"] as? List<*>)?.let { arr ->
            checkCount(arr.size, MAX_OVERRIDES, "language overrides")
            val parsed = LanguageOverride.parseMap(arr)
            require(parsed.size == arr.size) { "Some language overrides in this file are invalid." }
            parsed
        }
        val profiles = (root["appProfiles"] as? List<*>)?.let { arr ->
            checkCount(arr.size, MAX_PROFILES, "app profiles")
            val parsed = AppProfile.parseMap(arr)
            require(parsed.size == arr.size) { "Some app profiles in this file are invalid." }
            parsed
        }
        val presets = (root["presets"] as? List<*>)?.let { arr ->
            checkCount(arr.size, MAX_PRESETS, "presets")
            val parsed = VoicePreset.parseList(arr)
            require(parsed.size == arr.size) { "Some presets in this file are invalid." }
            parsed
        }
        var ruleCount = prefs.rules.size
        var skippedRules = 0
        val rules = (root["dictionary"] as? List<*>)?.let { arr ->
            checkCount(arr.size, MAX_RULES, "dictionary rules")
            val parsed = ArrayList<DictionaryRule>()
            for (item in arr) {
                @Suppress("UNCHECKED_CAST")
                val rule = (item as? Map<String, Any?>)?.let(DictionaryRule::fromMap)
                if (rule != null && rule.isValid()) parsed += rule else skippedRules++
            }
            require(parsed.isNotEmpty() || arr.isEmpty()) { "No valid dictionary rules in this file." }
            ruleCount = parsed.size
            parsed
        }

        pending.forEach { it() }
        if (overrides != null) prefs.languageOverrides = overrides
        if (profiles != null) prefs.appProfiles = profiles
        if (presets != null) prefs.presets = presets
        if (rules != null) prefs.rules = rules
        return ImportResult(ruleCount, skippedRules)
    }

    /**
     * Parses NVDA `.dic` tab-separated lines (`pattern\treplacement\tcaseSensitive\ttype`).
     * Types: `0` = anywhere/substring (`wholeWord=false`), `1` = regex, `2` = whole word (`wholeWord=true`).
     */
    fun parseNvdaDic(raw: String, language: String = ""): List<DictionaryRule> {
        require(raw.length <= MAX_IMPORT_CHARS) { "Dictionary file exceeds 5 MB limit." }
        val rules = ArrayList<DictionaryRule>()
        for (line in raw.removePrefix("\uFEFF").lineSequence()) {
            if (line.isBlank() || line.trimStart().startsWith('#')) continue
            val parts = line.split('\t')
            if (parts.size < 2) continue
            val pattern = parts[0]
            if (pattern.isEmpty()) continue
            val replacement = parts[1]
            val caseSensitive = parts.getOrNull(2)?.trim() == "1"
            val type = parts.getOrNull(3)?.trim()?.toIntOrNull() ?: 0
            val isRegex = type == 1
            val wholeWord = type == 2
            val rule = DictionaryRule(
                pattern = pattern,
                replacement = replacement,
                isRegex = isRegex,
                wholeWord = wholeWord,
                caseSensitive = caseSensitive,
                language = language
            )
            if (rule.isValid()) {
                require(rules.size < MAX_RULES) { "Too many dictionary rules in this file (max $MAX_RULES)." }
                rules += rule
            }
        }
        return rules
    }

    fun formatNvdaDic(rules: List<DictionaryRule>): String = buildString {
        appendLine("# Starling TTS dictionary export (NVDA .dic compatible)")
        for (r in rules) {
            if (r.isCharacter) continue // NVDA .dic has no single-character-only category
            val cs = if (r.caseSensitive) "1" else "0"
            val type = when {
                r.isRegex -> "1"
                r.wholeWord -> "2"
                else -> "0"
            }
            append(r.pattern.replace('\t', ' ').replace('\n', ' ').replace('\r', ' '))
            append('\t')
            append(r.replacement.replace('\t', ' ').replace('\n', ' ').replace('\r', ' '))
            append('\t').append(cs)
            append('\t').appendLine(type)
        }
    }
}
