package com.example.tonight.feature.feed.presentation.activity_form

import androidx.compose.foundation.layout.Spacer
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.ui.theme.BorderColor
import com.example.tonight.ui.theme.DarkGreen
import com.example.tonight.ui.theme.FieldBackground
import com.example.tonight.ui.theme.PrimaryText
import com.example.tonight.ui.theme.ScreenBackground
import com.example.tonight.ui.theme.SoftGreen

@Composable
fun ActivityInput(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    @StringRes error: Int?,
    modifier: Modifier = Modifier,
    @StringRes hint: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    optional: Boolean = false,
) {
    val message = error ?: hint
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ActivityFormLabel(label, optional)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FieldBackground,
                unfocusedContainerColor = FieldBackground,
                disabledContainerColor = FieldBackground,
                errorContainerColor = MaterialTheme.colorScheme.errorContainer,
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                cursorColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = BorderColor,
                disabledBorderColor = BorderColor,
            ),
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            maxLines = if (singleLine) 1 else 6,
            isError = error != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                keyboardType = keyboardType,
                imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
            ),
        )
        if (message != null) {
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ActivityFormLabel(@StringRes label: Int, optional: Boolean = false) {
    if (optional) {
        val labelText = stringResource(label)
        val optionalText = stringResource(R.string.activity_form_optional_suffix)
        val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            text = buildAnnotatedString {
                append(labelText)
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = secondaryColor)) {
                    append(optionalText)
                }
            },
            style = MaterialTheme.typography.labelLarge,
        )
    } else {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ActivityCategoryField(
    options: ActivityFormOptions<Category>,
    selected: Category?,
    enabled: Boolean,
    hasError: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (Category) -> Unit,
    onRetry: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val categories = (options as? ActivityFormOptions.Ready)?.items.orEmpty()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        Column {
            ActivityFormChoice(
                label = R.string.activity_form_category,
                value = selected?.name ?: stringResource(
                    if (options == ActivityFormOptions.Loading) R.string.activity_form_categories_loading
                    else R.string.activity_form_category_choose,
                ),
                enabled = enabled && categories.isNotEmpty(),
                dropdown = true,
                onClick = {
                    focus.clearFocus()
                    expanded = !expanded
                },
            )
            if (expanded && enabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = ScreenBackground,
                    border = BorderStroke(1.dp, BorderColor),
                ) {
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        categories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.name, style = MaterialTheme.typography.bodyLarge) },
                                onClick = {
                                    expanded = false
                                    onSelect(category)
                                },
                            )
                        }
                    }
                }
            }
        }
        if (options == ActivityFormOptions.Error) {
            ActivityFormRetry(R.string.activity_form_categories_error, enabled, onRetry)
        } else if (options is ActivityFormOptions.Ready && categories.isEmpty()) {
            ActivityFormRetry(R.string.activity_form_categories_empty, enabled, onRetry)
        }
        if (hasError) ActivityFormError(R.string.activity_form_category_error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityInterestFields(
    state: ActivityFormState,
    enabled: Boolean,
    onDraftChange: ((ActivityFormDraft) -> ActivityFormDraft) -> Unit,
    onRetry: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val options = state.interests ?: return
    if (options is ActivityFormOptions.Ready && options.items.isEmpty()) return
    Column {
        ActivityFormLabel(R.string.activity_form_interests, optional = true)
        when (options) {
            ActivityFormOptions.Loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
            ActivityFormOptions.Error -> ActivityFormRetry(R.string.activity_form_interests_error, enabled, onRetry)
            is ActivityFormOptions.Ready -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                options.items.forEach { interest ->
                    FilterChip(
                        selected = interest.id in state.draft.interestIds,
                        enabled = enabled,
                        onClick = {
                            focus.clearFocus()
                            onDraftChange { draft ->
                                if (draft.category?.id != interest.categoryId) {
                                    draft
                                } else {
                                    val ids = draft.interestIds
                                    draft.copy(interestIds = if (interest.id in ids) ids - interest.id else ids + interest.id)
                                }
                            }
                        },
                        label = { Text(interest.name, modifier = Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = FieldBackground,
                            labelColor = PrimaryText,
                            selectedContainerColor = SoftGreen,
                            selectedLabelColor = DarkGreen,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = enabled, selected = interest.id in state.draft.interestIds,
                            borderColor = BorderColor, selectedBorderColor = SoftGreen,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun ActivityFormChoice(
    @StringRes label: Int,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    dropdown: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = FieldBackground,
                contentColor = PrimaryText,
                disabledContainerColor = FieldBackground,
            ),
            border = BorderStroke(1.dp, BorderColor),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(12.dp))
            }
            Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(
                if (dropdown) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.ArrowForwardIos,
                null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun ActivityFormRetry(@StringRes message: Int, enabled: Boolean, onRetry: () -> Unit) {
    val focus = LocalFocusManager.current
    ActivityFormError(message)
    TextButton(onClick = { focus.clearFocus(); onRetry() }, enabled = enabled) { Text(stringResource(R.string.feed_retry)) }
}

@Composable
fun ActivityFormError(@StringRes message: Int) {
    Text(
        text = stringResource(message),
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}
