package com.yertaypert.foodrescue.data.location

import com.google.gson.Gson
import com.yertaypert.foodrescue.domain.location.AddressMatcher
import com.yertaypert.foodrescue.domain.location.Street
import com.yertaypert.foodrescue.domain.location.StreetDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlmatyStreets @Inject constructor() {
    private val matcher by lazy {
        val stream = checkNotNull(javaClass.getResourceAsStream("/almaty-streets.json"))
        val streets = stream.bufferedReader().use { Gson().fromJson(it, Array<Street>::class.java) }
        AddressMatcher(StreetDictionary(streets.toList()))
    }

    suspend fun matcher(): AddressMatcher = withContext(Dispatchers.IO) { matcher }
}
