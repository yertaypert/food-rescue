package com.yertaypert.foodrescue.data.repository

import android.content.Context
import com.yertaypert.foodrescue.domain.repository.Appearance
import com.yertaypert.foodrescue.domain.repository.AppearanceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class LocalAppearanceRepository @Inject constructor(@ApplicationContext context: Context) : AppearanceRepository {
    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val selected = MutableStateFlow(
        Appearance.entries.find { it.name == preferences.getString("theme", null) } ?: Appearance.System
    )
    override val appearance = selected.asStateFlow()

    override fun select(appearance: Appearance) {
        preferences.edit().putString("theme", appearance.name).apply()
        selected.value = appearance
    }
}
