// 스키마 JSON(docs/schema-json.md)에서 iOS·macOS 셸용 Swift 코드를 만드는 JVM 도구(ADR-0025). 앱에는 들어가지 않는다.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    explicitApi()
    jvmToolchain(21)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
}

val sampleSchema: RegularFile = rootProject.layout.projectDirectory.file("fixtures/wire/schema/Sample.json")
val sampleSwift: RegularFile =
    rootProject.layout.projectDirectory.file("swift/RIBsKMPChannel/Tests/RIBsKMPChannelTests/Generated/Sample.swift")

// 커밋된 생성 Swift가 지금 생성기 출력과 같은지 테스트가 본다. 다르면 generateSampleSwift로 다시 만든다.
tasks.test {
    systemProperty("sampleSchema", sampleSchema.asFile.path)
    systemProperty("sampleSwift", sampleSwift.asFile.path)
    inputs.file(sampleSchema)
    inputs.file(sampleSwift)
}

tasks.register<JavaExec>("generateSampleSwift") {
    description = "fixtures/wire/schema/Sample.json에서 Swift 테스트용 생성 코드를 다시 만든다"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.carti.ribs.swiftgen.MainKt")
    args(sampleSchema.asFile.path, sampleSwift.asFile.path)
}
