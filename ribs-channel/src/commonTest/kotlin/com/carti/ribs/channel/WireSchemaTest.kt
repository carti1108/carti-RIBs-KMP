package com.carti.ribs.channel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 같은 계약에서 Kotlin [WireSchema]가 만든 스키마가 Swift `--schema-out`과 같은지 본다(ADR-0020). */
class WireSchemaTest {
    @Test
    fun sampleSchemaMatchesSwiftSchemaOut() {
        val swift = Json.parseToJsonElement(WireFixtures.text("schema/Sample.json"))

        val kotlin = WireSchema.build(
            listOf(
                WireSchema.Feature(
                    "Sample",
                    SampleViewState.serializer().descriptor,
                    SampleViewAction.serializer().descriptor,
                    slots = listOf("main", "aside"),
                ),
            ),
            shellCapabilities = listOf(SampleStorage),
        )

        assertJsonValueEquals(comparable(swift), comparable(kotlin))
    }

    @Test
    fun schemaVersionIsThreeAndFeatureWithoutChildrenHasEmptySlots() {
        val schema = WireSchema.build(listOf(WireSchema.Feature("Money", MoneyState.serializer().descriptor, NoAction.serializer().descriptor)))
        val feature = schema.getValue("features").jsonArray[0].jsonObject

        assertEquals(3, schema.getValue("version").jsonPrimitive.content.toInt())
        assertEquals(JsonArray(emptyList()), feature.getValue("slots"))
        assertEquals(null, feature["hasChildSlots"])
        assertEquals(null, schema["shellCapabilities"], "no shell capabilities means no field")
    }

    @Test
    fun shellMethodErrorTypeMustBeSealed() {
        assertFailsWith<IllegalArgumentException> {
            ShellMethod("load", LoadArgs.serializer(), Tag.serializer(), Mood.serializer())
        }
    }

    @Test
    fun shellMethodArgumentsMustBeAClassOrObject() {
        assertFailsWith<IllegalArgumentException> {
            ShellMethod("load", String.serializer(), Tag.serializer(), SampleShellError.serializer())
        }
    }

    @Test
    fun sealedValueWithOnlyObjectCasesIsAnError() {
        val error = assertFailsWith<IllegalArgumentException> {
            WireSchema.build(listOf(WireSchema.Feature("Light", LightState.serializer().descriptor, NoAction.serializer().descriptor)))
        }

        assertEquals(
            "sealed type 'Switch' has no case with fields: its wire is a kind object, which the schema cannot tell from a name enum. Use enum class",
            error.message,
        )
    }

    @Test
    fun sealedShellErrorWithOnlyObjectCasesIsAllowed() {
        val load = ShellMethod("load", CountArgs.serializer(), Long.serializer(), SwitchError.serializer())

        val schema = WireSchema.build(emptyList(), listOf(ShellCapability("Store", listOf(load))))

        assertEquals("SwitchError", schema.getValue("types").jsonArray.single().jsonObject.getValue("name").jsonPrimitive.content)
    }

    @Test
    fun duplicateSlotNameIsAnError() {
        val error = assertFailsWith<IllegalArgumentException> {
            WireSchema.Feature("Dup", MoneyState.serializer().descriptor, NoAction.serializer().descriptor, slots = listOf("main", "main"))
        }

        assertEquals("feature 'Dup' has duplicate slot names: [main]", error.message)
    }

    @Test
    fun emptySlotNameIsAnError() {
        assertFailsWith<IllegalArgumentException> {
            WireSchema.Feature("Blank", MoneyState.serializer().descriptor, NoAction.serializer().descriptor, slots = listOf(""))
        }
    }

    @Test
    fun typesAreListedOnceInFirstUseOrder() {
        val schema = WireSchema.build(listOf(WireSchema.Feature("Folders", FolderState.serializer().descriptor, NoAction.serializer().descriptor)))

        val names = schema.getValue("types").jsonArray.map { it.jsonObject.getValue("name").jsonPrimitive.content }

        assertEquals(listOf("Folder", "Tag"), names)
    }

    @Test
    fun sameGenericTypeWithTwoArgumentsIsAnError() {
        val error = assertFailsWith<IllegalArgumentException> {
            WireSchema.build(listOf(WireSchema.Feature("Two", TwoPagesState.serializer().descriptor, NoAction.serializer().descriptor)))
        }

        assertEquals("type 'Page' has two different shapes (generic used with two type arguments, or two types with the same name)", error.message)
    }

