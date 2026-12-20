package com.nhom4.offlinefirst.worker

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.impl.WorkManagerImpl
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.nhom4.offlinefirst.data.sync.WorkManagerSyncScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SyncSchedulerTest {
    private lateinit var manager: WorkManager
    private lateinit var scheduler: WorkManagerSyncScheduler

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        manager = WorkManager.getInstance(context)
        scheduler = WorkManagerSyncScheduler(manager)
    }

    @After
    fun teardown() {
        // Closing the database alone leaves the test delegate installed for other suites.
        try {
            WorkManagerTestInitHelper.closeWorkDatabase()
        } finally {
            WorkManagerImpl.setDelegate(null)
        }
    }

    @Test
    fun `offline mutations append work behind the waiting sync`() {
        val name = WorkManagerSyncScheduler.UNIQUE_IMMEDIATE_SYNC
        scheduler.enqueueImmediateSync()
        val first = manager.getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS).single()
        scheduler.enqueueImmediateSync()

        val chain = manager.getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS)
        assertEquals(2, chain.size)
        assertEquals(WorkInfo.State.ENQUEUED, chain.single { it.id == first.id }.state)
        assertEquals(WorkInfo.State.BLOCKED, chain.single { it.id != first.id }.state)
        chain.forEach { assertEquals(NetworkType.CONNECTED, it.constraints.requiredNetworkType) }
    }

    @Test
    fun `repeated startup keeps the original 15 minute network constrained work`() {
        val name = WorkManagerSyncScheduler.UNIQUE_PERIODIC_SYNC
        scheduler.schedulePeriodicSync()
        val first = manager.getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS).single()
        scheduler.schedulePeriodicSync()

        val work = manager.getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS).single()
        assertEquals(first.id, work.id)
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
        assertEquals(TimeUnit.MINUTES.toMillis(15), work.periodicityInfo?.repeatIntervalMillis)
    }
}
