package com.yertaypert.foodrescue.di

import android.content.Context
import androidx.room.Room
import com.yertaypert.foodrescue.data.local.AddressDao
import com.yertaypert.foodrescue.data.local.AddressDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AddressDatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AddressDatabase =
        Room.databaseBuilder(context, AddressDatabase::class.java, "address_search.db").build()

    @Provides
    fun addresses(database: AddressDatabase): AddressDao = database.addresses()
}
