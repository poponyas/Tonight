package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.ui.theme.FieldBackground
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.ui.components.CategoryIllustration
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ActivityCard(
    activity: ActivityListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = FieldBackground.copy(alpha = 0.55f),
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryIllustration(
                categoryName = activity.categoryName,
                modifier = Modifier.fillMaxWidth().size(72.dp),
            )
            Text(
                text = activity.title,
                style = MaterialTheme.typography.titleSmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = activityStartLabel(activity.startsAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ActivityPlaces(activity.availablePlaces, activity.capacity)
        }
    }
}

@Composable
internal fun activityStartLabel(startsAt: OffsetDateTime): String {
    val locale = LocalConfiguration.current.locales[0]
    val datePattern = stringResource(R.string.activity_card_start_format)
    return startsAt.atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(datePattern, locale))
}

@Composable
internal fun ActivityPlaces(availablePlaces: Long, capacity: Int) {
    val hasPlaces = availablePlaces > 0
    val label = stringResource(R.string.activity_card_places, availablePlaces, capacity)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (hasPlaces) Color(0xFFE5F2DF) else Color(0xFFECE8E4),
        contentColor = if (hasPlaces) Color(0xFF175321) else Color(0xFF45413D),
    ) {
        Text(
            // Let narrow cards break the ratio at the separator instead of splitting a number.
            text = label.replace("/", "/\u200B"),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                .clearAndSetSemantics { text = AnnotatedString(label) },
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
