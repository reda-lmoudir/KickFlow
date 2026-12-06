package com.reda.kickflow.kick

import com.reda.kickflow.kick.models.SubcategoriesResponse
import com.reda.kickflow.kick.models.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryParsingTest {

    private val sampleJson = """
        {
          "current_page": 1,
          "data": [
            {"id": 15, "category_id": 2, "name": "Just Chatting", "slug": "just-chatting",
             "tags": ["IRL"], "viewers": 273736, "is_fallback": true},
            {"id": 157, "category_id": 3, "name": "Garena Free Fire", "slug": "Garena-Free-Fire",
             "viewers": 1204}
          ],
          "next_page_url": "https://kick.com/api/v1/subcategories?page=2",
          "per_page": 10,
          "total": 42
        }
    """.trimIndent()

    @Test
    fun decodesCategoriesPage() {
        val response = kickJson.decodeFromString<SubcategoriesResponse>(sampleJson)
        assertEquals(2, response.data.size)
        assertEquals("https://kick.com/api/v1/subcategories?page=2", response.nextPageUrl)

        val first = response.data[0].toDomain()
        assertEquals(15L, first.id)
        assertEquals("Just Chatting", first.name)
        assertEquals("just-chatting", first.slug)
        assertEquals(273736L, first.viewers)
        assertEquals(1204L, response.data[1].toDomain().viewers)
    }

    @Test
    fun decodesCategoryBannerUrl() {
        val response = kickJson.decodeFromString<SubcategoriesResponse>(
            """{"data": [{"id": 15, "name": "Just Chatting", "slug": "just-chatting",
              "viewers": 273736,
              "banner": {"url": "https://files.kick.com/images/subcategories/15/banner/conversion/x-banner.webp"}},
              {"id": 157, "name": "Garena Free Fire", "slug": "Garena-Free-Fire", "viewers": 1204}]}""",
        )
        assertEquals(
            "https://files.kick.com/images/subcategories/15/banner/conversion/x-banner.webp",
            response.data[0].toDomain().bannerUrl,
        )
        assertNull(response.data[1].toDomain().bannerUrl)
    }

    @Test
    fun decodesEmptyPage() {
        val response = kickJson.decodeFromString<SubcategoriesResponse>(
            """{"data": [], "next_page_url": null}""",
        )
        assertEquals(0, response.data.size)
        assertNull(response.nextPageUrl)
    }
}
