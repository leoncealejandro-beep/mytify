package com.example.di

import com.example.data.remote.YouTubeApiService
import com.example.data.repository.MusicRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://www.googleapis.com/"
    private const val YOUTUBE_API_KEY = "TU_API_KEY_AQUI" // ⚠️ REEMPLAZAR

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideYouTubeApiService(retrofit: Retrofit): YouTubeApiService {
        return retrofit.create(YouTubeApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideMusicRepository(
        apiService: YouTubeApiService,
        musicDao: com.example.data.database.MusicDao // Importa tu DAO existente
    ): MusicRepository {
        return MusicRepository(apiService, musicDao, YOUTUBE_API_KEY)
    }
}