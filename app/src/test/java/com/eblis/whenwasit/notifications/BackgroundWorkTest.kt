package com.eblis.whenwasit.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@Config(sdk = [35])
@RunWith(AndroidJUnit4::class)
class BackgroundWorkTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    private fun state(name: String): WorkInfo.State? =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().singleOrNull { !it.state.isFinished }?.state

    @Test
    fun importJobFollowsTheSetting() {
        BackgroundWork.scheduleContactsImport(context, enabled = true)
        assertEquals(WorkInfo.State.ENQUEUED, state("contacts-import"))
        BackgroundWork.scheduleContactsImport(context, enabled = false)
        assertEquals(null, state("contacts-import"))
    }

    @Test
    fun widgetRefreshIsScheduled() {
        BackgroundWork.scheduleWidgetNewDay(context)
        assertEquals(WorkInfo.State.ENQUEUED, state("widget-new-day"))
    }

    @Test
    fun importWithoutContactsPermissionSucceedsWithoutWork() = runBlocking {
        val result = TestListenableWorkerBuilder<ContactsImportWorker>(context).build().doWork()
        assertTrue(result is ListenableWorker.Result.Success)
    }
}
