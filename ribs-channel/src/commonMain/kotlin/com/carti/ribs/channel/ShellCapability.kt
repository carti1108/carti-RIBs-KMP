package com.carti.ribs.channel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.StructureKind

/**
 * 채널로 부르는 셸 기능 하나의 wire 모양(`docs/wire-format.md` "셸 기능 호출", ADR-0023).
 * [name]은 wire `request.port`이고 스키마 `shellCapabilities[].name`이다.
 *
 * 코어가 보는 셸 기능 인터페이스(ADR-0017)는 그대로 두고, 채널 어댑터가 이 모양으로 [WireChannel.call]을 부른 뒤
 * 결과를 그 기능의 결과 sealed로 바꾼다.
 */
public class ShellCapability(
    public val name: String,
    public val methods: List<ShellMethod<*, *, *>>,
) {
    init {
        require(name.isNotEmpty()) { "shell capability name must not be empty" }
        val duplicates = methods.groupingBy { it.name }.eachCount().filterValues { it > 1 }.keys
        require(duplicates.isEmpty()) { "shell capability '$name' has duplicate methods: $duplicates" }
    }
}

/**
 * 셸 기능 함수 하나. [name]은 wire `request.method`다.
 *
 * - [args]: 인자를 필드로 가진 `data class`(인자가 없으면 `object`). 필드 이름이 `request.args`의 키다.
 * - [returns]: 성공 값(`success.value`)의 타입. 반환값이 없으면 `Unit.serializer()`이고 wire에서 `value`가 빠진다.
 * - [errors]: 선언한 오류(`failure.error`)의 타입. sealed여야 한다. 연관값이 없어도 늘 `{"kind": …}` 객체다.
 */
public class ShellMethod<A, R, E>(
    public val name: String,
    public val args: KSerializer<A>,
    public val returns: KSerializer<R>,
    public val errors: KSerializer<E>,
) {
    init {
        require(name.isNotEmpty()) { "shell method name must not be empty" }
        require(args.descriptor.kind == StructureKind.CLASS || args.descriptor.kind == StructureKind.OBJECT) {
            "arguments of shell method '$name' must be a class or object, was ${args.descriptor.serialName}"
        }
        require(errors.descriptor.kind == PolymorphicKind.SEALED) {
            "error type of shell method '$name' must be a sealed type, was ${errors.descriptor.serialName}"
        }
    }

    /** 반환값이 없는 함수인지. wire `success`에 `value`가 없고 스키마 `returnType`이 `null`이다. */
    internal val returnsNothing: Boolean get() = returns.descriptor.serialName == "kotlin.Unit"
}

/** 셸이 결과를 만든 호출의 결과. 셸이 결과를 만들지 못하면 [ShellTransportException], 취소는 `CancellationException`이다. */
public sealed interface ShellCallResult<out R, out E> {
    public data class Success<out R>(val value: R) : ShellCallResult<R, Nothing>

    public data class Failure<out E>(val error: E) : ShellCallResult<Nothing, E>
}

/**
 * 셸이 결과를 만들지 못했다(연결 실패, 셸 예외, 처리할 셸 기능 없음). 셸이 보낸 결과를 읽을 수 없을 때도 이것이다
 * (모르는 결과 `kind`, 디코딩할 수 없는 `value`·`error`). 어댑터는 이것을 그 기능의 전송 오류 예외로 바꾼다(ADR-0017).
 */
public class ShellTransportException(message: String) : Exception(message)
