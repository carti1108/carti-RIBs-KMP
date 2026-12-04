package com.carti.ribs.channel

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.coroutines.resume

/**
 * 앱당 하나인 코어 쪽 채널(`docs/wire-format.md` "채널"·"화면 수명").
 * 화면 id를 발급하고 화면 id 트리를 관리하며, 셸에서 온 액션을 그 화면에 넘긴다. 셸로 보낼 메시지는 [send]로 내보낸다.
 *
 * 화면 트리:
 * - 화면은 활성([ChannelScreen.setActive])이고 배치됐을([ChannelScreen.placeAtRoot], [ChannelScreen.placeIn]) 때 `mount`한다.
 *   부모 아래 배치한 화면은 부모가 올라가 있을 때만 올라간다. 부모가 올라가면 기다리던 자식을 만든 순서대로 올린다.
 * - 화면이 내려가면 자식부터 깊은 순서로 `unmount`한다. 다른 자리로 옮기면 `unmount` 뒤 새 자리로 `mount`한다.
 * - 다시 올라가면 같은 id로 `mount`하고 마지막 상태를 바로 뒤에 `render`로 보낸다.
 * - 슬롯 이름은 검사하지 않는다. 부모 계약이 선언한 슬롯인지는 셸의 생성 스토어가 본다.
 *
 * 액션과 render:
 * - 올라가 있지 않은 화면의 액션은 버린다.
 * - 액션 하나를 처리하는 동안 생긴 `render`는 화면마다 마지막 상태 하나만 처리가 끝난 뒤 보낸다(다른 화면 포함).
 *   `mount`·`unmount`는 바로 보낸다. 그 사이에 화면이 내려가면 그 `render`는 보내지 않는다. 처리 밖(코루틴 등)에서 부른 `render`는 바로 보낸다.
 * - 액션 처리가 예외로 끝나도 그때까지 모인 `render`는 보낸 뒤 예외를 다시 던진다. `render`는 상태 전체 스냅숏이라
 *   셸 화면이 코어가 마지막으로 그린 상태와 어긋나지 않게 한다.
 * - 재진입: 셸에 보내는 중이나 액션을 처리하는 중에 [receive]로 온 액션은 형식·디코딩만 바로 검사하고(틀리면 그 자리에서 예외),
 *   처리는 큐에 넣었다가 바깥 작업이 끝난 뒤 들어온 순서대로 한다. 그 사이 화면이 내려가면 버린다. 액션마다 모인 `render`를 보낸 뒤 다음 액션을 처리한다.
 *
 * 셸 기능 호출([call], ADR-0023):
 * - 요청마다 새 id(`r1`, `r2`…)로 `request`를 보내고 같은 id의 `response`를 기다린다. 모르는 id와 두 번째 `response`는 버린다.
 * - 호출한 코루틴이 취소되면 그 자리에서 끝나고 나중에 온 `response`는 버린다. 셸에 취소를 알리는 메시지는 없다.
 * - 코어는 시간 제한을 두지 않는다. 기다릴 시간은 호출하는 쪽이 `withTimeout`으로 정한다(ADR-0017).
 *
 * 한 스레드(메인)에서만 쓴다(ADR-0005). 셸은 [receive]를 UI 스레드에서 부른다.
 */
public class WireChannel(private val send: (String) -> Unit) {
    /** 닫지 않은 화면. 만든 순서다. 자식을 다시 올리는 순서가 된다. */
    private val screens = linkedMapOf<String, ChannelScreen<*>>()

    /** 올라간 화면과 올라갈 때의 자리. */
    private val mounted = mutableMapOf<String, Placement>()
    private var nextId = 1
    private var pendingRenders: LinkedHashMap<String, JsonElement>? = null

    /** 셸에 보내는 중이거나 액션을 처리하는 중이면 0보다 크다. 그동안 온 액션은 [pendingDeliveries]에서 기다린다. */
    private var busyDepth = 0
    private val pendingDeliveries = ArrayDeque<Delivery>()

    /** 응답을 기다리는 셸 기능 호출. 키는 요청 id다. */
    private val pendingCalls = mutableMapOf<String, CancellableContinuation<ShellResult>>()
    private var nextRequest = 1

    /**
     * 화면 하나를 만든다. 아직 `mount`를 보내지 않는다. 활성이 되고 배치되면 올라간다.
     * 셸에서 온 그 화면의 액션은 [actions]로 디코딩해 [onAction]에 넘긴다.
     */
    public fun <S, A> screen(
        feature: String,
        state: SerializationStrategy<S>,
        actions: DeserializationStrategy<A>,
        onAction: (A) -> Unit,
    ): ChannelScreen<S> {
        require(feature.isNotBlank()) { "feature must not be blank" }
        val screenId = (nextId++).toString()
        val screen = ChannelScreen(this, screenId, feature, state) { json ->
            val action = Wire.decodeFromJsonElement(actions, json)
            ({ onAction(action) })
        }
        screens[screenId] = screen
        return screen
    }

