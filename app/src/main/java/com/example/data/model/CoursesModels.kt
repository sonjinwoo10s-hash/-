package com.example.data.model

object CourseFilterKeys {
    const val ALL = "الكل"
    const val FAVORITES = "المحفوظة / المفضلة"
    const val FEATURED = "الدورات المميزة"
    const val DEFAULT_CATEGORY = "العلوم الشرعية"
}

data class CourseFilterChip(
    val key: String,
    val label: String,
    val count: Int
)

data class IslamicCourse(
    val id: String,
    val title: String,
    val instructor: String,
    val category: String = CourseFilterKeys.DEFAULT_CATEGORY,
    val season: String = "",
    val description: String = "",
    val url: String,
    val isFeatured: Boolean = false
)

data class CoursesUiState(
    val courses: List<IslamicCourse> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
    val searchQuery: String = "",
    val selectedFilter: String = CourseFilterKeys.ALL,
    val activeWebCourse: IslamicCourse? = null,
    val errorMessage: String? = null
)
