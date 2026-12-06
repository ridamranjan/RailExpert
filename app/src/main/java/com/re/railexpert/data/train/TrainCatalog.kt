package com.re.railexpert.data.train

import android.content.res.AssetManager
import com.re.railexpert.data.NameDirectory
import com.re.railexpert.data.loadNames

internal data class TrainEntry(val number: String, val name: String) {
    val label get() = "$number · $name"
}

internal class TrainCatalog(assets: AssetManager) {
    private val directory = NameDirectory(
        loadNames(assets, "railway/train/trains.tsv", ::TrainEntry), TrainEntry::number, TrainEntry::name
    )

    fun byCode(number: String): TrainEntry? = directory.byCode(number)
    fun resolve(text: String): TrainEntry? = directory.resolve(text)
    fun suggest(text: String): List<TrainEntry> = directory.suggest(text)
}
