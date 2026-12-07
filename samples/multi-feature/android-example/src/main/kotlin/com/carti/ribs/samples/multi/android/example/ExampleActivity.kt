package com.carti.ribs.samples.multi.android.example

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carti.ribs.MainThreadChecker
import com.carti.ribs.RibThreadingConfig
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.compose.ComposeRenderable
import com.carti.ribs.compose.ComposeScreenSlot
import com.carti.ribs.compose.RibSlot
import com.carti.ribs.samples.multi.android.LoginScreen
import com.carti.ribs.samples.multi.android.SettingsScreen
import com.carti.ribs.samples.multi.android.SignupScreen
import com.carti.ribs.samples.multi.android.TodoScreen
import com.carti.ribs.samples.multi.example.ExampleHostView
import com.carti.ribs.samples.multi.example.ExampleScreen
import com.carti.ribs.samples.multi.example.ExampleViewFactory
import com.carti.ribs.samples.multi.example.ScreenExample
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.todo.TodoViewContract

/** 앱과 같은 Compose 화면으로 Example 뷰를 만든다. */
private object ExampleViews : ExampleViewFactory {
    override fun makeLoginView(): LoginViewContract = LoginScreen()
    override fun makeSignupView(): SignupViewContract = SignupScreen()
    override fun makeTodoView(): TodoViewContract = TodoScreen()
    override fun makeSettingsView(): SettingsViewContract = SettingsScreen()
}

/** 화면 하나를 담는 자리. */
private class ExampleHostScreen : ExampleHostView, ComposeRenderable {
    private val slot = ComposeScreenSlot()

    override fun show(child: ViewControllable) = slot.show(child)

    override fun hide(child: ViewControllable) = slot.hide(child)

    @Composable
    override fun Content() = RibSlot(slot)
}

/** 화면 회전에도 트리를 유지하고, 화면을 떠날 때 내린다. */
class ExampleViewModel(screen: ExampleScreen) : ViewModel(), ViewHost<ExampleHostView> {
    val windowSlot = ComposeScreenSlot()
    private val example = ScreenExample(screen, ExampleViews, ExampleHostScreen())

    init {
        RibThreadingConfig.mainThreadChecker = LooperMainThreadChecker
        example.start(this)
    }

    override fun show(view: ExampleHostView) = windowSlot.show(view)

    override fun hide(view: ExampleHostView) = windowSlot.hide(view)

    override fun onCleared() {
        example.stop()
    }
}

private object LooperMainThreadChecker : MainThreadChecker {
    override fun isMainThread(): Boolean = Looper.myLooper() == Looper.getMainLooper()
}

/** 런처 별칭(activity-alias)의 `screen` 메타데이터로 띄울 화면을 고른다. */
class ExampleActivity : ComponentActivity() {
    private val viewModel: ExampleViewModel by viewModels {
        viewModelFactory { initializer { ExampleViewModel(requestedScreen()) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface { RibSlot(viewModel.windowSlot) }
            }
        }
    }

    private fun requestedScreen(): ExampleScreen {
        // 별칭으로 열면 intent.component가 별칭이고 componentName은 대상 Activity다. 메타데이터는 별칭에 있다.
        val launched = intent.component ?: componentName
        val info = packageManager.getActivityInfo(launched, PackageManager.GET_META_DATA)
        val name = checkNotNull(info.metaData?.getString(SCREEN_KEY)) { "${launched}에 screen 메타데이터가 없다" }
        return ExampleScreen.valueOf(name)
    }

    private companion object {
        const val SCREEN_KEY = "screen"
    }
}
