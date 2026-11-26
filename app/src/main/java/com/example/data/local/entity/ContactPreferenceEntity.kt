package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DefaultReplyCategories
import com.example.data.model.ReplyTone

/**
 * جدول تفضيلات جهات الاتصال:
 * يحفظ النبرة المفضلة لكل جهة اتصال وترتيب التصنيفات بحيث يرتفع التصنيف
 * الأكثر اختياراً من قِبل المستخدم إلى السطور الأولى تلقائياً.
 */
@Entity(tableName = "contact_preferences")
data class ContactPreferenceEntity(
    @PrimaryKey
    val normalizedPhone: String,
    val displayName: String = "",
    val preferredTone: ReplyTone = ReplyTone.FRIENDLY,
    val orderedCategories: List<String> = DefaultReplyCategories.DEFAULT_ORDER,
    val categoryUsageCounts: Map<String, Int> = emptyMap(),
    val lastUsedCategory: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    /**
     * يُحدّث عدّاد استخدام التصنيف المختار ويُعيد ترتيب القائمة بحيث تصعد
     * التصنيفات الأكثر استخداماً إلى السطور الأولى.
     */
    fun withCategorySelected(
        category: String,
        newTone: ReplyTone? = null,
        updatedName: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): ContactPreferenceEntity {
        val trimmedCategory = category.trim()
        if (trimmedCategory.isEmpty()) return this

        val updatedCounts = categoryUsageCounts.toMutableMap()
        updatedCounts[trimmedCategory] = (updatedCounts[trimmedCategory] ?: 0) + 1

        val allCategories = (orderedCategories + trimmedCategory).distinct()
        val reordered = allCategories.sortedWith(
            compareByDescending<String> { updatedCounts[it] ?: 0 }
                .thenByDescending { it == trimmedCategory }
                .thenBy { orderedCategories.indexOf(it).let { idx -> if (idx == -1) Int.MAX_VALUE else idx } }
        )

        return copy(
            displayName = updatedName?.takeIf { it.isNotBlank() } ?: displayName,
            preferredTone = newTone ?: preferredTone,
            orderedCategories = reordered,
            categoryUsageCounts = updatedCounts,
            lastUsedCategory = trimmedCategory,
            updatedAt = nowMillis,
        )
    }
}
