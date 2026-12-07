package com.carti.ribs.samples.multi.auth.domain

/** 사용자 이름. 앞뒤 공백을 지운 값이고 비어 있지 않다. [of]로만 만든다. */
class UserName private constructor(val value: String) {
    override fun equals(other: Any?): Boolean = other is UserName && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = "UserName($value)"

    companion object {
        /** [raw]의 앞뒤 공백을 지운다. 남는 글자가 없으면 이름이 아니므로 null이다. */
        fun of(raw: String): UserName? = raw.trim().takeIf(String::isNotEmpty)?.let(::UserName)
    }
}

/** 로그인한 사용자. 샘플은 토큰을 발급하지 않아 이름만 갖는다. */
data class User(val name: UserName)
