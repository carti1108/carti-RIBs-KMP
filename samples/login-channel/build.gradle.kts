import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

/** 채널 경로 iOS 앱이 `import LoginChannel`로 쓰는 프레임워크 이름. 공개 표면은 LoginChannelApp 하나다(ADR-0021). */
val APPLE_FRAMEWORK_NAME = "LoginChannel"

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// login-shared의 RIB 트리를 wire 채널로 그리는 샘플(ADR-0021, ADR-0026). 뷰 계약 구현(ChannelView)과 wire 타입은 internal이다.
// 기존 Obj-C 헤더 경로(login-shared의 LoginShared 프레임워크)는 그대로 두고 비교한다.
kotlin {
    jvm()
    js {
        nodejs()
        browser()
    }

    val xcFramework = XCFramework(APPLE_FRAMEWORK_NAME)
    listOf(iosArm64(), iosSimulatorArm64(), macosArm64()).forEach { target ->
        target.binaries.framework {
            baseName = APPLE_FRAMEWORK_NAME
            isStatic = true
            xcFramework.add(this)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":samples:login-shared"))
            implementation(project(":ribs-channel"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies {
            implementation(project(":ribs-swift-gen"))
        }
    }
}

/** 채널 경로 iOS 앱이 쓰는 생성 Swift. 커밋하고, jvmTest가 최신인지 본다(ADR-0025). */
val loginChannelSwift: RegularFile =
    rootProject.layout.projectDirectory.file("samples/ios-login-channel/Sources/Generated/LoginChannel.swift")

tasks.named<Test>("jvmTest") {
    systemProperty("loginChannelSwift", loginChannelSwift.asFile.path)
    inputs.file(loginChannelSwift)
}

/** 화면 계약 스키마 JSON(docs/schema-json.md). Swift 셸 코드는 이것으로 ribs-swift-gen이 만든다. */
tasks.register<JavaExec>("generateLoginSchema") {
    description = "login-channel 화면 계약의 스키마 JSON을 build/schema/LoginChannel.json에 쓴다"
    val output = layout.buildDirectory.file("schema/LoginChannel.json")
    val jvmMain = kotlin.jvm().compilations.getByName("main")
    classpath(jvmMain.output.allOutputs, jvmMain.runtimeDependencyFiles)
    mainClass.set("com.carti.ribs.samples.login.channel.SchemaMainKt")
    args(output.get().asFile.path)
    outputs.file(output)
}

tasks.register<JavaExec>("generateLoginSwift") {
    description = "화면 계약 스키마에서 samples/ios-login-channel의 생성 Swift를 다시 만든다"
    val schema = tasks.named("generateLoginSchema").map { it.outputs.files.singleFile }
    inputs.files(tasks.named("generateLoginSchema"))
    classpath(project(":ribs-swift-gen").extensions.getByType<SourceSetContainer>()["main"].runtimeClasspath)
    mainClass.set("com.carti.ribs.swiftgen.MainKt")
    argumentProviders.add(CommandLineArgumentProvider { listOf(schema.get().path, loginChannelSwift.asFile.path) })
}
