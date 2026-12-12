package com.example.tonight.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.tonight.R

@Composable
fun CategoryIllustration(categoryName: String, modifier: Modifier = Modifier) {
    val drawable = when (categoryName.trim().lowercase()) {
        "досуг" -> R.drawable.ic_category_leisure
        "спорт", "активный отдых" -> R.drawable.ic_category_sports
        "культура" -> R.drawable.ic_category_culture
        "музыка" -> R.drawable.ic_category_music
        "киберспорт", "игры" -> R.drawable.ic_category_esports
        "образование" -> R.drawable.ic_category_education
        "путешествия" -> R.drawable.ic_category_travel
        "общение" -> R.drawable.ic_category_social
        "творчество" -> R.drawable.ic_category_creativity
        "гастрономия", "еда и напитки" -> R.drawable.ic_category_food
        else -> R.drawable.ic_category_default
    }

    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = modifier,
    )
}
