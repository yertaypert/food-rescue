package com.yertaypert.foodrescue.di

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.yertaypert.foodrescue.BuildConfig
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.yertaypert.foodrescue.data.repository.FirebaseAuthRepositoryImpl
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Single Firebase module mirroring the course's `firebaseModule`:
 * provides the Auth, Firestore, and Analytics singletons.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class FirebaseModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: FirebaseAuthRepositoryImpl
    ): AuthRepository

    companion object {
        @Provides
        @Singleton
        fun provideFirebaseApp(@ApplicationContext context: Context): FirebaseApp {
            if (!BuildConfig.USE_FIREBASE_EMULATOR) return FirebaseApp.getInstance()
            val localOptions = FirebaseOptions.Builder()
                .setProjectId("demo-foodrescue")
                .setApplicationId("1:1234567890:android:1234567890")
                .setApiKey("fake-api-key")
                .build()
            return FirebaseApp.initializeApp(context, localOptions, "foodrescue-emulator")
        }

        @Provides
        @Singleton
        fun provideFirebaseAuth(app: FirebaseApp): FirebaseAuth = FirebaseAuth.getInstance(app).apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) useEmulator(BuildConfig.FIREBASE_EMULATOR_HOST, 9099)
        }

        @Provides
        @Singleton
        fun provideFirestore(app: FirebaseApp): FirebaseFirestore = FirebaseFirestore.getInstance(app).apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) useEmulator(BuildConfig.FIREBASE_EMULATOR_HOST, 8080)
        }

        @Provides
        @Singleton
        fun provideFirebaseMessaging(): FirebaseMessaging = FirebaseMessaging.getInstance()

        @Provides
        @Singleton
        fun provideFirebaseAnalytics(
            @ApplicationContext context: Context
        ): FirebaseAnalytics = FirebaseAnalytics.getInstance(context)
    }
}
