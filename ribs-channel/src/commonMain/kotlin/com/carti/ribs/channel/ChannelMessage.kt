package com.carti.ribs.channel

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 채널 메시지 하나(wire v1 envelope, carti-RIBs-Swift `docs/wire-format.md`). 모든 메시지는 `"v": 1`과 `op`를 가진다.
 *
 * - 받을 때: `v`가 1이 아니거나, 모르는 `op`이거나, 필수 필드가 빠지면 [WireDecodingException]. 모르는 필드는 무시한다.
 * - 선택 필드(`parentId`, `slot`)는 없으면 빼서 보내고, 받을 때 `null`도 없는 것으로 본다.
 * - `state`·`action`·`args`·`result` 안의 값은 [Wire]로 계약 타입과 바꾼다.
 */
public sealed interface ChannelMessage {
    /** 코어 → 셸: 화면 하나가 생겼다. */
    public data class Mount(
        val screenId: String,
        val feature: String,
        val parentId: String? = null,
        val slot: String? = null,
    ) : ChannelMessage

    /** 코어 → 셸: 그 화면의 상태 전체 스냅숏. */
    public data class Render(val screenId: String, val state: JsonElement) : ChannelMessage

    /** 코어 → 셸: 화면이 없어졌다. 이후 그 id의 액션은 코어가 버린다. */
    public data class Unmount(val screenId: String) : ChannelMessage

    /**
     * 코어 → 셸: 셸 기능 호출. [capability]는 wire 필드 `port`다(명세가 아직 이전 용어를 쓴다, carti-RIBs-Swift #51).
     * [args]는 인자 이름을 키로 한 객체다.
     */
    public data class Request(
        val requestId: String,
        val capability: String,
        val method: String,
        val args: JsonObject,
    ) : ChannelMessage

    /** 셸 → 코어: 사용자 액션. */
    public data class Action(val screenId: String, val action: JsonElement) : ChannelMessage

    /** 셸 → 코어: [Request]의 결과. */
    public data class Response(val requestId: String, val result: ShellResult) : ChannelMessage

    public companion object {
        public const val VERSION: Int = 1

        public fun encode(message: ChannelMessage): String = toJson(message).toString()

        /** @throws WireDecodingException JSON이 아니거나 envelope 규칙에 맞지 않을 때. */
        public fun decode(text: String): ChannelMessage {
            val element = try {
                Json.parseToJsonElement(text)
            } catch (_: SerializationException) {
                throw WireDecodingException("$: not JSON")
            }
            return fromJson(element as? JsonObject ?: throw WireDecodingException("$: expected object"))
        }
    }
}

/**
 * 셸 기능 결과. 선언한 오류는 [Failure], 셸이 결과를 만들지 못한 경우(연결 실패, 셸 예외)는 [Transport]다(ADR-0017).
 */
public sealed interface ShellResult {
    /** [value]는 반환 타입의 wire다. `Void` 반환이면 [JsonNull]이고 wire에서 `value`가 빠진다. */
    public data class Success(val value: JsonElement) : ShellResult

    public data class Failure(val error: JsonElement) : ShellResult

    public data class Transport(val message: String) : ShellResult
}

private fun toJson(message: ChannelMessage): JsonObject = buildJsonObject {
    put("v", ChannelMessage.VERSION)
    when (message) {
        is ChannelMessage.Mount -> {
            put("op", "mount")
            put("screenId", message.screenId)
            put("feature", message.feature)
            message.parentId?.let { put("parentId", it) }
            message.slot?.let { put("slot", it) }
        }
        is ChannelMessage.Render -> {
            put("op", "render")
            put("screenId", message.screenId)
            put("state", message.state)
        }
        is ChannelMessage.Unmount -> {
            put("op", "unmount")
            put("screenId", message.screenId)
        }
        is ChannelMessage.Request -> {
            put("op", "request")
            put("requestId", message.requestId)
            put("port", message.capability)
            put("method", message.method)
            put("args", message.args)
        }
        is ChannelMessage.Action -> {
            put("op", "action")
            put("screenId", message.screenId)
            put("action", message.action)
        }
        is ChannelMessage.Response -> {
            put("op", "response")
            put("requestId", message.requestId)
            put("result", resultToJson(message.result))
        }
    }
}

private fun resultToJson(result: ShellResult): JsonObject = buildJsonObject {
    when (result) {
        is ShellResult.Success -> {
            put("kind", "success")
            // Void 반환은 value를 뺀다(ADR-0020). 빠진 선택 값은 null로 읽히므로 Optional 반환의 null도 같은 wire다.
            if (result.value != JsonNull) put("value", result.value)
        }
        is ShellResult.Failure -> {
            put("kind", "failure")
            put("error", result.error)
        }
        is ShellResult.Transport -> {
            put("kind", "transport")
            put("message", result.message)
        }
    }
}

private fun fromJson(json: JsonObject): ChannelMessage {
    val fields = Fields(json, "$")
    val version = json["v"] as? JsonPrimitive
    if (version == null || version.isString || version.content != ChannelMessage.VERSION.toString()) {
        throw WireDecodingException("$.v: unsupported version ${json["v"]}")
    }
    return when (val op = fields.string("op")) {
        "mount" -> ChannelMessage.Mount(
            screenId = fields.string("screenId"),
            feature = fields.string("feature"),
            parentId = fields.optionalString("parentId"),
            slot = fields.optionalString("slot"),
        )
        "render" -> ChannelMessage.Render(fields.string("screenId"), fields.value("state"))
        "unmount" -> ChannelMessage.Unmount(fields.string("screenId"))
        "request" -> ChannelMessage.Request(
            requestId = fields.string("requestId"),
            capability = fields.string("port"),
            method = fields.string("method"),
            args = fields.value("args") as? JsonObject ?: throw WireDecodingException("$.args: expected object"),
        )
        "action" -> ChannelMessage.Action(fields.string("screenId"), fields.value("action"))
        "response" -> ChannelMessage.Response(fields.string("requestId"), resultFromJson(fields.value("result")))
        else -> throw WireDecodingException("$.op: unknown op '$op'")
    }
}

private fun resultFromJson(element: JsonElement): ShellResult {
    val json = element as? JsonObject ?: throw WireDecodingException("$.result: expected object")
    val fields = Fields(json, "$.result")
    return when (val kind = fields.string("kind")) {
        "success" -> ShellResult.Success(json["value"] ?: JsonNull)
        "failure" -> ShellResult.Failure(fields.value("error"))
        "transport" -> ShellResult.Transport(fields.string("message"))
        else -> throw WireDecodingException("$.result.kind: unknown kind '$kind'")
    }
}

/** 필수·선택 필드를 읽는다. `null`은 없는 것으로 본다. */
private class Fields(private val json: JsonObject, private val path: String) {
    fun value(name: String): JsonElement =
        json[name]?.takeUnless { it is JsonNull } ?: throw WireDecodingException("$path: missing field '$name'")

    fun string(name: String): String {
        val primitive = value(name) as? JsonPrimitive
        if (primitive == null || !primitive.isString) throw WireDecodingException("$path.$name: expected string")
        return primitive.content
    }

    fun optionalString(name: String): String? = if (json[name] == null || json[name] is JsonNull) null else string(name)
}
