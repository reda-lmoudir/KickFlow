package com.reda.kickflow.kick.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SubcategoriesResponse(
    val data: List<CategoryDto> = emptyList(),
    @SerialName("next_page_url")
    val nextPageUrl: String? = null,
)

@Serializable
data class CategoryBannerDto(
    val url: String? = null,
)

@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val slug: String,
    val viewers: Long = 0,
    val banner: CategoryBannerDto? = null,
)

data class Category(
    val id: Long,
    val name: String,
    val slug: String,
    val viewers: Long,
    val bannerUrl: String? = null,
)

fun CategoryDto.toDomain(): Category = Category(
    id = id,
    name = name,
    slug = slug,
    viewers = viewers,
    bannerUrl = banner?.url,
)
