package com.demich.cps.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.material.ProvideTextStyle
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.demich.cps.ui.CPSFontSize
import com.demich.cps.ui.dialogs.CPSDialogMultiSelectEnum
import com.demich.cps.ui.dialogs.CPSDialogSelect
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectItemAsState
import com.demich.cps.utils.collectUntilFirst
import com.demich.cps.utils.onNotNull
import com.demich.datastore_itemized.DataStoreItem
import com.demich.datastore_itemized.saveIn
import kotlinx.coroutines.launch

@Composable
context(scope: SettingsContainerScope)
fun <T> Select(
    title: String,
    description: String = "",
    options: Iterable<T>,
    selected: T,
    optionTitle: @Composable (T) -> Unit,
    onChange: (T) -> Unit
) {
    var showChangeDialog by rememberSaveable { mutableStateOf(false) }

    ItemWithTrailer(
        title = title,
        description = description
    ) {
        TextButton(onClick = { showChangeDialog = true }) {
            ProvideTextStyle(TextStyle(fontSize = CPSFontSize.settingsTitle, color = cpsColors.accent)) {
                optionTitle(selected)
            }
        }
    }

    if (showChangeDialog) {
        CPSDialogSelect(
            title = title,
            options = options,
            initSelected = selected,
            optionTitle = optionTitle,
            onDismissRequest = { showChangeDialog = false },
            onSelectOption = onChange
        )
    }
}

@Composable
context(scope: SettingsContainerScope)
fun <T> Select(
    title: String,
    description: String = "",
    item: DataStoreItem<T>,
    options: Iterable<T>,
    optionTitle: @Composable (T) -> Unit
) {
    val scope = backgroundCoroutineScope
    val selected by collectItemAsState { item }

    Select(
        title = title,
        description = description,
        options = options,
        selected = selected,
        optionTitle = optionTitle,
        onChange = {
            item.saveIn(scope, it)
        }
    )
}

@Composable
context(scope: SettingsContainerScope)
fun <T> SelectSubtitled(
    title: String,
    options: Iterable<T>,
    selected: T,
    optionTitle: @Composable (T) -> Unit,
    onChange: (T) -> Unit
) {
    var showChangeDialog by rememberSaveable { mutableStateOf(false) }

    Subtitled(
        modifier = Modifier.clickable { showChangeDialog = true },
        title = title,
        subtitle = { optionTitle(selected) }
    )

    if (showChangeDialog) {
        CPSDialogSelect(
            title = title,
            options = options,
            initSelected = selected,
            optionTitle = optionTitle,
            onDismissRequest = { showChangeDialog = false },
            onSelectOption = onChange
        )
    }
}

@Composable
context(scope: SettingsContainerScope)
fun <T> SelectSubtitled(
    title: String,
    item: DataStoreItem<T>,
    options: Iterable<T>,
    onOptionSaved: suspend (T) -> Unit,
    optionTitle: @Composable (T) -> Unit
) {
    val selected by collectItemAsState { item }
    val scope = backgroundCoroutineScope

    SelectSubtitled(
        title = title,
        options = options,
        selected = selected,
        optionTitle = optionTitle,
        onChange = {
            scope.launch {
                item.save(it)
                onOptionSaved(it)
            }
        }
    )
}

@Composable
context(scope: SettingsContainerScope)
fun <T: Enum<T>> SelectEnum(
    title: String,
    description: String = "",
    item: DataStoreItem<T>,
    options: Iterable<T>,
    optionTitle: @Composable (T) -> Unit = { Text(text = it.name) }
) {
    Select(
        title = title,
        description = description,
        item = item,
        options = options,
        optionTitle = optionTitle
    )
}

@Composable
context(scope: SettingsContainerScope)
fun <T: Enum<T>> MultiSelectEnum(
    title: String,
    item: DataStoreItem<Set<T>>,
    options: Iterable<T>,
    optionName: (T) -> String = { it.name },
    onNewSelected: suspend (Set<T>) -> Unit,
    optionContent: @Composable (T) -> Unit = { Text(text = optionName(it)) }
) {
    var showChangeDialog by rememberSaveable { mutableStateOf(false) }

    SubtitledByValue(
        item = item,
        title = title,
        modifier = Modifier.clickable { showChangeDialog = true }
    ) { newsFeeds ->
        Subtitle(
            selected = newsFeeds,
            name = optionName
        )
    }

    if (showChangeDialog) {
        val selectedState = item.collectUntilFirst()
        selectedState.onNotNull { selected ->
            val scope = backgroundCoroutineScope
            CPSDialogMultiSelectEnum(
                title = title,
                options = options,
                initSelected = selected,
                optionContent = optionContent,
                onDismissRequest = { showChangeDialog = false },
                onSaveSelected = {
                    scope.launch {
                        item.save(it)
                        onNewSelected(it - selected)
                    }
                }
            )
        }
    }
}