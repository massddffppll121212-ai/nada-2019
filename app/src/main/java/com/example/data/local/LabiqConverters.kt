package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.DelayUnit
import com.example.data.model.MessageSourceType
import com.example.data.model.MessagingPlatform
import com.example.data.model.NudgeMessageType
import com.example.data.model.RelationshipCategory
import com.example.data.model.RepeatUnit
import com.example.data.model.ReplyStyleCategory
import com.example.data.model.ReplyTone
import org.json.JSONArray
import org.json.JSONObject

/**
 * محولات الأنواع (TypeConverters) لقاعدة بيانات Room في تطبيق لَبِق
 */
class LabiqConverters {

    @TypeConverter
    fun fromMessagingPlatform(value: MessagingPlatform): String = value.name

    @TypeConverter
    fun toMessagingPlatform(value: String): MessagingPlatform =
        runCatching { MessagingPlatform.valueOf(value) }.getOrDefault(MessagingPlatform.BOTH)

    @TypeConverter
    fun fromReplyTone(value: ReplyTone): String = value.name

    @TypeConverter
    fun toReplyTone(value: String): ReplyTone =
        runCatching { ReplyTone.valueOf(value) }.getOrDefault(ReplyTone.FRIENDLY)

    @TypeConverter
    fun fromDelayUnit(value: DelayUnit): String = value.name

    @TypeConverter
    fun toDelayUnit(value: String): DelayUnit =
        runCatching { DelayUnit.valueOf(value) }.getOrDefault(DelayUnit.SECONDS)

    @TypeConverter
    fun fromRelationshipCategory(value: RelationshipCategory): String = value.name

    @TypeConverter
    fun toRelationshipCategory(value: String): RelationshipCategory =
        runCatching { RelationshipCategory.valueOf(value) }.getOrDefault(RelationshipCategory.FAMILY)

    @TypeConverter
    fun fromRepeatUnit(value: RepeatUnit): String = value.name

    @TypeConverter
    fun toRepeatUnit(value: String): RepeatUnit =
        runCatching { RepeatUnit.valueOf(value) }.getOrDefault(RepeatUnit.WEEKS)

    @TypeConverter
    fun fromNudgeMessageType(value: NudgeMessageType): String = value.name

    @TypeConverter
    fun toNudgeMessageType(value: String): NudgeMessageType =
        runCatching { NudgeMessageType.valueOf(value) }.getOrDefault(NudgeMessageType.CHECK_IN)

    @TypeConverter
    fun fromMessageSourceType(value: MessageSourceType): String = value.name

    @TypeConverter
    fun toMessageSourceType(value: String): MessageSourceType =
        runCatching { MessageSourceType.valueOf(value) }.getOrDefault(MessageSourceType.MANUAL_SUGGESTION)

    @TypeConverter
    fun fromReplyStyleCategory(value: ReplyStyleCategory): String = value.name

    @TypeConverter
    fun toReplyStyleCategory(value: String): ReplyStyleCategory =
        runCatching { ReplyStyleCategory.valueOf(value) }.getOrDefault(ReplyStyleCategory.WISE_COMPOSED)

    @TypeConverter
    fun fromStringList(list: List<String>): String {
        val jsonArray = JSONArray()
        list.forEach { jsonArray.put(it) }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val jsonArray = JSONArray(raw)
            buildList(jsonArray.length()) {
                for (i in 0 until jsonArray.length()) {
                    add(jsonArray.optString(i))
                }
            }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromStringIntMap(map: Map<String, Int>): String {
        val jsonObject = JSONObject()
        map.forEach { (key, count) -> jsonObject.put(key, count) }
        return jsonObject.toString()
    }

    @TypeConverter
    fun toStringIntMap(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val jsonObject = JSONObject(raw)
            buildMap {
                val keys = jsonObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, jsonObject.optInt(key, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }
}
