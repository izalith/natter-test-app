package org.example.model

import kotlinx.serialization.Serializable

@Serializable
data class Product(
    val name: String,
    val description: String,
    val price: Double,
    val colors: List<String>? = null
)
