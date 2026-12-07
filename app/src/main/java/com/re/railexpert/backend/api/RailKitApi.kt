package com.re.railexpert.backend.api

import java.net.URI

internal class RailKitApi(val baseUrl: URI) {
    val healthUrl: URI = baseUrl.resolve("/health")
}
