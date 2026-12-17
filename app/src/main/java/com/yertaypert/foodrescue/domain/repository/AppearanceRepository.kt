package com.yertaypert.foodrescue.domain.repository

import kotlinx.coroutines.flow.StateFlow

enum class Appearance { System, Light, Dark }

interface AppearanceRepository {
    val appearance: StateFlow<Appearance>
    fun select(appearance: Appearance)
}
