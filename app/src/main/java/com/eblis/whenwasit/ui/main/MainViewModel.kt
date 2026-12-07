package com.eblis.whenwasit.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eblis.whenwasit.data.BirthdayRepository
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.model.FamousPerson
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.data.settings.AppSettings
import com.eblis.whenwasit.data.settings.StartPage
import com.eblis.whenwasit.domain.BirthdayMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.MonthDay

data class MainUiState(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val query: String = "",
    val month: List<Person> = emptyList(),
    val all: List<Person> = emptyList(),
    val famous: List<FamousPerson> = emptyList(),
    val displayedAge: DisplayedAge = DisplayedAge.CURRENT,
    val startPage: StartPage = StartPage.ALL,
    val bannerAds: Boolean = false,
)

class MainViewModel(
    private val repository: BirthdayRepository,
    settings: AppSettings,
    private val famousBornOn: (LocalDate) -> List<FamousPerson>,
    /** Deletions confirmed when the screen closes must still run. */
    private val appScope: CoroutineScope,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val today = MutableStateFlow(LocalDate.now())

    /** Removed from the lists but not yet from the database, so they can be restored with Undo. */
    private val pendingDeletes = MutableStateFlow<Set<Long>>(emptySet())

    val state: StateFlow<MainUiState> =
        combine(repository.persons, settings.settings, query, pendingDeletes, today) { persons, s, q, pending, day ->
            val sorted = persons
                .filter { it.id !in pending && it.matches(q) }
                .sortedWith(compareBy<Person> { MonthDay.from(it.date) }.thenBy { it.name.lowercase() })
            MainUiState(
                loaded = true,
                today = day,
                query = q,
                month = sorted.filter { BirthdayMath.isInMonthOf(it.date, day) },
                all = sorted,
                famous = famousBornOn(day),
                displayedAge = s.displayedAge,
                startPage = s.startPage,
                bannerAds = s.bannerAds,
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    /** Called when the screen is shown again, in case the day changed meanwhile. */
    fun refreshDay() {
        today.value = LocalDate.now()
    }

    fun hide(id: Long) = pendingDeletes.update { it + id }

    fun undoDelete(id: Long) = pendingDeletes.update { it - id }

    fun confirmDelete(id: Long) {
        if (id !in pendingDeletes.value) return
        appScope.launch {
            repository.delete(id)
            pendingDeletes.update { it - id }
        }
    }

    override fun onCleared() {
        // the Undo snackbar can't be answered any more; finish the deletions
        val ids = pendingDeletes.value
        if (ids.isNotEmpty()) appScope.launch { ids.forEach { repository.delete(it) } }
    }

    private fun Person.matches(text: String): Boolean =
        text.isBlank() || name.contains(text.trim(), ignoreCase = true) || category.contains(text.trim(), ignoreCase = true)
}
