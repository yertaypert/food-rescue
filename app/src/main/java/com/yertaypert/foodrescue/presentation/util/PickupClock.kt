package com.yertaypert.foodrescue.presentation.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

fun pickupClock() = flow {
    while (true) {
        emit(System.currentTimeMillis())
        delay(1_000)
    }
}
