@file:OptIn(ExperimentalSerializationApi::class)

package com.c0replayer.core.network.json

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Gemeinsame, nachsichtige JSON-Konfiguration für alle Fremd-APIs. */
object C0reNetworkJson {
    val default: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }
}

// --- Tolerante Konvertierungen für JsonElement (Zahlen als String, Int, Double oder leer) -------------------------

/** Liefert den Inhalt eines Primitivs als String; `null`, leere Strings, Arrays und Objekte ergeben `null`. */
fun JsonElement?.flexString(): String? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> content.takeIf { it.isNotBlank() }
    else -> null
}

fun JsonElement?.flexLong(): Long? {
    val text = flexString()?.trim() ?: return null
    return text.toLongOrNull()
        ?: text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.toLong()
}

fun JsonElement?.flexInt(): Int? = flexLong()?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

fun JsonElement?.flexDouble(): Double? =
    flexString()?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }

fun JsonElement?.flexBoolean(): Boolean? = when (flexString()?.trim()?.lowercase()) {
    "1", "true", "yes" -> true
    "0", "false", "no" -> false
    else -> null
}

/** Arrays werden zu String-Listen, ein einzelnes Primitiv zu einer einelementigen Liste. */
fun JsonElement?.flexStringList(): List<String> = when (this) {
    is JsonArray -> mapNotNull { it.flexString() }
    is JsonPrimitive -> listOfNotNull(flexString())
    else -> emptyList()
}

/** Zugriff auf ein Feld, falls das Element ein Objekt ist (Xtream liefert gelegentlich `[]` statt `{}`). */
operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)

// --- Serializer-Bausteine ------------------------------------------------------------------------------------------

/** Basis für tolerante Serializer: dekodiert das rohe JsonElement und konvertiert es per [convert]. */
abstract class FlexibleSerializer<T : Any>(
    name: String,
    private val convert: (JsonElement) -> T?,
) : KSerializer<T?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): T? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: JsonPrimitive(decoder.decodeString())
        return convert(element)
    }

    override fun serialize(encoder: Encoder, value: T?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value.toString())
    }
}

object FlexibleStringSerializer : FlexibleSerializer<String>("c0re.FlexibleString", { it.flexString() })
object FlexibleIntSerializer : FlexibleSerializer<Int>("c0re.FlexibleInt", { it.flexInt() })
object FlexibleLongSerializer : FlexibleSerializer<Long>("c0re.FlexibleLong", { it.flexLong() })
object FlexibleDoubleSerializer : FlexibleSerializer<Double>("c0re.FlexibleDouble", { it.flexDouble() })
object FlexibleBooleanSerializer : FlexibleSerializer<Boolean>("c0re.FlexibleBoolean", { it.flexBoolean() })

/** Liste von Strings, die auch ein einzelnes Primitiv, `null` oder gemischte Typen verträgt. */
object FlexibleStringListSerializer : KSerializer<List<String>> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("c0re.FlexibleStringList", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): List<String> {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return listOf(decoder.decodeString())
        return element.flexStringList()
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeString(value.joinToString(","))
    }
}

/** Kleine Text-Helfer für Metadaten. */
internal object MetaText {
    private val yearRegex = Regex("(?<!\\d)(18|19|20)\\d{2}(?!\\d)")
    private val digits = Regex("\\d+")

    /** Erstes plausibles Jahr aus Freitext ("2019–2021", "2020-05-01") oder `null`. */
    fun year(text: String?): Int? = text?.let { yearRegex.find(it)?.value?.toIntOrNull() }

    /** Laufzeit in Sekunden aus Angaben wie "120 min", "1h 30m" oder "01:30:00". */
    fun runtimeSeconds(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        val clock = text.trim().split(':')
        if (clock.size in 2..3 && clock.all { it.trim().toLongOrNull() != null }) {
            return clock.fold(0L) { acc, part -> acc * 60 + part.trim().toLong() }
        }
        val lower = text.lowercase()
        val hours = Regex("(\\d+)\\s*h").find(lower)?.groupValues?.get(1)?.toLongOrNull()
        val minutes = Regex("(\\d+)\\s*m").find(lower)?.groupValues?.get(1)?.toLongOrNull()
        if (hours != null || minutes != null) return (hours ?: 0) * 3600 + (minutes ?: 0) * 60
        return digits.find(lower)?.value?.toLongOrNull()?.let { it * 60 }
    }
}
