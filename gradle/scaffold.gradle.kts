/*
 * RIB 스캐폴딩. Mac·Windows 모두에서 추가 설치 없이 돈다.
 *
 * ./gradlew newRib -Pname=Profile -Ppackage=com.example.app.profile \
 *     -PkotlinDir=app-shared/src/commonMain/kotlin \
 *     [-PswiftDir=ios/Sources] [-PcomposeDir=android/src/main/kotlin -PcomposePackage=com.example.android]
 *
 * 만드는 파일(이미 있으면 실패하고 아무것도 덮어쓰지 않는다):
 * - <kotlinDir>/<package 경로>/<Name>.kt: 상태·액션·뷰 계약(ADR-0027), Dependency, Listener, Builder, Interactor, Router
 * - <kotlinDir의 commonMain → commonTest>/<package 경로>/<Name>InteractorTest.kt
 * - <swiftDir>/<Name>View.swift (선택): 순수 SwiftUI 뷰. iOS는 채널로 그리므로 어댑터는 채널 앱 화면 switch의 case 하나다(ADR-0021).
 *   연결할 코드는 태스크가 끝날 때 출력한다.
 * - <composeDir>/<composePackage 경로>/<Name>Screen.kt (선택): 순수 뷰와 어댑터(뷰 계약 구현)(ADR-0011).
 * 공유 모듈에는 kotlinx-serialization 플러그인이 있어야 한다. 상태·액션이 그대로 wire 타입이다.
 */

val newRib = tasks.register("newRib") {
    group = "ribs"
    description = "Generates a RIB (Kotlin) with optional SwiftUI and Compose views."
    val name = providers.gradleProperty("name")
    val pkg = providers.gradleProperty("package")
    val kotlinDir = providers.gradleProperty("kotlinDir")
    val swiftDir = providers.gradleProperty("swiftDir")
    val composeDir = providers.gradleProperty("composeDir")
    val composePackage = providers.gradleProperty("composePackage")
    val root = layout.projectDirectory
    doLast {
        val ribName = name.orNull ?: error("-Pname is required (e.g. -Pname=Profile)")
        val packageName = pkg.orNull ?: error("-Ppackage is required (e.g. -Ppackage=com.example.profile)")
        val sourceDir = kotlinDir.orNull ?: error("-PkotlinDir is required (e.g. -PkotlinDir=shared/src/commonMain/kotlin)")
        require(Regex("[A-Z][A-Za-z0-9]*").matches(ribName)) { "-Pname must be PascalCase: $ribName" }
        require(Regex("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*").matches(packageName)) { "Invalid -Ppackage: $packageName" }
        require("commonMain" in sourceDir) { "-PkotlinDir must point at a commonMain source root: $sourceDir" }

        val packagePath = packageName.replace('.', '/')
        val outputs = mutableMapOf(
            root.file("$sourceDir/$packagePath/$ribName.kt").asFile to ribKotlin(ribName, packageName),
            root.file("${sourceDir.replace("commonMain", "commonTest")}/$packagePath/${ribName}InteractorTest.kt").asFile
                to ribTest(ribName, packageName),
        )
        swiftDir.orNull?.let { dir -> outputs[root.file("$dir/${ribName}View.swift").asFile] = ribSwift(ribName) }
        composeDir.orNull?.let { dir ->
            val composePkg = composePackage.orNull ?: error("-PcomposePackage is required with -PcomposeDir")
            outputs[root.file("$dir/${composePkg.replace('.', '/')}/${ribName}Screen.kt").asFile] =
                ribCompose(ribName, packageName, composePkg)
        }

        val existing = outputs.keys.filter { it.exists() }
        require(existing.isEmpty()) { "Refusing to overwrite: ${existing.joinToString()}" }
        outputs.forEach { (file, content) ->
            file.parentFile.mkdirs()
            file.writeText(content)
            println("created ${file.relativeTo(root.asFile)}")
        }
        println("Next: implement ${ribName}Dependency in the parent Component (forward make${ribName}View() up to the platform root dependency), wire ${ribName}Builder in the parent Router.")
        if (swiftDir.isPresent) println(channelWiring(ribName))
    }
}

fun ribKotlin(n: String, pkg: String): String = """
package $pkg

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Dependency
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouter
import kotlinx.serialization.Serializable

/** 화면 상태 한 벌. Interactor가 render로 한 번에 넘긴다. 채널에서는 그대로 wire 타입이다(ADR-0027). */
@Serializable
data class ${n}ViewState(val title: String = "")

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface ${n}ViewAction {
    @Serializable
    data object CloseTapped : ${n}ViewAction
}

/** 뷰 계약(ADR-0027). 플랫폼 뷰나 채널 뷰가 구현한다. 메인 스레드에서만 불린다(ADR-0007). 자식 화면을 붙이면 `SlotView`로 바꾼다. */
typealias ${n}ViewContract = StateView<${n}ViewState, ${n}ViewAction>

/** 부모가 제공해야 하는 것. */
interface ${n}Dependency : Dependency {
    fun make${n}View(): ${n}ViewContract
}

/** 자식 → 부모: 사용자 의도로 표현한다. 라우팅은 부모가 정한다. */
interface ${n}Listener {
    fun didRequestClose$n()
}

class ${n}Builder(dependency: ${n}Dependency) : Builder<${n}Dependency>(dependency) {
    fun build(listener: ${n}Listener): ${n}Router {
        val view = dependency.make${n}View()
        return ${n}Router(${n}Interactor(view, listener), view)
    }
}

class ${n}Interactor(
    presenter: ${n}ViewContract,
    private val listener: ${n}Listener,
) : PresentableInteractor<${n}ViewContract>(presenter) {
    /** Router가 만들어질 때 자신을 넣는다(RIBs-iOS 템플릿과 같음). */
    var router: ${n}Router? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        presenter.render(${n}ViewState(title = "$n"))
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: ${n}ViewAction) {
        when (action) {
            ${n}ViewAction.CloseTapped -> listener.didRequestClose$n()
        }
    }
}

class ${n}Router(interactor: ${n}Interactor, view: ${n}ViewContract) :
    ViewableRouter<${n}Interactor, ${n}ViewContract>(interactor, view) {
    init {
        interactor.router = this
    }
}
""".trimStart()

