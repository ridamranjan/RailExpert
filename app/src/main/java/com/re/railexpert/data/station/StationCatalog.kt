package com.re.railexpert.data.station

import android.content.res.AssetManager
import com.re.railexpert.data.NameDirectory
import com.re.railexpert.data.loadNames

internal data class StationEntry(val code: String, val name: String) {
    val label get() = "$name ($code)"
    val canonicalCode get() = if (code == "CSTM") "CSMT" else code
}

internal class StationCatalog(assets: AssetManager) {
    private val directory = NameDirectory(
        loadNames(assets, "railway/station/stations.tsv", ::StationEntry), StationEntry::code, StationEntry::name
    )

    fun byCode(code: String): StationEntry? = directory.byCode(code)
    fun resolve(text: String): StationEntry? = directory.resolve(text)
    fun suggest(text: String): List<StationEntry> = directory.suggest(text)
}
