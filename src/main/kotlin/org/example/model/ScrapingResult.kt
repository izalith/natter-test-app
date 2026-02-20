package org.example.model

import kotlinx.serialization.Serializable

@Serializable
data class ScrapingResult(
    val results: List<Product>,
    val total: Double
)
