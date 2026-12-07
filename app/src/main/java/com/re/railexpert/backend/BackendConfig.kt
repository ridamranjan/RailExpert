package com.re.railexpert.backend

import com.re.railexpert.BuildConfig
import com.re.railexpert.backend.api.RailKitApi
import com.re.railexpert.backend.api.PnrApi
import com.re.railexpert.backend.api.TrackApi
import com.re.railexpert.backend.api.SeatApi
import com.re.railexpert.backend.api.StationBoardApi
import com.re.railexpert.backend.api.OtherFeaturesApi
import com.re.railexpert.backend.api.FareApi
import java.net.URI

internal object BackendConfig {
    private val adapter = BuildConfig.PNR_BACKEND_URL.takeIf { it.isNotBlank() }?.let(::URI)
    private val directToken = BuildConfig.RAILKIT_TOKEN.takeIf { it.isNotBlank() }
    private val directOrigin = directToken?.let { URI(BuildConfig.RAILKIT_API_URL) }
    val pnr: PnrApi? = directOrigin?.let { PnrApi(it.resolve("/api/v1/pnr/").toURL(), directToken) }
        ?: adapter?.let { PnrApi(it.resolve("/pnr").toURL()) }
    val track: TrackApi? = directOrigin?.let { TrackApi(it, directToken) } ?: adapter?.let { TrackApi(it) }
    val seats: SeatApi? = track?.let(::SeatApi)
    val stationBoard: StationBoardApi? = track?.let(::StationBoardApi)
    val otherFeatures: OtherFeaturesApi? = track?.let(::OtherFeaturesApi)
    val fares: FareApi? = track?.let(::FareApi)

    val railKit: RailKitApi? = BuildConfig.RAILKIT_API_URL
        .takeIf { it.isNotBlank() }
        ?.let { RailKitApi(URI(it)) }
}
