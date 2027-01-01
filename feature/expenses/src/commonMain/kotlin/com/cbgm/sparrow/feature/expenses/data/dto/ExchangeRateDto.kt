package com.cbgm.sparrow.feature.expenses.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ExchangeRateDto(
    val date: String,
    val base: String,
    val quote: String,
    val rate: Double
)

@Serializable
internal data class ExchangeRatesCacheDto(
    val date: String,
    val fetchedAtEpochMilliseconds: Long,
    val perEuro: Map<String, Double>
)
