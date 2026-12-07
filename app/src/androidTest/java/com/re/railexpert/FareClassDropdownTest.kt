package com.re.railexpert

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.OptionDropdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FareClassDropdownTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun menuMatchesTheFieldAndTheLastClassRemainsSelectable() {
        val classes = listOf("1A", "2A", "3A", "3E", "SL", "CC", "EC", "2S")
        val selected = mutableStateOf("1A")
        compose.setContent {
            MaterialTheme {
                Row(Modifier.fillMaxWidth().padding(16.dp)) {
                    OptionDropdown("Class", classes, selected.value, { it }, { selected.value = it },
                        modifier = Modifier.weight(1f), menuModifier = Modifier.heightIn(max = 240.dp).testTag("class-menu"))
                    Text("Quota", Modifier.weight(1.25f))
                }
            }
        }

        val field = compose.onNodeWithText("Class")
        val fieldWidth = field.getUnclippedBoundsInRoot().let { it.right - it.left }
        field.performClick()
        val menuBounds = compose.onNodeWithTag("class-menu").getUnclippedBoundsInRoot()
        assertEquals(fieldWidth.value, (menuBounds.right - menuBounds.left).value, 1f)
        assertTrue(menuBounds.bottom - menuBounds.top <= 240.dp)
        compose.onNodeWithText("2S").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("2S", selected.value) }
        assertEquals(fieldWidth, field.getUnclippedBoundsInRoot().let { it.right - it.left })
    }
}
