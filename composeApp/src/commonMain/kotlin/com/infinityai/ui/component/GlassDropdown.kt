package com.infinityai.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.infinityai.ui.theme.GlassTypography

@Composable
fun GlassDropdown(
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var textFieldSize by remember { mutableStateOf(Size.Zero) }

    Box(modifier = modifier) {
        GlassTextField(
            value = selectedOption,
            onValueChange = {},
            readOnly = true,
            trailingIcon = {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.clickable { expanded = !expanded },
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    textFieldSize = coordinates.size.toSize()
                }
                .clickable { expanded = !expanded }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .width(with(LocalDensity.current) { textFieldSize.width.toDp() })
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) // Solid-ish background for readability
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            style = GlassTypography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onOptionSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun <T> GlassRichDropdown(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    trigger: @Composable (T, Boolean) -> Unit, // item, isExpanded
    itemContent: @Composable (T, Boolean) -> Unit, // item, isSelected
    modifier: Modifier = Modifier,
    menuWidth: androidx.compose.ui.unit.Dp? = null,
    maxHeight: androidx.compose.ui.unit.Dp = 400.dp
) {
    var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var triggerSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Size.Zero) }
    val density = LocalDensity.current

    Box(modifier = modifier) {
        // Trigger
        Box(
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    triggerSize = coordinates.size.toSize()
                }
                .clickable { expanded = !expanded }
        ) {
            trigger(selectedItem, expanded)
        }

        // Custom Dropdown Popup with Animation
        androidx.compose.ui.window.Popup(
            alignment = Alignment.TopStart,
            offset = androidx.compose.ui.unit.IntOffset(0, with(density) { triggerSize.height.toInt() }),
            onDismissRequest = { expanded = false }
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = expanded,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
            ) {
                GlassSurface(
                    modifier = Modifier
                        .width(menuWidth ?: with(density) { triggerSize.width.toDp() })
                        .heightIn(max = maxHeight)
                        .padding(top = 4.dp), 
                    shape = RoundedCornerShape(12.dp),
                    alpha = 0.95f
                ) {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.padding(8.dp)
                    ) {
                        items(items.size) { index ->
                            val item = items[index]
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onItemSelected(item)
                                        expanded = false
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                itemContent(item, item == selectedItem)
                            }
                        }
                    }
                }
            }
        }
    }
}
