package com.example.subq_code.data

/**
 * Короткоживущий кэш готовых data:image/...;base64,... для выбранных, но ещё
 * не отправленных фото. После отправки записи удаляются, чтобы base64 не
 * оставался в памяти и не приводил к OOM на устройствах с 3–4 ГБ RAM.
 */
class ImagePayloadCache {
    private val entries = LinkedHashMap<String, String>()

    @Synchronized
    fun put(key: String, dataUri: String) {
        if (key.isNotBlank() && dataUri.isNotBlank()) entries[key] = dataUri
    }

    @Synchronized
    fun get(key: String): String? = entries[key]

    @Synchronized
    fun remove(key: String): String? = entries.remove(key)

    @Synchronized
    fun removeAll(keys: Collection<String>) {
        keys.forEach { entries.remove(it) }
    }

    @Synchronized
    fun clear() = entries.clear()

    @Synchronized
    fun size(): Int = entries.size

    /** Приблизительный объём в байтах: символы base64 в Android String занимают 2 байта. */
    @Synchronized
    fun estimatedBytes(): Long = entries.values.sumOf { it.length.toLong() * 2 }
}
