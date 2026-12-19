package com.yertaypert.foodrescue.di

import com.yertaypert.foodrescue.data.remote.GeoapifyApi
import com.yertaypert.foodrescue.data.remote.PhotonApi
import com.yertaypert.foodrescue.data.remote.RecipeApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Photon

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Geoapify

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private fun retrofitBuilder(baseUrl: String) = Retrofit.Builder()
        .baseUrl(baseUrl)
        .addConverterFactory(GsonConverterFactory.create())

    @Provides
    @Singleton
    @Photon
    fun providePhotonRetrofit(): Retrofit = retrofitBuilder("https://photon.komoot.io/")
        .client(OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build())
        .build()

    @Provides
    @Singleton
    fun providePhotonApi(@Photon retrofit: Retrofit): PhotonApi =
        retrofit.create(PhotonApi::class.java)

    @Provides
    @Singleton
    @Geoapify
    fun provideGeoapifyRetrofit(): Retrofit = retrofitBuilder("https://api.geoapify.com/").build()

    @Provides
    @Singleton
    fun provideGeoapifyApi(@Geoapify retrofit: Retrofit): GeoapifyApi =
        retrofit.create(GeoapifyApi::class.java)

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit = retrofitBuilder("https://dummyjson.com/").build()

    @Provides
    @Singleton
    fun provideRecipeApi(retrofit: Retrofit): RecipeApi {
        return retrofit.create(RecipeApi::class.java)
    }
}
