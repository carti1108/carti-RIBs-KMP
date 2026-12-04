package com.carti.ribs.swiftgen

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 스키마 JSON version 3(`docs/schema-json.md`)을 읽은 모습. 다른 구현 전용 필드(`interfaceModule`, `label`)는 무시한다. */
internal class Schema(
    val features: List<Feature>,
    val types: List<NamedType>,
    val capabilities: List<Capability>,
) {
    class Feature(val name: String, val stateType: String, val actionType: String, val slots: List<String>, val stateFields: List<Field>, val actions: List<Case>)

    class Capability(val name: String, val methods: List<Method>)

    class Method(val name: String, val params: List<Field>, val returnType: TypeRef?, val errorType: String)

    class Field(val name: String, val type: TypeRef)

    class Case(val name: String, val rawValue: String?, val params: List<Field>)

    sealed interface NamedType {
        val name: String
    }

    class Struct(override val name: String, val fields: List<Field>) : NamedType

    class Enum(override val name: String, val rawType: String?, val cases: List<Case>) : NamedType

    companion object {
        const val VERSION: Int = 3

        fun parse(text: String): Schema {
            val root = Json.parseToJsonElement(text).obj("$")
            val version = root.int("version", "$")
            require(version == VERSION) { "$.version: schema version $version is not supported (expected $VERSION)" }
            val schema = Schema(
                features = root.array("features", "$").mapIndexed { i, it -> feature(it.obj("$.features[$i]"), "$.features[$i]") },
                types = root.array("types", "$").mapIndexed { i, it -> namedType(it.obj("$.types[$i]"), "$.types[$i]") },
                capabilities = (root["shellCapabilities"] as? JsonArray).orEmpty()
                    .mapIndexed { i, it -> capability(it.obj("$.shellCapabilities[$i]"), "$.shellCapabilities[$i]") },
            )
            schema.validate()
            return schema
        }

        private fun feature(json: JsonObject, path: String) = Feature(
            name = json.string("name", path),
            stateType = json.string("stateType", path),
            actionType = json.string("actionType", path),
            slots = json.array("slots", path).mapIndexed { i, it -> it.string("$path.slots[$i]") },
            stateFields = fields(json.array("stateFields", path), "$path.stateFields"),
            actions = cases(json.array("actions", path), "$path.actions"),
        )

        private fun capability(json: JsonObject, path: String) = Capability(
            name = json.string("name", path),
            methods = json.array("methods", path).mapIndexed { i, element ->
                val method = element.obj("$path.methods[$i]")
                val methodPath = "$path.methods[$i]"
                Method(
                    name = method.string("name", methodPath),
                    params = fields(method.array("params", methodPath), "$methodPath.params"),
                    returnType = method["returnType"]?.takeUnless { it is JsonNull }?.let { type(it, "$methodPath.returnType") },
                    errorType = method.string("errorType", methodPath),
                )
            },
        )

        private fun namedType(json: JsonObject, path: String): NamedType {
            val name = json.string("name", path)
            return when (val kind = json.string("kind", path)) {
                "struct" -> Struct(name, fields(json.array("fields", path), "$path.fields"))
                "enum" -> {
                    val rawType = json["rawType"]?.takeUnless { it is JsonNull }?.string("$path.rawType")
                    require(rawType == null || rawType == "int32" || rawType == "string") { "$path.rawType: unknown raw type '$rawType'" }
                    Enum(name, rawType, cases(json.array("cases", path), "$path.cases"))
                }
                else -> throw IllegalArgumentException("$path.kind: unknown kind '$kind'")
            }
        }

        private fun fields(array: JsonArray, path: String) = array.mapIndexed { i, element ->
            val field = element.obj("$path[$i]")
            val name = field.string("name", "$path[$i]")
            require(name != "kind" || !path.contains("params")) { "$path[$i].name: 'kind' is the wire discriminator" }
            Field(name, type(field["type"] ?: missing("$path[$i]", "type"), "$path[$i].type"))
        }

        private fun cases(array: JsonArray, path: String) = array.mapIndexed { i, element ->
            val case = element.obj("$path[$i]")
            Case(
                name = case.string("name", "$path[$i]"),
                rawValue = case["rawValue"]?.takeUnless { it is JsonNull }?.string("$path[$i].rawValue"),
                params = fields(case.array("params", "$path[$i]"), "$path[$i].params"),
            )
        }

        private fun type(element: JsonElement, path: String): TypeRef {
            val json = element.obj(path)
            require(json.size == 1) { "$path: a type has exactly one key" }
            val (key, value) = json.entries.single()
            return when (key) {
                "primitive" -> TypeRef.Primitive(value.string("$path.primitive").also { require(it in PRIMITIVES) { "$path.primitive: unknown primitive '$it'" } })
                "optional" -> TypeRef.Optional(type(value, "$path.optional"))
                "array" -> TypeRef.Array(type(value, "$path.array"))
                "set" -> TypeRef.Set(type(value, "$path.set"))
                "dictionary" -> {
                    val dictionary = value.obj("$path.dictionary")
                    TypeRef.Dictionary(
                        type(dictionary["key"] ?: missing("$path.dictionary", "key"), "$path.dictionary.key"),
                        type(dictionary["value"] ?: missing("$path.dictionary", "value"), "$path.dictionary.value"),
                    )
                }
                "named" -> TypeRef.Named(value.string("$path.named"))
                else -> throw IllegalArgumentException("$path: unsupported type '$key'")
            }
        }

        private val PRIMITIVES = setOf(
            "bool", "int8", "int16", "int32", "uint8", "uint16", "uint32", "int64", "uint64",
            "float32", "float64", "decimal", "string", "url", "uuid", "timestamp-ms", "bytes",
        )
    }

    private fun validate() {
        val names = types.groupingBy { it.name }.eachCount().filterValues { it > 1 }.keys
        require(names.isEmpty()) { "$.types: duplicate type names $names" }
        val byName = types.associateBy { it.name }
        fun check(type: TypeRef, path: String) {
            when (type) {
                is TypeRef.Named -> require(type.name in byName) { "$path: '${type.name}' is not declared in types" }
                is TypeRef.Optional -> check(type.element, path)
                is TypeRef.Array -> check(type.element, path)
                is TypeRef.Set -> check(type.element, path)
                is TypeRef.Dictionary -> {
                    check(type.key, path)
                    check(type.value, path)
                }
                is TypeRef.Primitive -> Unit
            }
        }
        types.forEach { named ->
            when (named) {
                is Struct -> named.fields.forEach { check(it.type, "type ${named.name}.${it.name}") }
                is Enum -> named.cases.forEach { case -> case.params.forEach { check(it.type, "type ${named.name}.${case.name}.${it.name}") } }
            }
        }
        features.forEach { feature ->
            feature.stateFields.forEach { check(it.type, "feature ${feature.name} state ${it.name}") }
            feature.actions.forEach { case -> case.params.forEach { check(it.type, "feature ${feature.name} action ${case.name}") } }
        }
        capabilities.forEach { capability ->
            capability.methods.forEach { method ->
                method.params.forEach { check(it.type, "shell capability ${capability.name}.${method.name}") }
                method.returnType?.let { check(it, "shell capability ${capability.name}.${method.name} returnType") }
                require(byName[method.errorType] is Enum) {
                    "shell capability ${capability.name}.${method.name}: errorType '${method.errorType}' is not an enum in types"
                }
            }
        }
    }
}