    /**
     * 셸에서 온 메시지 하나를 처리한다.
     * @throws WireDecodingException 메시지나 액션 값이 wire 규칙에 맞지 않거나, 셸이 보낼 수 없는 `op`일 때.
     */
    public fun receive(message: String) {
        val decoded = try {
            ChannelMessage.decode(message)
        } catch (error: WireDecodingException) {
            if (dropUnreadableResponse(message, error)) return
            throw error
        }
        when (decoded) {
            is ChannelMessage.Action -> enqueue(decoded)
            is ChannelMessage.Response -> pendingCalls.remove(decoded.requestId)?.resume(decoded.result)
            else -> throw WireDecodingException("$.op: shell cannot send ${decoded::class.simpleName}")
        }
    }

    /**
     * 셸 기능 [method]를 부르고 셸의 `response`를 기다린다.
     * 셸이 결과를 만들지 못했거나 그 결과를 읽을 수 없으면 [ShellTransportException]. 취소는 `CancellationException`이다.
     */
    public suspend fun <A, R, E> call(capability: ShellCapability, method: ShellMethod<A, R, E>, args: A): ShellCallResult<R, E> {
        require(capability.methods.any { it === method }) { "method '${method.name}' is not a method of shell capability '${capability.name}'" }
        val encodedArgs = Wire.encodeToJsonElement(method.args, args)
        check(encodedArgs is JsonObject) { "arguments of '${method.name}' must encode to an object" }
        val requestId = "r${nextRequest++}"
        val result = suspendCancellableCoroutine { continuation ->
            pendingCalls[requestId] = continuation
            continuation.invokeOnCancellation { pendingCalls.remove(requestId) }
            try {
                emit(ChannelMessage.Request(requestId, capability.name, method.name, encodedArgs))
            } catch (error: Throwable) {
                pendingCalls.remove(requestId)
                throw error
            }
        }
        return when (result) {
            is ShellResult.Success -> ShellCallResult.Success(readResult("value") { method.decodeValue(result.value) })
            is ShellResult.Failure -> ShellCallResult.Failure(readResult("error") { Wire.decodeFromJsonElement(method.errors, result.error) })
            is ShellResult.Transport -> throw ShellTransportException(result.message)
        }
    }

