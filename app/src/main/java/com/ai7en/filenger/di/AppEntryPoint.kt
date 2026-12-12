package com.ai7en.filenger.di

import com.ai7en.filenger.data.ConnectionDao
import com.ai7en.filenger.data.FolderCompare
import com.ai7en.filenger.data.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Доступ к зависимостям из мест, которые Hilt сам не создаёт: фоновая работа WorkManager. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun settings(): SettingsRepository
    fun connections(): ConnectionDao
    fun compare(): FolderCompare
}
