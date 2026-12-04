// wire v1 채널(ADR-0019). 다른 언어 셸과 JSON 메시지로 주고받는 코덱·envelope·화면 레지스트리.
// kotlinx.serialization은 이 모듈만 의존한다. RIB 뷰를 채널로 그리는 ChannelView 때문에 ribs-core에 의존한다(ADR-0026).
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
}

/**
 * 공용 픽스처(`fixtures/wire`, ADR-0019)를 commonTest용 Kotlin 상수로 만든다.
 * JS·Native 테스트는 파일 시스템을 읽을 수 없어서 문자열로 넣는다.
 */
val generateWireFixtures: TaskProvider<Task> = tasks.register("generateWireFixtures") {
    val source = rootProject.layout.projectDirectory.dir("fixtures/wire")
    val output = layout.buildDirectory.dir("generated/wireFixtures/commonTest")
    inputs.dir(source)
    outputs.dir(output)
    doLast {
        val root = source.asFile
        val entries = root.walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            .joinToString(",\n") { file ->
                val text = file.readText()
                    .replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
                    .replace("\r", "").replace("\n", "\\n")
                "        \"${file.relativeTo(root).invariantSeparatorsPath}\" to \"$text\""
            }
        val dir = output.get().asFile.resolve("com/carti/ribs/channel")
        dir.mkdirs()
        dir.resolve("WireFixtures.kt").writeText(
            """
            |// 생성 파일. fixtures/wire에서 generateWireFixtures 태스크가 만든다. 고치지 않는다.
            |package com.carti.ribs.channel
            |
            |internal object WireFixtures {
            |    val files: Map<String, String> = mapOf(
            |$entries,
            |    )
            |
            |    fun text(path: String): String = checkNotNull(files[path]) { "No wire fixture: ${'$'}path" }
            |}
            |""".trimMargin(),
        )
    }
}

kotlin {
    explicitApi()

    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {
        enabled.set(true)
    }

    jvm()
    android {
        namespace = "com.carti.ribs.channel"
        compileSdk = 37
        minSdk = 24
        withHostTestBuilder {}
    }
    js {
        nodejs()
        browser {
            testTask { useKarma { useChromeHeadless() } }
        }
    }
    iosArm64()
    iosSimulatorArm64()
    macosArm64()

    sourceSets {
        all {
            languageSettings.optIn("kotlinx.serialization.ExperimentalSerializationApi")
        }
        commonMain.dependencies {
            api(project(":ribs-core"))
            api(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest {
            kotlin.srcDir(generateWireFixtures)
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}
