package com.reda.kickflow.ui

import com.reda.kickflow.kick.models.CategoryDto
import com.reda.kickflow.kick.models.SubcategoriesResponse
import com.reda.kickflow.kick.models.toDomain
import com.reda.kickflow.ui.screens.appendCategoryPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoriesPagingTest {

    private fun page(ids: List<Long>, nextPageUrl: String?) = SubcategoriesResponse(
        data = ids.map { CategoryDto(id = it, name = "C$it", slug = "c$it", viewers = it) },
        nextPageUrl = nextPageUrl,
    )

    @Test
    fun appendsPageAndReportsMore() {
        val (merged, hasMore) = appendCategoryPage(
            emptyList(),
            page(listOf(1, 2), "https://kick.com/api/v1/subcategories?page=2"),
        )
        assertEquals(listOf(1L, 2L), merged.map { it.id })
        assertTrue(hasMore)
    }

    @Test
    fun dropsDuplicatesAcrossPages() {
        val existing = page(listOf(1, 2), "u").data.map { it.toDomain() }
        val (merged, _) = appendCategoryPage(existing, page(listOf(2, 3), null))
        assertEquals(listOf(1L, 2L, 3L), merged.map { it.id })
    }

    @Test
    fun lastPageReportsNoMore() {
        val (merged, hasMore) = appendCategoryPage(emptyList(), page(listOf(1), null))
        assertEquals(1, merged.size)
        assertFalse(hasMore)
    }
}