    /** `result`를 읽을 수 없는 `response`(모르는 결과 `kind` 등)는 그 호출의 전송 오류로 끝내고 버린다. */
    private fun dropUnreadableResponse(text: String, error: WireDecodingException): Boolean {
        val json = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return false
        if ((json["op"] as? JsonPrimitive)?.content != "response") return false
        val requestId = (json["requestId"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return false
        pendingCalls.remove(requestId)?.resume(ShellResult.Transport("unreadable response: ${error.message}"))
        return true
    }

    internal fun isMounted(screenId: String): Boolean = screenId in mounted

    /** 화면의 활성·배치가 바뀌었을 때 부른다. 올라가야 하면 올리고, 내려가야 하면 자식부터 내린다. */
    internal fun update(screen: ChannelScreen<*>) {
        val target = screen.requestedPlacement?.takeIf { it.parentId == null || it.parentId in mounted }
        val current = mounted[screen.screenId]
        if (current == target) return
        if (current != null) unmountSubtree(screen.screenId)
        if (target != null) mount(screen, target)
    }

    internal fun close(screen: ChannelScreen<*>) {
        if (screens.remove(screen.screenId) == null) return
        if (screen.screenId in mounted) unmountSubtree(screen.screenId)
    }

    internal fun render(screenId: String, state: JsonElement) {
        check(screenId in mounted) { "Screen $screenId is not mounted" }
        val pending = pendingRenders
        if (pending == null) {
            emit(ChannelMessage.Render(screenId, state))
        } else {
            pending.remove(screenId)
            pending[screenId] = state
        }
    }

    private fun mount(screen: ChannelScreen<*>, placement: Placement) {
        mounted[screen.screenId] = placement
        emit(ChannelMessage.Mount(screen.screenId, screen.feature, placement.parentId, placement.slot))
        screen.lastState?.let { render(screen.screenId, it) }
        screens.values
            .filter { it.requestedPlacement?.parentId == screen.screenId && it.screenId !in mounted }
            .forEach(::update)
    }

    private fun unmountSubtree(screenId: String) {
        mounted.filterValues { it.parentId == screenId }.keys
            .sortedBy { it.toInt() }
            .forEach(::unmountSubtree)
        mounted.remove(screenId)
        pendingRenders?.remove(screenId)
        emit(ChannelMessage.Unmount(screenId))
    }

    /** 액션 값을 지금 디코딩해 형식 오류는 바로 던지고, 처리는 큐에 넣는다. */
    private fun enqueue(message: ChannelMessage.Action) {
        val screen = screens[message.screenId]?.takeIf { it.screenId in mounted } ?: return
        pendingDeliveries.addLast(Delivery(message.screenId, screen.prepare(message.action)))
        drainIfIdle()
    }

    /** 바깥 작업이 없을 때만 큐를 비운다. 처리 중에 들어온 액션은 같은 루프에서 차례로 처리한다. */
    private fun drainIfIdle() {
        if (busyDepth > 0) return
        busyDepth++
        try {
            while (pendingDeliveries.isNotEmpty()) {
                val delivery = pendingDeliveries.removeFirst()
                if (delivery.screenId !in mounted || delivery.screenId !in screens) continue
                deliver(delivery)
            }
        } finally {
            busyDepth--
        }
    }

    private fun deliver(delivery: Delivery) {
        pendingRenders = LinkedHashMap()
        try {
            delivery.handle()
        } finally {
            val renders = checkNotNull(pendingRenders)
            pendingRenders = null
            renders.forEach { (screenId, state) -> emit(ChannelMessage.Render(screenId, state)) }
        }
    }

    /** 셸에 보내는 동안 셸이 [receive]를 불러도(재진입) 액션 처리는 보낸 뒤로 미룬다. */
    private fun emit(message: ChannelMessage) {
        busyDepth++
        try {
            send(ChannelMessage.encode(message))
        } finally {
            busyDepth--
        }
        drainIfIdle()
    }

    private class Delivery(val screenId: String, val handle: () -> Unit)
}

private inline fun <T> readResult(field: String, read: () -> T): T = try {
    read()
} catch (error: SerializationException) {
    throw ShellTransportException("unreadable response $field: ${error.message}")
}

@Suppress("UNCHECKED_CAST")
private fun <R> ShellMethod<*, R, *>.decodeValue(value: JsonElement): R =
    if (returnsNothing) Unit as R else Wire.decodeFromJsonElement(returns, value)

/** 화면이 놓인 자리. 부모가 없으면 맨 위 화면이다. */
internal data class Placement(val parentId: String?, val slot: String?)

/**
 * [WireChannel.screen]으로 만든 화면 하나. 두 가지가 모두 맞을 때 `mount`한다.
 * - 활성: 인터랙터가 활성일 때 `setActive(true)`, `willResignActive`에서 `setActive(false)`.
 * - 배치: 맨 위 화면은 [placeAtRoot], 부모가 자식을 보여 줄 때 [placeIn], 뗄 때 [removeFromParent].
 *
 * 다 쓰면 [close]한다. 닫은 화면은 다시 쓸 수 없다.
 */
public class ChannelScreen<S> internal constructor(
    private val channel: WireChannel,
    public val screenId: String,
    internal val feature: String,
    private val stateSerializer: SerializationStrategy<S>,
    private val decodeAction: (JsonElement) -> () -> Unit,
) {
    private var placement: Placement? = null
    private var closed = false

    /** 마지막으로 render한 상태. 다시 올라갈 때 보낸다. */
    internal var lastState: JsonElement? = null
        private set

    public var isActive: Boolean = false
        private set

    /** 셸이 이 화면을 알고 있는지. `mount`를 보낸 뒤부터 `unmount`를 보내기 전까지 true다. */
    public val isMounted: Boolean get() = channel.isMounted(screenId)

    /** 활성이고 배치됐을 때의 자리. */
    internal val requestedPlacement: Placement? get() = if (isActive) placement else null

    /** 인터랙터 활성 여부. 배치된 화면이면 `mount`·`unmount`가 따라 나간다. */
    public fun setActive(active: Boolean) {
        checkOpen()
        if (isActive == active) return
        isActive = active
        channel.update(this)
    }

    /** 부모 없는 맨 위 화면으로 둔다. */
    public fun placeAtRoot() {
        setPlacement(Placement(parentId = null, slot = null))
    }

    /** 부모 화면([parentId])의 [slot]에 둔다. 슬롯 이름은 부모 계약이 선언한 이름(`WireSchema.Feature.slots`)이다. */
    public fun placeIn(parentId: String, slot: String) {
        require(parentId != screenId) { "Screen $screenId cannot be placed in itself" }
        setPlacement(Placement(parentId, slot))
    }

    /** 자리에서 뺀다. 올라가 있었으면 자식과 함께 `unmount`한다. */
    public fun removeFromParent() {
        setPlacement(null)
    }

    /**
     * 상태 전체 스냅숏을 보낸다. 액션을 처리하는 중이면 그 액션이 끝날 때 마지막 상태만 보낸다.
     * 올라가 있지 않으면 기억했다가 올라갈 때 보낸다. [close] 뒤에 부르면 계약 위반이다.
     */
    public fun render(state: S) {
        checkOpen()
        val json = Wire.encodeToJsonElement(stateSerializer, state)
        lastState = json
        if (isMounted) channel.render(screenId, json)
    }

    /** 화면을 닫는다. 올라가 있었으면 자식과 함께 `unmount`한다. 두 번 불러도 한 번만 보낸다. */
    public fun close() {
        if (closed) return
        closed = true
        channel.close(this)
    }

    /** 액션 값을 디코딩해 처리할 일을 돌려준다. 값이 계약에 맞지 않으면 여기서 [WireDecodingException]. */
    internal fun prepare(action: JsonElement): () -> Unit = decodeAction(action)

    private fun setPlacement(placement: Placement?) {
        checkOpen()
        if (this.placement == placement) return
        this.placement = placement
        channel.update(this)
    }

    private fun checkOpen() = check(!closed) { "Screen $screenId is closed" }
}
