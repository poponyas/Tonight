package com.example.tonight.feature.profile.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import coil3.compose.AsyncImage

@Composable
internal fun ProfileAvatar(
    displayName: String,
    imageSource: String?,
    initialStyle: TextStyle,
    modifier: Modifier = Modifier,
    initials: String = displayName.trim().take(1).uppercase(),
    onImageError: ((String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var imageLoaded by remember(imageSource) { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (!imageLoaded) {
                Text(text = initials, style = initialStyle)
            }
            if (imageSource != null) {
                AsyncImage(
                    model = imageSource,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onSuccess = { imageLoaded = true },
                    onError = {
                        imageLoaded = false
                        onImageError?.invoke(imageSource)
                    },
                )
            }
        }
    }
}
