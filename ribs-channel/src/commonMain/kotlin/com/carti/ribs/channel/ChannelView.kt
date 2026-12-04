package com.carti.ribs.channel

import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy

/**
 * RIB 뷰 계약을 채널 화면([ChannelScreen])으로 구현하는 기반(ADR-0026). 다른 언어 셸(iOS·macOS Swift 등)이 그리는 RIB 뷰는
 * 공유 코드에서 이 클래스를 상속해 `XxxViewContract`를 구현하고, `Dependency.makeXxxView()`가 돌려준다.
 *
 * - 활성: 뷰 계약의 `listener` setter에서 `setActive(listener != null)`을 부른다. 리스너는 인터랙터 활성 구간에만 붙으므로
 *   화면도 그 구간에만 올라간다. 리스너가 없는 뷰(예: 루트)는 `init`에서 `setActive(true)`를 부른다.
 * - 배치: 부모 뷰의 `ViewControllable` 메서드(`showXxx`·`hideXxx`)가 [showChild]·[hideChild]를 부른다.
 *   맨 위 화면은 [ChannelViewHost]가 놓는다.
 * - 액션: 셸에서 온 액션은 [onAction]으로 와서, 구현이 리스너 메서드로 바꾼다.
 *
 * 숨긴 뷰는 화면을 닫으므로 다시 보일 수 없다. 다시 붙일 때는 Builder로 새로 만든다.
 * 뷰를 닫으면 그 뷰가 [showChild]로 보인 자식 뷰도 함께 닫는다. 부모 뷰를 버리면 그 아래 RIB 트리도 버리기 때문이다
 * (예: 로그아웃이 LoggedIn을 트리째 떼면 목록·상세 뷰를 따로 숨기지 않는다). 다른 부모로 옮긴 자식은 옛 부모와 함께 닫지 않는다.
 * 한 스레드(메인)에서만 쓴다.
 */
public abstract class ChannelView<S, A>(
    channel: WireChannel,
    feature: String,
    state: SerializationStrategy<S>,
    actions: DeserializationStrategy<A>,
) : ViewControllable {
    @Suppress("LeakingThis")
    public val screen: ChannelScreen<S> = channel.screen(feature, state, actions) { onAction(it) }

    /** 이 뷰가 [showChild]로 보이고 아직 숨기지 않은 자식 뷰. 이 뷰를 닫을 때 함께 닫는다. */
    private val children = mutableListOf<ChannelView<*, *>>()
    private var parent: ChannelView<*, *>? = null

    /** 셸에서 온 이 화면의 액션. 화면이 올라가 있을 때만 온다. */
    protected abstract fun onAction(action: A)

    protected fun setActive(active: Boolean) {
        screen.setActive(active)
    }

    /** 상태 전체를 보낸다. 올라가 있지 않으면 기억했다가 올라갈 때 보낸다. */
    protected fun renderState(state: S) {
        screen.render(state)
    }

    /** 자식 뷰를 이 화면의 [slot]에 둔다. 슬롯은 이 계약이 선언한 이름(`WireSchema.Feature.slots`)이다. */
    protected fun showChild(child: ViewControllable, slot: String) {
        val view = channelView(child)
        view.screen.placeIn(screen.screenId, slot)
        if (view.parent !== this) {
            view.parent?.children?.remove(view)
            view.parent = this
            children += view
        }
    }

    /** 자식 뷰를 빼고 그 화면과 그 아래 자식 뷰를 닫는다. */
    protected fun hideChild(child: ViewControllable) {
        channelView(child).closeTree()
    }

    /** 자식 뷰부터 닫고 이 화면을 닫는다. 화면이 내려갈 때 `unmount`는 자식부터 깊은 순서로 나간다. */
    internal fun closeTree() {
        parent?.children?.remove(this)
        parent = null
        children.toList().forEach { it.closeTree() }
        screen.close()
    }
}

/** 맨 위 화면 자리. `LaunchRouter.launch(ChannelViewHost)`·`Router.mount(ChannelViewHost)`에 넘긴다. 숨기면 화면을 닫는다. */
public object ChannelViewHost : ViewHost<ViewControllable> {
    override fun show(view: ViewControllable) {
        channelView(view).screen.placeAtRoot()
    }

    override fun hide(view: ViewControllable) {
        channelView(view).closeTree()
    }
}

private fun channelView(view: ViewControllable): ChannelView<*, *> {
    require(view is ChannelView<*, *>) { "${view::class.simpleName} is not a ChannelView; a channel screen can only hold channel views" }
    return view
}
