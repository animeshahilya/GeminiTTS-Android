package com.animeshahilya.geminitts.data

import android.content.Context
import android.util.Log
import android.util.LruCache
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Remembers synthesized audio for repeated phrases (button labels, "Double-tap to activate"), in
 * memory and on disk. Audio is stored at 1x, so it replays at any speech rate.
 */
class AudioCache private constructor(context: Context) {

    class Clip(val sampleRate: Int, val channels: Int, val pcm: ByteArray) {
        fun isValid(): Boolean = sampleRate in 8_000..192_000 && channels in 1..2 &&
            pcm.isNotEmpty() && pcm.size <= MAX_ENTRY_BYTES && pcm.size % (channels * 2) == 0
    }

    private val dir = File(context.createDeviceProtectedStorageContext().cacheDir, "pcm").apply { mkdirs() }
    private val io = Executors.newSingleThreadExecutor()

    // A clear() invalidates any disk read already in flight; otherwise stale PCM could repopulate RAM.
    @Volatile private var clearing = false
    @Volatile private var clearGeneration = 0

    private val memory = object : LruCache<String, Clip>(MAX_MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Clip) = value.pcm.size
    }

    /** Case matters: "US" and "us" are said differently. */
    fun key(text: String, voiceName: String): String {
        val digest = SHA256.get()!!
        digest.reset()
        digest.update(voiceName.toByteArray(Charsets.UTF_8))
        digest.update(0)
        digest.update(text.toByteArray(Charsets.UTF_8))
        val bytes = digest.digest()
        val chars = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val b = bytes[i].toInt() and 0xFF
            chars[i * 2] = HEX_CHARS[b ushr 4]
            chars[i * 2 + 1] = HEX_CHARS[b and 0x0F]
        }
        return String(chars)
    }

    fun get(key: String): Clip? {
        if (clearing) return null
        memory.get(key)?.let {
            if (it.isValid()) return it
            memory.remove(key)
        }
        val generation = clearGeneration
        val file = File(dir, key)
        if (!file.isFile || file.length() > 8L + MAX_ENTRY_BYTES) {
            if (file.isFile) file.delete()
            return null
        }
        return try {
            val clip = DataInputStream(file.inputStream().buffered()).use { input ->
                val rate = input.readInt()
                val channels = input.readInt()
                val pcm = input.readBytes()
                if (rate !in 8_000..192_000 || channels !in 1..2 || pcm.isEmpty() ||
                    pcm.size > MAX_ENTRY_BYTES || pcm.size % (channels * 2) != 0
                ) {
                    return@use null
                }
                Clip(rate, channels, pcm)
            }
            // A concurrent clear() may have deleted the file and evicted memory while we read.
            if (clearing || clearGeneration != generation) return null
            if (clip == null) {
                file.delete()
                return null
            }
            file.setLastModified(System.currentTimeMillis()) // keeps eviction least-recently-used
            memory.put(key, clip)
            if (clearing || clearGeneration != generation) {
                memory.remove(key)
                return null
            }
            clip
        } catch (e: Exception) {
            Log.w(TAG, "Dropping unreadable cache entry", e)
            file.delete()
            null
        }
    }

    fun put(key: String, clip: Clip) {
        if (clearing || !clip.isValid()) return
        val generation = clearGeneration
        memory.put(key, clip)
        // clear() may have evicted memory between our check and this put.
        if (clearing || clearGeneration != generation) {
            memory.remove(key)
            return
        }
        io.execute {
            if (clearing || clearGeneration != generation) return@execute
            val tmp = File(dir, "$key.tmp")
            try {
                DataOutputStream(tmp.outputStream().buffered()).use { out ->
                    out.writeInt(clip.sampleRate)
                    out.writeInt(clip.channels)
                    out.write(clip.pcm)
                }
                if (!tmp.renameTo(File(dir, key))) tmp.delete()
                trimDisk()
            } catch (e: Exception) {
                tmp.delete()
                Log.w(TAG, "Failed to save cache entry", e)
            }
        }
    }

    private fun trimDisk() {
        val all = dir.listFiles() ?: return
        val files = ArrayList<File>(all.size)
        for (file in all) {
            if (file.name.endsWith(".tmp")) {
                file.delete()
            } else {
                files += file
            }
        }
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_BYTES) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= MAX_DISK_BYTES * 3 / 4) break
            val length = file.length()
            if (file.delete()) total -= length
        }
    }

    fun clear() {
        clearGeneration++
        val generation = clearGeneration
        clearing = true
        memory.evictAll()
        io.execute {
            try {
                dir.listFiles()?.forEach { it.delete() }
            } finally {
                if (clearGeneration == generation) clearing = false
            }
        }
    }

    fun trimMemory() = memory.evictAll()

    /** Number of saved phrases and their size on disk. */
    fun stats(): Pair<Int, Long> {
        val files = dir.listFiles()?.filterNot { it.name.endsWith(".tmp") }.orEmpty()
        return files.size to files.sumOf { it.length() }
    }

    companion object {
        private const val TAG = "AudioCache"
        private const val MAX_MEMORY_BYTES = 8 * 1024 * 1024
        private const val MAX_DISK_BYTES = 64L * 1024 * 1024
        /** About 15 s of 24 kHz mono: long passages would push out hundreds of short UI phrases. */
        const val MAX_ENTRY_BYTES = 24_000 * 2 * 15
        private val HEX_CHARS = "0123456789abcdef".toCharArray()
        private val SHA256 = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }

        @Volatile private var instance: AudioCache? = null

        fun get(context: Context): AudioCache = instance ?: synchronized(this) {
            instance ?: AudioCache(context.applicationContext).also { instance = it }
        }
    }
}
