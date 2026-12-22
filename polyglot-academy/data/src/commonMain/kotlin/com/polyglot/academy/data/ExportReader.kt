package com.polyglot.academy.data

import com.polyglot.academy.core.model.Achievement
import com.polyglot.academy.core.model.AssessmentResult
import com.polyglot.academy.core.model.Bookmark
import com.polyglot.academy.core.model.Conversation
import com.polyglot.academy.core.model.ConversationTurn
import com.polyglot.academy.core.model.ExerciseAttempt
import com.polyglot.academy.core.model.LessonProgress
import com.polyglot.academy.core.model.Mistake
import com.polyglot.academy.core.model.Note
import com.polyglot.academy.core.model.ReadingPassage
import com.polyglot.academy.core.model.ReviewLog
import com.polyglot.academy.core.model.ReviewState
import com.polyglot.academy.core.model.SavedPhrase
import com.polyglot.academy.core.model.StudySession
import com.polyglot.academy.core.model.VocabularyItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads an export file (ENG-08) straight into its records, one item at a time, instead of building a tree of
 * the whole file first: a 40 MB backup restores within a 256 MB heap. An item that cannot be read is skipped
 * and counted, as before; one bad item never fails the file.
 */
internal class ExportContents {
    var format: String? = null
    var version: Int? = null
    var profile: JsonElement? = null
    var settings: JsonElement? = null
    /** Sections present in the file, with the items read and the items skipped. */
    val lists = linkedMapOf<String, List<Any>>()
    val skipped = linkedMapOf<String, Int>()
    var usageDays: Map<String, Map<String, Int>>? = null
    var cloudDays: Map<String, com.polyglot.academy.core.ai.CloudDay>? = null

    @Suppress("UNCHECKED_CAST")
    fun <T> list(key: String): List<T> = (lists[key] ?: emptyList()) as List<T>
    operator fun contains(key: String) = key in lists || (key == "usageDays" && usageDays != null) || (key == "cloudDays" && cloudDays != null)
}

/** One review log line of an export, with its language. */
@kotlinx.serialization.Serializable
internal data class ExportedLog(val log: ReviewLog, val language: String)

/** Decodes one item on its own; a broken item becomes null instead of failing the whole list. */
private class Tolerant<T : Any>(private val item: KSerializer<T>) : KSerializer<T?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
    override fun deserialize(decoder: Decoder): T? {
        val json = decoder as JsonDecoder
        val element = json.decodeJsonElement()
        return runCatching { json.json.decodeFromJsonElement(item, element) }.getOrNull()
    }
    override fun serialize(encoder: Encoder, value: T?) = error("read only")
}

internal object ExportReader : KSerializer<ExportContents> {
    private val sections: List<Pair<String, KSerializer<out Any>>> = listOf(
        "lessonProgress" to LessonProgress.serializer(), "assessments" to AssessmentResult.serializer(),
        "attempts" to ExerciseAttempt.serializer(), "sessions" to StudySession.serializer(), "achievements" to Achievement.serializer(),
        "reviewStates" to ReviewState.serializer(), "reviewLogs" to ExportedLog.serializer(), "userVocabulary" to VocabularyItem.serializer(),
        "savedPhrases" to SavedPhrase.serializer(), "mistakes" to Mistake.serializer(), "stories" to ReadingPassage.serializer(),
        "bookmarks" to Bookmark.serializer(), "conversations" to Conversation.serializer(), "conversationTurns" to ConversationTurn.serializer(),
        "notes" to Note.serializer(), "contentReports" to com.polyglot.academy.core.model.ContentReport.serializer(),
        "lessonFeedback" to com.polyglot.academy.core.model.LessonFeedback.serializer(),
    )
    private val usageSerializer = MapSerializer(String.serializer(), MapSerializer(String.serializer(), Int.serializer()))
    private val cloudSerializer = MapSerializer(String.serializer(), com.polyglot.academy.core.ai.CloudDay.serializer())
    private const val FIXED = 6

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("PolyglotExport") {
        element("format", JsonElement.serializer().descriptor, isOptional = true)
        element("version", JsonElement.serializer().descriptor, isOptional = true)
        element("profile", JsonElement.serializer().descriptor, isOptional = true)
        element("settings", JsonElement.serializer().descriptor, isOptional = true)
        element("usageDays", JsonElement.serializer().descriptor, isOptional = true)
        element("cloudDays", JsonElement.serializer().descriptor, isOptional = true)
        sections.forEach { (name, _) -> element(name, ListSerializer(JsonElement.serializer()).descriptor, isOptional = true) }
    }

    override fun deserialize(decoder: Decoder): ExportContents {
        val json = decoder as JsonDecoder
        val out = ExportContents()
        val c = json.beginStructure(descriptor)
        while (true) {
            val i = c.decodeElementIndex(descriptor)
            if (i == CompositeDecoder.DECODE_DONE) break
            when (i) {
                0 -> out.format = (c.decodeSerializableElement(descriptor, i, JsonElement.serializer()) as? JsonPrimitive)?.content
                1 -> out.version = (c.decodeSerializableElement(descriptor, i, JsonElement.serializer()) as? JsonPrimitive)?.content?.toIntOrNull()
                2 -> out.profile = c.decodeSerializableElement(descriptor, i, JsonElement.serializer())
                3 -> out.settings = c.decodeSerializableElement(descriptor, i, JsonElement.serializer())
                4 -> out.usageDays = c.decodeSerializableElement(descriptor, i, JsonElement.serializer()).let { runCatching { json.json.decodeFromJsonElement(usageSerializer, it) }.getOrNull() }.orEmpty()
                5 -> out.cloudDays = c.decodeSerializableElement(descriptor, i, JsonElement.serializer()).let { runCatching { json.json.decodeFromJsonElement(cloudSerializer, it) }.getOrNull() }.orEmpty()
                else -> {
                    val (name, item) = sections[i - FIXED]
                    @Suppress("UNCHECKED_CAST")
                    val items = c.decodeSerializableElement(descriptor, i, ListSerializer(Tolerant(item as KSerializer<Any>)))
                    val kept = items.filterNotNull()
                    out.skipped[name] = items.size - kept.size
                    out.lists[name] = kept
                }
            }
        }
        c.endStructure(descriptor)
        return out
    }

    override fun serialize(encoder: Encoder, value: ExportContents) = error("read only")

    /** Null when [text] is not a JSON object. */
    fun read(text: String): ExportContents? = runCatching {
        if (!text.trimStart().startsWith("{")) return null
        storeJson.decodeFromString(this, text)
    }.getOrNull()
}
