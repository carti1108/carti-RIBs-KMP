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
        channelView(child).screen.placeIn(screen.screenId, slot)
    }

    /** 자식 뷰를 빼고 그 화면을 닫는다. */
    protected fun hideChild(child: ViewControllable) {
        channelView(child).screen.close()
    }
}

/** 맨 위 화면 자리. `LaunchRouter.launch(ChannelViewHost)`·`Router.mount(ChannelViewHost)`에 넘긴다. 숨기면 화면을 닫는다. */
public object ChannelViewHost : ViewHost<ViewControllable> {
    override fun show(view: ViewControllable) {
        channelView(view).screen.placeAtRoot()
    }

    override fun hide(view: ViewControllable) {
        channelView(view).screen.close()
    }
}

private fun channelView(view: ViewControllable): ChannelView<*, *> {
    require(view is ChannelView<*, *>) { "${view::class.simpleName} is not a ChannelView; a channel screen can only hold channel views" }
    return view
}
