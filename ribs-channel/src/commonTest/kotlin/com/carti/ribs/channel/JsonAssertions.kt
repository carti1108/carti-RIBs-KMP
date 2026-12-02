package com.carti.ribs.channel

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * 두 JSON 값이 같은지 본다. 객체 키 순서는 보지 않고, 숫자는 값으로 비교한다(JS는 `1.0`을 `1`로 쓴다).
 * 다르면 처음 다른 곳의 경로를 알려 준다.
 */
fun assertJsonValueEquals(expected: JsonElement, actual: JsonElement, path: String = "$") {
    when (expected) {
        is JsonObject -> {
            val other = actual as? JsonObject ?: fail("$path: expected object, was $actual")
            assertEquals(expected.keys, other.keys, "$path: keys")
            expected.forEach { (key, value) -> assertJsonValueEquals(value, other.getValue(key), "$path.$key") }
        }
        is JsonArray -> {
            val other = actual as? JsonArray ?: fail("$path: expected array, was $actual")
            assertEquals(expected.size, other.size, "$path: size")
            expected.forEachIndexed { index, value -> assertJsonValueEquals(value, other[index], "$path[$index]") }
        }
        JsonNull -> assertEquals<JsonElement>(JsonNull, actual, path)
        is JsonPrimitive -> {
            val other = actual as? JsonPrimitive ?: fail("$path: expected primitive, was $actual")
            assertEquals(expected.isString, other.isString, "$path: string vs non-string ($expected vs $other)")
            if (expected.isString || expected.content == "true" || expected.content == "false") {
                assertEquals(expected.content, other.content, path)
            } else {
                assertEquals(expected.content.toDouble(), other.content.toDouble(), path)
            }
        }
    }
}
