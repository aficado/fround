package com.example.musicapp

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.musicapp.ui.theme.MusicAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmptyScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyScreenIsDisplayed() {
        composeRule.setContent {
            MusicAppTheme {
                EmptyScreen()
            }
        }
        composeRule.waitForIdle()
    }
}
