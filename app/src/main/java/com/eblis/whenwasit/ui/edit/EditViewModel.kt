package com.eblis.whenwasit.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eblis.whenwasit.data.BirthdayRepository
import com.eblis.whenwasit.data.contacts.ContactsImporter
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.Person
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EditForm(
    val loaded: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val date: LocalDate? = null,
    val yearUnknown: Boolean = false,
    val phone: String = "",
    val email: String = "",
    val label: String = "",
    val category: String = "",
    val contactId: Long? = null,
    val nameTouched: Boolean = false,
) {
    val nameError: Boolean get() = nameTouched && name.isBlank()

    /** A date in the future is only allowed when the year isn't known. */
    fun dateError(today: LocalDate = LocalDate.now()): Boolean = date != null && !yearUnknown && date.isAfter(today)

    fun canSave(today: LocalDate = LocalDate.now()): Boolean = name.isNotBlank() && date != null && !dateError(today)

    /** The date to store: without a known year it uses the placeholder year, like contacts do. */
    fun dateToSave(): LocalDate? = date?.let { if (yearUnknown) it.withYear(Person.DEFAULT_YEAR) else it }
}

/**
 * Adds a new person (recordId = 0) or edits an existing one.
 */
class EditViewModel(
    private val recordId: Long,
    private val repository: BirthdayRepository,
    private val contacts: ContactsImporter,
    private val defaultLabel: String,
    /** Always suggested, e.g. "Friends" and "Family". */
    defaultCategories: List<String> = emptyList(),
) : ViewModel() {

    private var original: Person? = null
    private val _form = MutableStateFlow(EditForm(loaded = recordId == Person.NEW_ID, label = defaultLabel))
    val form: StateFlow<EditForm> = _form.asStateFlow()

    val categories: StateFlow<List<String>> = repository.categories
        .map { saved -> (saved + defaultCategories).distinctBy { it.lowercase() }.sortedBy { it.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, defaultCategories)

    /** Set when the record doesn't exist (any more). */
    val missing = MutableStateFlow(false)

    init {
        if (recordId != Person.NEW_ID) {
            viewModelScope.launch {
                val person = repository.get(recordId)
                if (person == null) {
                    missing.value = true
                    return@launch
                }
                original = person
                _form.value = EditForm(
                    loaded = true, isNew = false, name = person.name, date = person.date, yearUnknown = person.yearUnknown,
                    phone = person.phoneNumber, email = person.email, label = person.anniversaryLabel,
                    category = person.category, contactId = person.contactId,
                )
            }
        }
    }

    fun update(change: (EditForm) -> EditForm) = _form.update(change)

    fun setName(value: String) = update { it.copy(name = value, nameTouched = true) }

    /** Fills the form from a contact picked in the Contacts app. */
    fun fillFromContact(uri: android.net.Uri) {
        viewModelScope.launch {
            val details = contacts.details(uri) ?: return@launch
            update {
                it.copy(
                    name = details.name.ifEmpty { it.name },
                    phone = details.phone.ifEmpty { it.phone },
                    email = details.email.ifEmpty { it.email },
                    contactId = details.contactId,
                    nameTouched = true,
                )
            }
        }
    }

    /** Saves and calls [onSaved]; does nothing when the form isn't valid. */
    fun save(onSaved: () -> Unit) {
        val f = _form.value
        if (!f.canSave()) {
            update { it.copy(nameTouched = true) }
            return
        }
        viewModelScope.launch {
            val base = original
            if (base == null) {
                repository.add(
                    Person(
                        contactId = f.contactId, name = f.name.trim(), date = f.dateToSave()!!, yearUnknown = f.yearUnknown,
                        phoneNumber = f.phone.trim(), email = f.email.trim(),
                        anniversaryLabel = f.label.trim().ifEmpty { defaultLabel },
                        anniversaryType = AnniversaryType.BIRTHDAY, category = f.category.trim(),
                    ),
                )
            } else {
                repository.update(
                    base.copy(
                        name = f.name.trim(), date = f.dateToSave()!!, yearUnknown = f.yearUnknown,
                        phoneNumber = f.phone.trim(), email = f.email.trim(),
                        anniversaryLabel = f.label.trim().ifEmpty { base.anniversaryLabel },
                        category = f.category.trim(),
                    ),
                )
            }
            onSaved()
        }
    }
}
