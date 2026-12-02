package com.carti.ribs.channel

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.JsonElement

/**
 * 앱당 하나인 코어 쪽 채널(carti-RIBs-Swift ADR-0037, `Sources/RIBsChannel`과 같은 동작).
 * 화면을 `screenId`로 등록하고, 셸에서 온 액션을 그 화면에 넘긴다. 셸로 보낼 메시지는 [send]로 내보낸다.
 *
 * - `mount` 전이나 `unmount` 뒤에 온 그 id의 액션은 버린다.
 * - 액션 하나를 처리하는 동안 생긴 `render`는 화면마다 마지막 상태 하나만 처리가 끝난 뒤 보낸다(다른 화면 포함).
 *   그 사이에 화면이 내려가면 그 `render`는 보내지 않는다. 처리 밖(코루틴 등)에서 부른 `render`는 바로 보낸다.
 * - 액션 처리가 예외로 끝나도 그때까지 모인 `render`는 보낸 뒤 예외를 다시 던진다. `render`는 상태 전체 스냅숏이라
 *   셸 화면이 코어가 마지막으로 그린 상태와 어긋나지 않게 한다.
 * - 셸 기능 요청(`request`/`response`)은 아직 다루지 않는다. 받은 `response`는 버린다(이슈 #11에서 연결).
 *
 * 한 스레드(메인)에서만 쓴다(ADR-0005). 셸은 [receive]를 UI 스레드에서 부른다.
 */
public class WireChannel(private val send: (String) -> Unit) {
    private val screens = mutableMapOf<String, Registered<*>>()
    private var nextId = 1
    private var pendingRenders: LinkedHashMap<String, JsonElement>? = null

    /** 화면 하나를 등록하고 `mount`를 보낸다. 셸에서 온 그 화면의 액션은 [actions]로 디코딩해 [onAction]에 넘긴다. */
    public fun <S, A> mount(
        feature: String,
        state: SerializationStrategy<S>,
        actions: DeserializationStrategy<A>,
        parentId: String? = null,
        slot: String? = null,
        onAction: (A) -> Unit,
    ): ChannelScreen<S> {
        require(feature.isNotBlank()) { "feature must not be blank" }
        val screenId = (nextId++).toString()
        val screen = ChannelScreen(this, screenId, state)
        screens[screenId] = Registered(actions, onAction)
        emit(ChannelMessage.Mount(screenId, feature, parentId, slot))
        return screen
    }

    /**
     * 셸에서 온 메시지 하나를 처리한다.
     * @throws WireDecodingException 메시지나 액션 값이 wire 규칙에 맞지 않거나, 셸이 보낼 수 없는 `op`일 때.
     */
    public fun receive(message: String) {
        when (val decoded = ChannelMessage.decode(message)) {
            is ChannelMessage.Action -> deliver(decoded)
            is ChannelMessage.Response -> Unit
            else -> throw WireDecodingException("$.op: shell cannot send ${decoded::class.simpleName}")
        }
    }

    private fun deliver(message: ChannelMessage.Action) {
        val screen = screens[message.screenId] ?: return
        check(pendingRenders == null) { "receive() must not be called while an action is being handled" }
        pendingRenders = LinkedHashMap()
        try {
            screen.handle(message.action)
        } finally {
            val renders = checkNotNull(pendingRenders)
            pendingRenders = null
            renders.forEach { (screenId, state) -> emit(ChannelMessage.Render(screenId, state)) }
        }
    }

    internal fun render(screenId: String, state: JsonElement) {
        check(screenId in screens) { "Screen $screenId rendered after unmount" }
        val pending = pendingRenders
        if (pending == null) {
            emit(ChannelMessage.Render(screenId, state))
        } else {
            pending.remove(screenId)
            pending[screenId] = state
        }
    }

    internal fun unmount(screenId: String) {
        if (screens.remove(screenId) == null) return
        pendingRenders?.remove(screenId)
        emit(ChannelMessage.Unmount(screenId))
    }

    private fun emit(message: ChannelMessage) = send(ChannelMessage.encode(message))

    private class Registered<A>(
        private val actions: DeserializationStrategy<A>,
        private val onAction: (A) -> Unit,
    ) {
        fun handle(action: JsonElement) = onAction(Wire.decodeFromJsonElement(actions, action))
    }
}

/** [WireChannel.mount]로 등록한 화면. 상태를 [render]로 보내고, 화면이 내려가면 [unmount]한다. */
public class ChannelScreen<S> internal constructor(
    private val channel: WireChannel,
    public val screenId: String,
    private val state: SerializationStrategy<S>,
) {
    /** 상태 전체 스냅숏을 보낸다. [unmount] 뒤에 부르면 계약 위반이다. */
    public fun render(state: S) {
        channel.render(screenId, Wire.encodeToJsonElement(this.state, state))
    }

    /** `unmount`를 보내고 등록을 지운다. 두 번 불러도 한 번만 보낸다. */
    public fun unmount() {
        channel.unmount(screenId)
    }
}
