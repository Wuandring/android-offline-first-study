package com.nhom4.offlinefirst.di

import com.nhom4.offlinefirst.core.network.ConnectivityManagerNetworkMonitor
import com.nhom4.offlinefirst.core.network.NetworkMonitor
import com.nhom4.offlinefirst.data.remote.ServerEndpointConfig
import com.nhom4.offlinefirst.data.remote.ServerEndpointStore
import com.nhom4.offlinefirst.data.repository.OfflineFirstTaskRepository
import com.nhom4.offlinefirst.data.sync.SyncScheduler
import com.nhom4.offlinefirst.data.sync.WorkManagerSyncScheduler
import com.nhom4.offlinefirst.domain.repository.TaskRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTaskRepository(impl: OfflineFirstTaskRepository): TaskRepository

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(impl: ConnectivityManagerNetworkMonitor): NetworkMonitor

    @Binds
    @Singleton
    abstract fun bindSyncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler

    @Binds
    @Singleton
    abstract fun bindServerEndpointConfig(impl: ServerEndpointStore): ServerEndpointConfig
}
