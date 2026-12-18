package com.example.tonight.feature.auth.presentation.components

import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.components.TextAction
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R

@Composable
fun AuthCodeContent(
    title: String,
    description: String,
    code: String,
    resendSeconds: Int,
    errorMessage: String?,
    isCodeInvalid: Boolean,
    canConfirm: Boolean,
    onCodeChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    codeLength: Int,
    showResend: Boolean = true,
    canResend: Boolean = true,
    progressMessage: String? = null,
    confirmLabel: String = stringResource(R.string.auth_code_confirm),
    beforeConfirm: @Composable () -> Unit = {},
    revealCodeError: Boolean = false,
) {
    val focusManager = LocalFocusManager.current
    val confirm = {
        if (canConfirm) {
            focusManager.clearFocus()
            onConfirm()
        }
    }

    Box(modifier) {
        AuthLayout(
            modifier = Modifier.pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
        ) {
            AuthCard(title = title) {
                Text(
                    text = description,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                EmailCodeField(
                    code = code,
                    codeLength = codeLength,
                    onCodeChanged = onCodeChanged,
                    isError = isCodeInvalid,
                    onConfirm = confirm,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                if (errorMessage != null) {
                    val errorRequester = remember { BringIntoViewRequester() }
                    LaunchedEffect(errorMessage, revealCodeError) {
                        if (revealCodeError) errorRequester.bringIntoView()
                    }
                    Text(
                        text = errorMessage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .bringIntoViewRequester(errorRequester),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                if (resendSeconds > 0) {
                    Text(
                        text = stringResource(
                            R.string.auth_code_resend_countdown,
                            resendSeconds / 60,
                            resendSeconds % 60
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                } else if (showResend) {
                    TextAction(
                        text = stringResource(R.string.auth_code_resend),
                        onClick = onResend,
                        enabled = canResend,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 12.dp)
                    )
                }

                beforeConfirm()

                if (progressMessage != null) {
                    Text(
                        text = progressMessage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                PrimaryButton(
                    text = confirmLabel,
                    onClick = confirm,
                    enabled = canConfirm
                )

                if (footer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        footer()
                    }
                }
            }
        }

        BackButtonRow(
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun EmailCodeField(
    code: String,
    codeLength: Int,
    onCodeChanged: (String) -> Unit,
    isError: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    BasicTextField(
        value = TextFieldValue(text = code, selection = TextRange(code.length)),
        onValueChange = { value ->
            if (value.text != code) {
                onCodeChanged(value.text)
                if (code.length < codeLength &&
                    value.text.count { it in '0'..'9' } >= codeLength
                ) {
                    focusManager.clearFocus()
                }
            }
        },
        modifier = modifier
            .widthIn(max = 256.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onConfirm() }),
        decorationBox = { innerTextField ->
            Box {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(codeLength) { index ->
                        val active = focused && index == code.length
                        val borderColor = when {
                            isError -> colors.error
                            active -> colors.primary
                            else -> colors.outlineVariant
                        }
                        val shape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .background(
                                    if (isError) colors.errorContainer else colors.surface,
                                    shape
                                )
                                .border(if (active) 2.dp else 1.dp, borderColor, shape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = code.getOrNull(index)?.toString().orEmpty(),
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                    }
                }
                Box(Modifier.matchParentSize(), propagateMinConstraints = true) {
                    innerTextField()
                }
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }
                )
            }
        }
    )
}
