package com.carti.ribs.swiftgen

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SwiftGeneratorTest {
    @Test
    fun committedSampleSwiftIsUpToDate() {
        val schema = File(System.getProperty("sampleSchema")).readText()
        val committed = File(System.getProperty("sampleSwift")).readText().replace("\r\n", "\n")

        assertEquals(committed, SwiftGenerator.generate(schema), "run ./gradlew :ribs-swift-gen:generateSampleSwift")
    }

    @Test
    fun stateIsAStructAndActionIsAlwaysAKindObject() {
        val swift = generate(feature(state = """[{"name":"count","type":{"primitive":"int32"}}]""", actions = """[{"name":"refresh","params":[]}]"""))

        assertContains(swift, "public struct CounterState: Hashable, Sendable {\n    public var count: Int\n")
        assertContains(swift, "public indirect enum CounterAction: Hashable, Sendable {\n    case refresh\n}")
        assertContains(swift, "return .object([\"kind\": .string(\"refresh\")])")
    }

    @Test
    fun featuresAreListedWithTheirSlotsForTheChannelStore() {
        val swift = SwiftGenerator.generate(
            """{"version":3,"features":[{"name":"Root","stateType":"RootState","actionType":"RootAction","slots":["list","detail"],
            "stateFields":[],"actions":[{"name":"close","params":[]}]}],"types":[]}""",
        )

        assertContains(
            swift,
            """
            public enum ChannelContract {
                public static let features: [ChannelFeature] = [
                    ChannelFeature(name: "Root", slots: ["list", "detail"]),
                ]
            }
            """.trimIndent(),
        )
    }

    @Test
    fun enumWithoutRawValuesOrParamsIsANameStringUnlessItIsAShellError() {
        val mood = """{"name":"Mood","kind":"enum","rawType":null,"cases":[{"name":"calm","params":[]}]}"""
        val denied = """{"name":"StoreError","kind":"enum","rawType":null,"cases":[{"name":"denied","params":[]}]}"""
        val capability = """[{"name":"Store","methods":[{"name":"load","params":[],"returnType":null,"errorType":"StoreError"}]}]"""

        val swift = generate(feature(), types = "[$mood,$denied]", capabilities = capability)

        assertContains(swift, "public enum Mood: String, Hashable, Sendable, CaseIterable {\n    case calm = \"calm\"\n}")
        assertContains(swift, "public indirect enum StoreError: Hashable, Sendable, Error {\n    case denied\n}")
    }

    @Test
    fun shellCapabilityBecomesAnAsyncProtocolAndARouterProperty() {
        val error = """{"name":"StoreError","kind":"enum","rawType":null,"cases":[{"name":"denied","params":[]}]}"""
        val capability = """[{"name":"HTTPStore","methods":[
            {"name":"load","params":[{"name":"key","type":{"primitive":"string"}}],"returnType":{"optional":{"primitive":"int64"}},"errorType":"StoreError"},
            {"name":"clear","params":[],"returnType":null,"errorType":"StoreError"}
        ]}]"""

        val swift = generate(feature(), types = "[$error]", capabilities = capability)

        assertContains(
            swift,
            """
            @MainActor
            public protocol HTTPStoreShell: AnyObject {
                func load(key: String) async throws -> Int64?
                func clear() async throws
            }
            """.trimIndent(),
        )
        assertContains(swift, "    public var httpStore: (any HTTPStoreShell)?")
        assertContains(swift, "        case \"HTTPStore\":")
        assertContains(swift, "} catch let error as StoreError {\n                    reply(.failure(error.wire))")
        assertContains(swift, "reply(.success(nil))")
    }

    @Test
    fun swiftKeywordsAreEscaped() {
        val swift = generate(feature(state = """[{"name":"default","type":{"primitive":"bool"}}]""", actions = """[{"name":"in","params":[]}]"""))

        assertContains(swift, "public var `default`: Bool")
        assertContains(swift, "case `in`")
        assertContains(swift, "self = .`in`")
    }

    @Test
    fun int64KeysAreSortedAsNumbersAndStringEnumKeysBecomeObjectKeys() {
        val channel = """{"name":"Channel","kind":"enum","rawType":"string","cases":[{"name":"push","rawValue":"push_notification","params":[]}]}"""
        val state = """[
            {"name":"byId","type":{"dictionary":{"key":{"primitive":"int64"},"value":{"primitive":"string"}}}},
            {"name":"byChannel","type":{"dictionary":{"key":{"named":"Channel"},"value":{"primitive":"int32"}}}}
        ]"""

        val swift = generate(feature(state = state), types = "[$channel]")

        assertContains(swift, "order: .numericStrings)")
        assertContains(swift, "Dictionary(uniqueKeysWithValues: byChannel.map { (\$0.key.rawValue, Wire.encodeInt32(\$0.value)) })")
        assertContains(swift, "case push = \"push_notification\"")
    }

    @Test
    fun otherImplementationFieldsAreIgnored() {
        val schema = """{"version":3,"features":[{"name":"C","interfaceModule":"M","stateType":"CounterState","actionType":"CounterAction","slots":[],
            "stateFields":[],"actions":[{"name":"set","params":[{"label":null,"name":"value","type":{"primitive":"int32"}}]}]}],"types":[]}"""

        val swift = SwiftGenerator.generate(schema)

        assertContains(swift, "case set(value: Int)")
        assertFalse(swift.contains("interfaceModule"))
    }

    @Test
    fun otherSchemaVersionsAreRejected() {
        val error = assertFailsWith<IllegalArgumentException> { SwiftGenerator.generate("""{"version":2,"features":[],"types":[]}""") }

        assertEquals("$.version: schema version 2 is not supported (expected 3)", error.message)
    }

    @Test
    fun undeclaredNamedTypeIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            generate(feature(state = """[{"name":"tag","type":{"named":"Tag"}}]"""))
        }
    }

    @Test
    fun shellErrorTypeMustBeAnEnum() {
        val tag = """{"name":"Tag","kind":"struct","fields":[]}"""
        val capability = """[{"name":"Store","methods":[{"name":"load","params":[],"returnType":null,"errorType":"Tag"}]}]"""

        assertFailsWith<IllegalArgumentException> { generate(feature(), types = "[$tag]", capabilities = capability) }
    }

    private fun feature(state: String = "[]", actions: String = """[{"name":"refresh","params":[]}]""") =
        """{"name":"Counter","stateType":"CounterState","actionType":"CounterAction","slots":[],"stateFields":$state,"actions":$actions}"""

    private fun generate(feature: String, types: String = "[]", capabilities: String? = null): String {
        val shell = capabilities?.let { ""","shellCapabilities":$it""" }.orEmpty()
        return SwiftGenerator.generate("""{"version":3,"features":[$feature],"types":$types$shell}""")
    }
}
