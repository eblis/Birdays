package com.eblis.whenwasit.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.ui.edit.EditForm
import com.eblis.whenwasit.ui.edit.EditScreen
import com.eblis.whenwasit.ui.theme.BirdaysTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

// Compose test input needs an Android version Robolectric fully emulates
@Config(sdk = [35])
@RunWith(AndroidJUnit4::class)
class EditScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun saveIsEnabledOnceNameAndDateAreSet() {
        var form by mutableStateOf(EditForm(loaded = true, isNew = true, date = LocalDate.of(1990, 6, 18), label = "Birthday"))
        compose.setContent {
            BirdaysTheme {
                EditScreen(
                    form = form, categories = emptyList(), onBack = {}, onChange = { form = it(form) },
                    onNameChange = { form = form.copy(name = it, nameTouched = true) }, onPickContact = {}, onSave = {},
                )
            }
        }
        compose.onNodeWithContentDescription("OK").assertIsNotEnabled()
        compose.onNodeWithText("Name").performTextInput("Ana")
        compose.onNodeWithContentDescription("OK").assertIsEnabled()
        // new records offer importing from Contacts
        compose.onNodeWithText("Add from contacts").assertExists()
    }
}



@Config(sdk = [35])
@RunWith(AndroidJUnit4::class)
class YearUnknownCheckboxTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tappingTheTextTogglesTheCheckbox() {
        var form by mutableStateOf(EditForm(loaded = true, isNew = false, name = "Ana", date = LocalDate.of(1990, 2, 10), label = "Birthday"))
        compose.setContent {
            BirdaysTheme {
                EditScreen(form = form, categories = emptyList(), onBack = {}, onChange = { form = it(form) }, onNameChange = {}, onPickContact = {}, onSave = {})
            }
        }
        compose.onNodeWithText("I don't know year").performClick()
        org.junit.Assert.assertTrue(form.yearUnknown)
        compose.onNodeWithText("I don't know year").performClick()
        org.junit.Assert.assertFalse(form.yearUnknown)
    }
}

@Config(sdk = [35])
@RunWith(AndroidJUnit4::class)
class UnknownYearDatePickerTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun datePickerHidesTheYear() {
        val form = EditForm(loaded = true, isNew = false, name = "Ana", date = LocalDate.of(1990, 2, 10), yearUnknown = true, label = "Birthday")
        compose.setContent {
            BirdaysTheme {
                EditScreen(form = form, categories = emptyList(), onBack = {}, onChange = {}, onNameChange = {}, onPickContact = {}, onSave = {})
            }
        }
        compose.onNodeWithText("Pick date").performClick()
        compose.onAllNodesWithText("2000", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("1990", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("February", substring = true).onFirst().assertExists()
    }
}
