package com.carti.ribs.channel

import com.carti.ribs.ActionListener
import com.carti.ribs.SlotView
import com.carti.ribs.StateView
import com.carti.ribs.ViewControllable
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy

/**
 * 어떤 [StateView] 계약이든 채널 화면으로 구현한다(ADR-0027). 계약의 상태·액션 타입이 그대로 wire 타입이다.
 * [actions]가 설정된 동안(인터랙터 활성 구간) 화면이 활성이고, 셸에서 온 액션은 그대로 [actions]로 넘긴다.
 * 예: `override fun makeLoggedOutView(): LoggedOutViewContract = StateChannelView(channel, "LoggedOut", LoggedOutViewState.serializer(), LoggedOutViewAction.serializer())`.
 */
public open class StateChannelView<S, A>(
    channel: WireChannel,
    feature: String,
    stateSerializer: SerializationStrategy<S>,
    actionSerializer: DeserializationStrategy<A>,
) : ChannelView<S, A>(channel, feature, stateSerializer, actionSerializer), StateView<S, A> {
    override var actions: ActionListener<A>? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun render(state: S) {
        renderState(state)
    }

    override fun onAction(action: A) {
        actions?.onAction(action)
    }
}

/** 자식 슬롯이 있는 계약([SlotView])의 채널 화면. 슬롯 enum의 이름이 wire `mount.slot`과 스키마 `slots`다. */
public open class SlotChannelView<S, A, Slot : Enum<Slot>>(
    channel: WireChannel,
    feature: String,
    stateSerializer: SerializationStrategy<S>,
    actionSerializer: DeserializationStrategy<A>,
) : StateChannelView<S, A>(channel, feature, stateSerializer, actionSerializer), SlotView<S, A, Slot> {
    override fun show(child: ViewControllable, slot: Slot) {
        showChild(child, slot.name)
    }

    override fun hide(child: ViewControllable) {
        hideChild(child)
    }
}
