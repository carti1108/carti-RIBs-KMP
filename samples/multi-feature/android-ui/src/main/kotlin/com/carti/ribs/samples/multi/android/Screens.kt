package com.carti.ribs.samples.multi.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.carti.ribs.ActionListener
import com.carti.ribs.compose.ComposeRenderable
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewState
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.SignupViewState
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.TodoViewState

// 피처마다 화면 하나. 앱(android-app)과 화면별 데모(android-example)가 같이 쓴다.
// shortcut: 화면 4개를 한 모듈에 둔다. 화면을 Android 모듈로 더 나눌 때 feature/<이름>-ui-android로 옮긴다.

/** 테스트와 화면이 같이 쓰는 태그. iOS accessibilityIdentifier와 이름을 맞췄다. */
object Tags {
    const val NAME_FIELD = "nameField"
    const val LOGIN_BUTTON = "loginButton"
    const val SIGNUP_LINK = "signupLink"
    const val SIGNUP_BUTTON = "signupButton"
    const val CANCEL_BUTTON = "cancelButton"
    const val ERROR_LABEL = "errorLabel"
    const val WELCOME_LABEL = "welcomeLabel"
    const val SETTINGS_BUTTON = "settingsButton"
    const val SETTINGS_USER_LABEL = "settingsUserLabel"
    const val CLOSE_BUTTON = "closeButton"
    const val LOGOUT_BUTTON = "logoutButton"
    const val LOADING_INDICATOR = "loadingIndicator"
    const val RETRY_BUTTON = "retryButton"
    fun todoRow(id: Int): String = "todoRow-$id"
}

// 어댑터(ADR-0011). 피처 계약을 구현하고 상태를 Views.kt의 순수 뷰 인자로 풀어 넘긴다.

class LoginScreen : LoginViewContract, ComposeRenderable {
    override var actions: ActionListener<LoginViewAction>? = null
    private var state by mutableStateOf(LoginViewState())

    override fun render(state: LoginViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = LoginView(
        errorMessage = state.errorMessage,
        onLogin = { actions?.onAction(LoginViewAction.LoginTapped(it)) },
        onSignup = { actions?.onAction(LoginViewAction.SignupTapped) },
    )
}

class SignupScreen : SignupViewContract, ComposeRenderable {
    override var actions: ActionListener<SignupViewAction>? = null
    private var state by mutableStateOf(SignupViewState())

    override fun render(state: SignupViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = SignupView(
        errorMessage = state.errorMessage,
        onSignup = { actions?.onAction(SignupViewAction.SignupTapped(it)) },
        onCancel = { actions?.onAction(SignupViewAction.CancelTapped) },
    )
}

class TodoScreen : TodoViewContract, ComposeRenderable {
    override var actions: ActionListener<TodoViewAction>? = null
    private var state by mutableStateOf(TodoViewState(userName = "", items = emptyArray(), isLoading = false, errorMessage = null, notice = null))

    override fun render(state: TodoViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = TodoView(
        userName = state.userName,
        rows = state.items.map { TodoRow(it.id, it.title, it.isDone) },
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        onToggle = { actions?.onAction(TodoViewAction.ToggleTapped(it)) },
        onRetry = { actions?.onAction(TodoViewAction.RetryTapped) },
        onSettings = { actions?.onAction(TodoViewAction.SettingsTapped) },
    )
}

class SettingsScreen : SettingsViewContract, ComposeRenderable {
    override var actions: ActionListener<SettingsViewAction>? = null
    private var state by mutableStateOf(SettingsViewState(userName = ""))

    override fun render(state: SettingsViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = SettingsView(
        userName = state.userName,
        onLogout = { actions?.onAction(SettingsViewAction.LogoutTapped) },
        onClose = { actions?.onAction(SettingsViewAction.CloseTapped) },
    )
}
