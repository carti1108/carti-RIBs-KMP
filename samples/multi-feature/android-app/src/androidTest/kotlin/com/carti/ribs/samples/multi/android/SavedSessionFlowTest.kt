package com.carti.ribs.samples.multi.android

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 로그인한 이름을 Keystore 저장소에 두고 다시 실행하면 로그인을 건너뛴다(ADR-0017). */
@RunWith(AndroidJUnit4::class)
class SavedSessionFlowTest {
    @get:Rule(order = 0)
    val clearSession = ClearSavedSessionRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Test
    fun relaunchAfterLoginSkipsLoginUntilLogout() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag(Tags.NAME_FIELD).performTextInput("carti")
            compose.onNodeWithTag(Tags.LOGIN_BUTTON).performClick()
            compose.onNodeWithTag(Tags.WELCOME_LABEL).assertTextEquals("carti님의 할 일")
        }

        // 액티비티를 닫으면 ViewModel과 RIB 트리도 내려간다. 다시 띄우면 저장소에서 이름을 읽는다.
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil { compose.onAllNodesWithTag(Tags.WELCOME_LABEL).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(Tags.WELCOME_LABEL).assertTextEquals("carti님의 할 일")
            compose.onNodeWithTag(Tags.SETTINGS_BUTTON).performClick()
            compose.onNodeWithTag(Tags.LOGOUT_BUTTON).performClick()
            compose.onNodeWithTag(Tags.LOGIN_BUTTON).assertExists()
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil { compose.onAllNodesWithTag(Tags.LOGIN_BUTTON).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
