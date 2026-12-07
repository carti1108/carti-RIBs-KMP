package com.carti.ribs.samples.multi.auth.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserNameTest {
    @Test
    fun trimsSurroundingWhitespace() {
        assertEquals("민지", UserName.of("  민지 \n")?.value)
    }

    @Test
    fun blankInputIsNotAName() {
        assertNull(UserName.of(""))
        assertNull(UserName.of(" \t\n"))
    }

    @Test
    fun namesWithSameValueAreEqual() {
        assertEquals(UserName.of("민지"), UserName.of(" 민지"))
    }
}
