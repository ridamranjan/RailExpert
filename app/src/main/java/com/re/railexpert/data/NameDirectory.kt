package com.re.railexpert.data

import android.content.res.AssetManager
import java.util.Locale

/** A small offline index shared by train and station lookup. Identifiers stay as strings. */
internal class NameDirectory<T>(
    entries: List<T>,
    private val identifier: (T) -> String,
    private val name: (T) -> String
) {
    private data class Indexed<T>(val entry: T, val code: String, val name: String)

    private val ordered = entries.map { Indexed(it, normalize(identifier(it)), normalize(name(it))) }
        .sortedBy { it.name }
    private val byCode = ordered.associateBy { it.code }

    fun byCode(code: String): T? = byCode[normalize(code)]?.entry

    fun resolve(text: String): T? {
        val query = normalize(text)
        if (query.isEmpty()) return null
        byCode[query]?.let { return it.entry }
        val matches = ordered.filter {
            it.name == query || "${it.name} (${it.code})" == query || "${it.code} · ${it.name}" == query
        }
        return matches.singleOrNull()?.entry
    }

    fun suggest(text: String, limit: Int = 6): List<T> {
        val query = normalize(text)
        if (query.isEmpty() || limit <= 0) return emptyList()
        val exact = mutableListOf<T>()
        val prefix = mutableListOf<T>()
        val contains = mutableListOf<T>()
        for (row in ordered) {
            val bucket = when {
                row.code == query || row.name == query -> exact
                row.code.startsWith(query) || row.name.startsWith(query) -> prefix
                query in row.code || query in row.name -> contains
                else -> continue
            }
            if (bucket.size < limit) bucket += row.entry
        }
        // Prefer an exact identifier when it also happens to be another entry's name.
        val codeMatch = byCode[query]?.entry
        val ranked = if (codeMatch == null) exact + prefix + contains
            else listOf(codeMatch) + exact.filter { identifier(it) != identifier(codeMatch) } + prefix + contains
        return ranked.take(limit)
    }

    private fun normalize(value: String): String = value.trim().lowercase(Locale.ROOT)
}

internal fun <T> loadNames(assets: AssetManager, path: String, factory: (String, String) -> T): List<T> =
    assets.open(path).bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.filter(String::isNotBlank).map { row ->
            val separator = row.indexOf('	')
            check(separator > 0 && separator < row.lastIndex) { "Malformed railway catalog row in $path" }
            factory(row.substring(0, separator), row.substring(separator + 1))
        }.toList()
    }