fun ribTest(n: String, pkg: String): String = """
package $pkg

import com.carti.ribs.ActionListener
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.mount
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// commonTest에 kotlinx-coroutines-test 의존성이 필요하다.
@OptIn(ExperimentalCoroutinesApi::class)
class ${n}InteractorTest {
    @BeforeTest
    fun setUp() {
        RibCoroutinesConfig.dispatchers = SingleTestDispatcher(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        RibCoroutinesConfig.reset()
    }

    @Test
    fun activateShowsTitleAndDeactivateClearsActions() {
        val view = Fake${n}View()
        val router = ${n}Builder(FakeDependency(view)).build(FakeListener())

        val mount = router.mount()
        assertEquals("$n", view.state?.title)

        mount.unmount()
        assertNull(view.actions)
    }

    @Test
    fun closeTapIsForwardedToParent() {
        val view = Fake${n}View()
        val listener = FakeListener()
        ${n}Builder(FakeDependency(view)).build(listener).mount()

        view.actions?.onAction(${n}ViewAction.CloseTapped)

        assertTrue(listener.closeRequested)
    }

    private class Fake${n}View : ${n}ViewContract {
        override var actions: ActionListener<${n}ViewAction>? = null
        var state: ${n}ViewState? = null
        override fun render(state: ${n}ViewState) { this.state = state }
    }

    private class FakeDependency(private val view: ${n}ViewContract) : ${n}Dependency {
        override fun make${n}View(): ${n}ViewContract = view
    }

    private class FakeListener : ${n}Listener {
        var closeRequested = false
        override fun didRequestClose$n() { closeRequested = true }
    }

    private class SingleTestDispatcher(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
        override val Main: CoroutineDispatcher = dispatcher
        override val MainImmediate: CoroutineDispatcher = dispatcher
        override val Default: CoroutineDispatcher = dispatcher
        override val Unconfined: CoroutineDispatcher = dispatcher
    }
}
""".trimStart()

fun ribSwift(n: String): String = """
import SwiftUI

/// ${n} 화면의 순수 뷰. 값과 콜백만 받고 공유 모듈·채널 타입을 모른다(ADR-0011).
/// 채널 앱의 화면 switch가 생성 타입 `${n}ViewState`를 풀어 넘기고, 콜백을 `${n}ViewAction`으로 보낸다.
struct ${n}View: View {
    let title: String
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            Text(title).font(.title2.bold())
            Button("닫기", action: onClose)
        }
        .padding(24)
    }
}

#Preview {
    ${n}View(title: "${n}", onClose: {})
}
""".trimStart()

fun channelWiring(n: String): String = """
iOS channel wiring (ADR-0021, ADR-0027):
  1. Channel app component (Kotlin):
       override fun make${n}View(): ${n}ViewContract =
           StateChannelView(channel, "$n", ${n}ViewState.serializer(), ${n}ViewAction.serializer())
  2. Channel contract schema (Kotlin):
       WireSchema.Feature("$n", ${n}ViewState.serializer().descriptor, ${n}ViewAction.serializer().descriptor)
  3. Regenerate the Swift types, then add a case to the app's ChannelScreenView switch:
       case "$n":
           if let state = try? store.state(of: id, as: ${n}ViewState.self) {
               ${n}View(title: state.title, onClose: { store.send(${n}ViewAction.closeTapped, to: id) })
           }
""".trimEnd()

fun ribCompose(n: String, pkg: String, composePkg: String): String = """
package $composePkg

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.carti.ribs.ActionListener
import com.carti.ribs.compose.ComposeRenderable
import $pkg.${n}ViewAction
import $pkg.${n}ViewContract
import $pkg.${n}ViewState

/** ${n} RIB의 어댑터(ADR-0011). 상태를 [${n}View]에 값으로 넘기고, 입력을 액션으로 보낸다(ADR-0027). */
class ${n}Screen : ${n}ViewContract, ComposeRenderable {
    override var actions: ActionListener<${n}ViewAction>? = null
    private var state: ${n}ViewState by mutableStateOf(${n}ViewState())

    override fun render(state: ${n}ViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = ${n}View(title = state.title, onClose = { actions?.onAction(${n}ViewAction.CloseTapped) })
}

/** ${n} 화면의 순수 뷰. 값과 콜백만 받는다. 더 커지면 별도 파일로 옮긴다. */
@Composable
fun ${n}View(title: String, onClose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title)
        Button(onClick = onClose) { Text("닫기") }
    }
}

@Preview(showBackground = true)
@Composable
private fun ${n}ViewPreview() = ${n}View(title = "${n}", onClose = {})
""".trimStart()