/** 스키마 타입 표기(`docs/schema-json.md` "타입 표기"). */
internal sealed interface TypeRef {
    data class Primitive(val name: String) : TypeRef

    data class Optional(val element: TypeRef) : TypeRef

    data class Array(val element: TypeRef) : TypeRef

    data class Set(val element: TypeRef) : TypeRef

    data class Dictionary(val key: TypeRef, val value: TypeRef) : TypeRef

    data class Named(val name: String) : TypeRef
}

private fun missing(path: String, name: String): Nothing = throw IllegalArgumentException("$path: missing field '$name'")

private fun JsonElement.obj(path: String): JsonObject = this as? JsonObject ?: throw IllegalArgumentException("$path: expected object")

private fun JsonElement.string(path: String): String {
    val primitive = this as? JsonPrimitive
    require(primitive != null && primitive.isString) { "$path: expected string" }
    return primitive.content
}

private fun JsonObject.string(name: String, path: String): String = (this[name] ?: missing(path, name)).string("$path.$name")

private fun JsonObject.int(name: String, path: String): Int {
    val primitive = this[name] as? JsonPrimitive
    val value = primitive?.takeUnless { it.isString }?.content?.toIntOrNull()
    return value ?: throw IllegalArgumentException("$path.$name: expected integer")
}

private fun JsonObject.array(name: String, path: String): JsonArray =
    this[name] as? JsonArray ?: throw IllegalArgumentException("$path.$name: expected array")
