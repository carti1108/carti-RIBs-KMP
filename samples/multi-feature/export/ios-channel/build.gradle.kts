import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

/** 채널 경로 iOS 앱이 `import MultiFeatureChannel`로 쓰는 프레임워크. 공개 표면은 MultiFeatureChannelApp 하나다(ADR-0021). */
val APPLE_FRAMEWORK_NAME = "MultiFeatureChannel"

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

// multi-feature RIB 트리를 wire 채널로 그린다(ADR-0021, ADR-0027). 뷰는 범용 채널 뷰, 세션 저장은 ChannelSecureStorage(ADR-0023).
kotlin {
    jvm()

    val xcFramework = XCFramework(APPLE_FRAMEWORK_NAME)
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = APPLE_FRAMEWORK_NAME
            isStatic = true
            xcFramework.add(this)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":samples:multi-feature:app-root"))
            implementation(project(":samples:multi-feature:core:infrastructure:secure-storage-channel-infrastructure"))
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
val channelSwift: RegularFile =
    rootProject.layout.projectDirectory.file("samples/multi-feature/ios-channel/Sources/Generated/MultiFeatureChannel.swift")

tasks.named<Test>("jvmTest") {
    systemProperty("channelSwift", channelSwift.asFile.path)
    inputs.file(channelSwift)
}

tasks.register<JavaExec>("generateChannelSchema") {
    description = "화면 계약·셸 기능 스키마 JSON을 build/schema/MultiFeatureChannel.json에 쓴다"
    val output = layout.buildDirectory.file("schema/MultiFeatureChannel.json")
    val jvmMain = kotlin.jvm().compilations.getByName("main")
    classpath(jvmMain.output.allOutputs, jvmMain.runtimeDependencyFiles)
    mainClass.set("com.carti.ribs.samples.multi.ios.SchemaMainKt")
    args(output.get().asFile.path)
    outputs.file(output)
}

tasks.register<JavaExec>("generateChannelSwift") {
    description = "스키마에서 samples/multi-feature/ios-channel의 생성 Swift를 다시 만든다"
    val schema = tasks.named("generateChannelSchema").map { it.outputs.files.singleFile }
    inputs.files(tasks.named("generateChannelSchema"))
    classpath(project(":ribs-swift-gen").extensions.getByType<SourceSetContainer>()["main"].runtimeClasspath)
    mainClass.set("com.carti.ribs.swiftgen.MainKt")
    argumentProviders.add(CommandLineArgumentProvider { listOf(schema.get().path, channelSwift.asFile.path) })
}
