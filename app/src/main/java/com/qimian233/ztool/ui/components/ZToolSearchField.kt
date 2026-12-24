package com.qimian233.ztool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.ZToolFontFamilyTextStyle

/** A themed search input for content with an inline result list. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZToolSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    if (LocalZToolThemeSpec.current.style == FrontendStyle.Bios) {
        var focused by remember { mutableStateOf(false) }
        ZToolTwoStageTextEditBox(
            modifier = modifier.fillMaxWidth(),
            singleLine = true,
            moveDownExitsEdit = true,
            showBrowseRing = false
        ) {
            val browseHighlighted = isBrowseFocused && !isEditing
            val borderColor = if (focused || browseHighlighted) BiosColors.Yellow else BiosColors.LightGray
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (browseHighlighted) BiosColors.Red else BiosColors.Blue)
                    .border(1.dp, borderColor)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "[/",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BiosColors.Yellow
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (browseHighlighted) BiosColors.White else BiosColors.LightGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        state = state,
                        textStyle = LocalTextStyle.current.merge(
                            MaterialTheme.typography.bodyMedium.copy(color = BiosColors.Yellow)
                        ),
                        cursorBrush = SolidColor(BiosColors.Yellow),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = {
                            focusManager.clearFocus()
                            onSearch(state.text.toString())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                    )
                }
                if (state.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "[X]",
                        style = MaterialTheme.typography.labelLarge,
                        color = BiosColors.Yellow,
                        modifier = Modifier.clickable { state.setTextAndPlaceCursorAtEnd("") }
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BiosColors.Yellow
                )
            }
        }
        return
    }

    if (LocalZToolThemeSpec.current.style == FrontendStyle.Miuix) {
        var expanded by remember { mutableStateOf(false) }
        ZToolTwoStageTextEditBox(
            modifier = modifier.fillMaxWidth(),
            singleLine = true,
            moveDownExitsEdit = true,
            browseRingShape = CircleShape
        ) {
            top.yukonga.miuix.kmp.basic.InputField(
                query = state.text.toString(),
                onQueryChange = state::setTextAndPlaceCursorAtEnd,
                onSearch = {
                    expanded = false
                    focusManager.clearFocus()
                    onSearch(it)
                },
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.fillMaxWidth(),
                label = placeholder,
                textStyle = ZToolFontFamilyTextStyle
            )
        }
        return
    }

    val searchBarState = rememberSearchBarState()
    val containerColor = SearchBarDefaults.colors().containerColor
    ZToolTwoStageTextEditBox(
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        moveDownExitsEdit = true,
        browseRingShape = CircleShape
    ) {
        SearchBarDefaults.InputField(
            textFieldState = state,
            searchBarState = searchBarState,
            onSearch = {
                focusManager.clearFocus()
                onSearch(it)
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(ZToolIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (state.text.isNotEmpty()) {
                    IconButton(
                        onClick = { state.setTextAndPlaceCursorAtEnd("") },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(
                            ZToolIcons.Close,
                            contentDescription = stringResource(R.string.common_search_clear_button)
                        )
                    }
                }
            },
            colors = SearchBarDefaults.inputFieldColors(
                focusedContainerColor = containerColor,
                unfocusedContainerColor = containerColor
            )
        )
    }
}
