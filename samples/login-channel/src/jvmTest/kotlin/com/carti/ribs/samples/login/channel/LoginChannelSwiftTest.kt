package com.carti.ribs.samples.login.channel

import com.carti.ribs.swiftgen.SwiftGenerator
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** 채널 경로 iOS 앱(samples/ios-login-channel)의 생성 Swift가 지금 화면 계약과 같은지 본다(ADR-0025). */
class LoginChannelSwiftTest {
    @Test
    fun committedSwiftIsUpToDate() {
        val committed = File(System.getProperty("loginChannelSwift")).readText().replace("\r\n", "\n")

        assertEquals(committed, SwiftGenerator.generate(LoginChannelContract.schema().toString()), "run ./gradlew :samples:login-channel:generateLoginSwift")
    }
}
