package com.kevdev.klima.di

import android.content.Context
import androidx.room.Room
import com.kevdev.klima.BuildConfig
import com.kevdev.klima.data.local.ForecastCacheStore
import com.kevdev.klima.data.local.KlimaDatabase
import com.kevdev.klima.data.local.RoomForecastCache
import com.kevdev.klima.data.local.SettingsStore
import com.kevdev.klima.data.remote.adapters.MetNorwayAdapter
import com.kevdev.klima.data.remote.adapters.OpenMeteoEcmwfAdapter
import com.kevdev.klima.data.remote.adapters.OpenMeteoGfsAdapter
import com.kevdev.klima.data.remote.adapters.WeatherApiAdapter
import com.kevdev.klima.data.remote.network.HttpFetcher
import com.kevdev.klima.data.remote.network.OkHttpFetcher
import com.kevdev.klima.data.repository.ForecastRepository
import com.kevdev.klima.domain.adapter.WeatherSourceAdapter
import com.kevdev.klima.domain.usecase.ComputeConsensusUseCase

/**
 * Manual dependency container. Replacing a provider only requires changing this list.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    private val httpFetcher: HttpFetcher = OkHttpFetcher()

    val adapters: List<WeatherSourceAdapter> = listOf(
        OpenMeteoEcmwfAdapter(httpFetcher),
        MetNorwayAdapter(httpFetcher),
        WeatherApiAdapter(httpFetcher, apiKey = BuildConfig.WEATHER_API_KEY),
        OpenMeteoGfsAdapter(httpFetcher),
    )

    private val database: KlimaDatabase by lazy {
        Room.databaseBuilder(appContext, KlimaDatabase::class.java, KlimaDatabase.NAME).build()
    }

    private val cache: ForecastCacheStore by lazy {
        RoomForecastCache(database.forecastDao())
    }

    val forecastRepository: ForecastRepository by lazy {
        ForecastRepository(adapters = adapters, cache = cache)
    }

    val computeConsensus: ComputeConsensusUseCase by lazy { ComputeConsensusUseCase() }

    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
}
