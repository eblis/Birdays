package com.eblis.whenwasit.ui

import androidx.compose.material3.SnackbarHostState
import com.eblis.whenwasit.ui.main.showDeleted
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoDeleteTest {

    @Test
    fun leavingTheScreenWhileUndoIsShownDeletes() = runTest {
        val snackbar = SnackbarHostState()
        val events = mutableListOf<String>()
        val shown = launch(start = CoroutineStart.UNDISPATCHED) {
            snackbar.showDeleted("Deleted", "Undo", onUndo = { events += "undo" }, onConfirm = { events += "delete" })
        }
        shown.cancel()
        shown.join()
        assertEquals(listOf("delete"), events)
    }

    @Test
    fun undoRestores() = runTest {
        val snackbar = SnackbarHostState()
        val events = mutableListOf<String>()
        val shown = launch(start = CoroutineStart.UNDISPATCHED) {
            snackbar.showDeleted("Deleted", "Undo", onUndo = { events += "undo" }, onConfirm = { events += "delete" })
        }
        snackbar.currentSnackbarData!!.performAction()
        shown.join()
        assertEquals(listOf("undo"), events)
    }
}