    @Test
    fun stateTypeNameCollidingWithAFieldTypeIsAnError() {
        assertFailsWith<IllegalArgumentException> {
            WireSchema.build(listOf(WireSchema.Feature("Clash", Folder.serializer().descriptor, NoAction.serializer().descriptor)))
        }
    }

    @Test
    fun caseFieldNamedKindIsAnError() {
        assertFailsWith<IllegalArgumentException> {
            WireSchema.build(listOf(WireSchema.Feature("Kind", EmptyState.serializer().descriptor, KindClash.serializer().descriptor)))
        }
    }

    @Test
    fun customSerializerIsWrittenAsItsWirePrimitive() {
        val schema = WireSchema.build(listOf(WireSchema.Feature("Money", MoneyState.serializer().descriptor, NoAction.serializer().descriptor)))
        val field = schema.getValue("features").jsonArray[0].jsonObject.getValue("stateFields").jsonArray[0]

        assertJsonValueEquals(Json.parseToJsonElement("""{"name":"price","type":{"primitive":"string"}}"""), field)
        assertEquals(MoneyState(Money(150)), Wire.decodeFromString(MoneyState.serializer(), """{"price":"1.50"}"""))
    }

    /**
     * Swift 전용 필드(`interfaceModule`, 인자 `label`)를 빼고 순서를 맞춘다. Swift는 선언 순서, Kotlin은 sealed case를
     * 이름순·`types`를 처음 쓰인 순서로 쓴다. 그래서 `types`는 이름으로 찾고 `actions`·sealed `cases`는 이름순으로 비교한다.
     */
    private fun comparable(schema: JsonElement): JsonElement = strip(schema).jsonObject.let { root ->
        val types = root.getValue("types").jsonArray.associateBy { name(it) }
        JsonObject(root + ("types" to JsonObject(types)))
    }

    private fun strip(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(
            element.filterKeys { it != "interfaceModule" && it != "label" }.mapValues { (key, value) ->
                val stripped = strip(value)
                val sealedCases = key == "actions" || (key == "cases" && element["rawType"] == JsonNull)
                if (sealedCases) JsonArray(stripped.jsonArray.sortedBy(::name)) else stripped
            },
        )
        is JsonArray -> JsonArray(element.map(::strip))
        else -> element
    }

    private fun name(element: JsonElement): String = element.jsonObject.getValue("name").jsonPrimitive.content

    /** 상태 타입 이름이 필드 타입(최상위 `Folder`)과 같다. */
    @Serializable
    private data class Folder(val root: com.carti.ribs.channel.Folder)

    @Serializable
    private data class FolderState(val root: com.carti.ribs.channel.Folder, val tag: Tag)

    @Serializable
    private data class TwoPagesState(val tags: Page<Tag>, val folders: Page<com.carti.ribs.channel.Folder>)

    @Serializable
    private data class EmptyState(val flag: Boolean)

    @Serializable
    private sealed interface Switch {
        @Serializable
        data object On : Switch

        @Serializable
        data object Off : Switch
    }

    @Serializable
    private data class LightState(val switch: Switch)

    @Serializable
    private sealed interface SwitchError {
        @Serializable
        data object Denied : SwitchError
    }

    @Serializable
    private sealed interface NoAction {
        @Serializable
        data object Close : NoAction
    }

    @Serializable
    private sealed interface KindClash {
        @Serializable
        data class Tagged(val kind: String) : KindClash
    }

    /** 사용자 타입 매핑: Swift `--type-map`의 `"wire": "string"`에 해당한다. */
    @Serializable(with = Money.Serializer::class)
    data class Money(val cents: Long) {
        object Serializer : KSerializer<Money> {
            override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Money", PrimitiveKind.STRING)

            override fun serialize(encoder: Encoder, value: Money) =
                encoder.encodeString("${value.cents / 100}.${(value.cents % 100).toString().padStart(2, '0')}")

            override fun deserialize(decoder: Decoder): Money {
                val (whole, cents) = decoder.decodeString().split('.')
                return Money(whole.toLong() * 100 + cents.toLong())
            }
        }
    }

    @Serializable
    private data class MoneyState(val price: Money)
}
