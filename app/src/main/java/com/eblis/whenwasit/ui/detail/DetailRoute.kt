package com.eblis.whenwasit.ui.detail

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblis.whenwasit.R
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.data.famous.FamousPeople
import com.eblis.whenwasit.data.settings.Settings
import com.eblis.whenwasit.review.ReviewPrompt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * @param onClose leaves this screen (after deleting, or when the record doesn't exist)
 */
@Composable
fun DetailRoute(recordId: Long, onBack: () -> Unit, onEdit: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val container = context.appContainer
    val personFlow = remember(recordId) { container.repository.person(recordId) }
    val person by personFlow.collectAsStateWithLifecycle(initialValue = null)
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())

    LaunchedEffect(recordId) {
        // a notification or widget row for a person that was deleted meanwhile
        if (personFlow.first() == null) {
            Toast.makeText(context, R.string.record_not_found, Toast.LENGTH_SHORT).show()
            onClose()
            return@LaunchedEffect
        }
        // counts detail visits and asks for a Play rating after a while (as before)
        activity?.let {
            val prompt = ReviewPrompt(it)
            prompt.recordVisit()
            prompt.askIfDue(it)
        }
    }

    person?.let { current ->
        val famous = remember(current.date) { FamousPeople.bornOn(context.applicationContext, current.date) }
        DetailScreen(
            person = current,
            displayedAge = settings.displayedAge,
            famous = famous,
            onBack = onBack,
            onEdit = onEdit,
            onDelete = {
                container.appScope.launch { container.repository.delete(current.id) }
                onClose()
            },
        )
    }
}
