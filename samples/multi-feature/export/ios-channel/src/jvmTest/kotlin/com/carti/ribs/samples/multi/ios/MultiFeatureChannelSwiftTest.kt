package com.carti.ribs.samples.multi.ios

import com.carti.ribs.swiftgen.SwiftGenerator
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** 채널 경로 iOS 앱(samples/multi-feature/ios-channel)의 생성 Swift가 지금 계약과 같은지 본다(ADR-0025). */
class MultiFeatureChannelSwiftTest {
    @Test
    fun committedSwiftIsUpToDate() {
        val committed = File(System.getProperty("channelSwift")).readText().replace("\r\n", "\n")

        assertEquals(
            committed,
            SwiftGenerator.generate(MultiFeatureChannelContract.schema().toString()),
            "run ./gradlew :samples:multi-feature:export:ios-channel:generateChannelSwift",
        )
    }
}
