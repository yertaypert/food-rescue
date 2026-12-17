package com.yertaypert.foodrescue.di

import com.yertaypert.foodrescue.data.analytics.FirebaseAnalyticsLogger
import com.yertaypert.foodrescue.data.location.AndroidAlmatyAddressLookup
import com.yertaypert.foodrescue.data.location.AndroidLocationProvider
import com.yertaypert.foodrescue.data.location.GeoapifyAddressSearch
import com.yertaypert.foodrescue.data.location.LocalFeedLocationPreferences
import com.yertaypert.foodrescue.data.notifications.FirestoreGiverAlerts
import com.yertaypert.foodrescue.data.notifications.WorkPickupReminderScheduler
import com.yertaypert.foodrescue.data.repository.FavouritesRepositoryImpl
import com.yertaypert.foodrescue.data.repository.FirebasePushTokenRepositoryImpl
import com.yertaypert.foodrescue.data.repository.FirestoreUserProfileRepositoryImpl
import com.yertaypert.foodrescue.data.repository.ListingRepositoryImpl
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.location.AddressSearch
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.location.LocationProvider
import com.yertaypert.foodrescue.domain.notifications.GiverAlerts
import com.yertaypert.foodrescue.domain.notifications.PickupReminderScheduler
import com.yertaypert.foodrescue.domain.repository.FavouritesRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.PushTokenRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import com.yertaypert.foodrescue.domain.repository.NotificationRepository
import com.yertaypert.foodrescue.data.repository.FirestoreNotificationRepository
import com.yertaypert.foodrescue.data.repository.LocalAppearanceRepository
import com.yertaypert.foodrescue.domain.repository.AppearanceRepository
import com.yertaypert.foodrescue.data.repository.FirestorePhotoRepository
import com.yertaypert.foodrescue.domain.repository.PhotoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindPhotos(impl: FirestorePhotoRepository): PhotoRepository

    @Binds @Singleton
    abstract fun bindAppearance(impl: LocalAppearanceRepository): AppearanceRepository

    @Binds @Singleton
    abstract fun bindNotificationRepository(impl: FirestoreNotificationRepository): NotificationRepository

    @Binds @Singleton
    abstract fun bindGiverAlerts(impl: FirestoreGiverAlerts): GiverAlerts

    @Binds @Singleton
    abstract fun bindReminderScheduler(impl: WorkPickupReminderScheduler): PickupReminderScheduler

    @Binds
    @Singleton
    abstract fun bindListingRepository(
        impl: ListingRepositoryImpl
    ): ListingRepository

    @Binds
    @Singleton
    abstract fun bindFavouritesRepository(
        impl: FavouritesRepositoryImpl
    ): FavouritesRepository

    @Binds
    @Singleton
    abstract fun bindLocationProvider(
        impl: AndroidLocationProvider
    ): LocationProvider

    @Binds @Singleton
    abstract fun bindAlmatyAddressLookup(impl: AndroidAlmatyAddressLookup): AlmatyAddressLookup

    @Binds @Singleton
    abstract fun bindAddressSearch(impl: GeoapifyAddressSearch): AddressSearch

    @Binds @Singleton
    abstract fun bindFeedLocationPreferences(impl: LocalFeedLocationPreferences): FeedLocationPreferences

    @Binds
    @Singleton
    abstract fun bindUserProfileRepository(
        impl: FirestoreUserProfileRepositoryImpl
    ): UserProfileRepository

    @Binds
    @Singleton
    abstract fun bindPushTokenRepository(
        impl: FirebasePushTokenRepositoryImpl
    ): PushTokenRepository

    @Binds
    @Singleton
    abstract fun bindAnalyticsLogger(
        impl: FirebaseAnalyticsLogger
    ): AnalyticsLogger
}
