package com.carti.ribs.samples.multi.android

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** 앞 테스트가 남긴 로그인 이름을 지운다. 화면을 띄우는 규칙보다 먼저 돌아야 한다(`RuleChain`이나 `order`). */
class ClearSavedSessionRule : ExternalResource() {
    override fun before() = clearSavedSession()
}

fun clearSavedSession() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    context.getSharedPreferences(KeystoreSecureStorage.PREFS_NAME, android.content.Context.MODE_PRIVATE)
        .edit().clear().commit()
}
