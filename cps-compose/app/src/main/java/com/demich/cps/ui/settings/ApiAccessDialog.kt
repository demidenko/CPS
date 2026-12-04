package com.demich.cps.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.demich.cps.fetchstate.FetchResult
import com.demich.cps.fetchstate.FetchResult.Success
import com.demich.cps.fetchstate.FetchState
import com.demich.cps.fetchstate.fetchFlowOf
import com.demich.cps.platforms.clients.niceMessage
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.dialogs.CPSDialog
import com.demich.cps.ui.dialogs.CPSDialogCancelAcceptButtons
import com.demich.cps.utils.rememberSaveableList
import com.sebaslogen.resaca.viewModelScoped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.launch

@Composable
context(scope: SettingsContainerScope)
internal fun <T> ApiAccessSettingsItem(
    value: T,
    itemTitle: String,
    itemSubtitle: @Composable (context(SettingsContainerScope) (T & Any) -> Unit),
    dialogTitle: String,
    fields: List<Pair<String, (T & Any) -> String>>,
    decode: (List<String>) -> T & Any,
    onSave: (T & Any) -> Unit,
    onHelp: (() -> Unit)? = null,
    checkBlock: suspend (T & Any) -> Unit // TODO nullable lambda
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    Subtitled(
        modifier = Modifier.clickable { showDialog = true },
        title = itemTitle,
        subtitle = {
            if (value == null) Text(text = "undefined")
            else {
                val firstEmpty = fields.firstOrNull { it.second(value).isEmpty() }
                if (firstEmpty != null) Text("${firstEmpty.first} is empty")
                else itemSubtitle(value)
            }
        }
    )

    if (showDialog) {
        val initFields = remember {
            fields.map { [title, prop] ->
                Field(title = title, initValue = value?.let { prop(it) } ?: "")
            }
        }

        ApiDialog(
            title = dialogTitle,
            fields = initFields,
            decode = decode,
            onSave = onSave,
            onDismissRequest = { showDialog = false },
            onHelp = onHelp,
            checkBlock = checkBlock
        )
    }
}

private class Field(
    val title: String,
    val initValue: String
)

@Composable
private fun <T: Any> ApiDialog(
    title: String,
    fields: List<Field>,
    decode: (List<String>) -> T,
    onSave: (T) -> Unit,
    onDismissRequest: () -> Unit,
    onHelp: (() -> Unit)?,
    checkBlock: suspend (T) -> Unit
) {
    CPSDialog(
        onDismissRequest = onDismissRequest,
        dismissOnClickOutside = false
    ) {
        ApiAccessEditorHeader(
            modifier = Modifier.fillMaxWidth(),
            title = title,
            onHelp = onHelp
        )

        val states = rememberSaveableList(saver = TextFieldState.Saver) {
            fields.map { TextFieldState(initialText = it.initValue) }
        }

        fields.forEachIndexed { index, field ->
            ApiAccessFieldTextField(
                state = states[index],
                title = field.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        }

        ApiAccessControls(
            modifier = Modifier.padding(top = 8.dp),
            currentValue = { decode(states.map { it.text.toString() }) },
            checkBlock = checkBlock,
            onSave = onSave,
            onCancelRequest = onDismissRequest
        )
    }
}

@Composable
private fun ApiAccessFieldTextField(
    state: TextFieldState,
    title: String,
    modifier: Modifier = Modifier,
    inputTextSize: TextUnit = 15.sp
) {
    val isError by remember(state) {
        computedStateOf { state.text.isBlank() }
    }

    TextField(
        modifier = modifier,
        state = state,
//        onValueChange = { onChangeInput(it.filter { !it.isWhitespace() }) },
        lineLimits = SingleLine,
        textStyle = TextStyle(fontSize = inputTextSize, fontFamily = FontFamily.Monospace),
        label = { Text(text = title, style = CPSDefaults.MonospaceTextStyle) },
        isError = isError
    )
}

@Composable
private fun ApiAccessEditorHeader(
    modifier: Modifier = Modifier,
    title: String,
    onHelp: (() -> Unit)?
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = CPSDefaults.MonospaceTextStyle,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
        )
        if (onHelp != null) {
            CPSIconButton(
                icon = CPSIcons.Help,
                onClick = onHelp
            )
        }
    }
}

@Composable
private fun <T: Any> ApiAccessControls(
    modifier: Modifier = Modifier,
    currentValue: () -> T,
    checkBlock: suspend (T) -> Unit,
    onSave: (T) -> Unit,
    onCancelRequest: () -> Unit
) {
    val viewModel = viewModelScoped { ApiAccessCheckViewModel() }
    val fetchState = viewModel.flowOfFetchState.collectAsState()

    ApiAccessControls(
        modifier = modifier,
        onCancelRequest = onCancelRequest,
        onSaveResuest = {
            onSave(currentValue())
            onCancelRequest()
        },
        onCheckRequest = {
            val access = currentValue()
            viewModel.launchCheck { checkBlock(access) }
        },
        checkFetchState = fetchState::value
    )
}

@Composable
private fun ApiAccessControls(
    modifier: Modifier = Modifier,
    onSaveResuest: () -> Unit,
    onCancelRequest: () -> Unit,
    onCheckRequest: () -> Unit,
    checkFetchState: () -> FetchState<*>?
) {
    val fetchState = checkFetchState()
    Column(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ApiAccessCheckButton(
                modifier = Modifier.align(Alignment.TopStart),
                onCheckRequest = onCheckRequest,
                fetchState = fetchState
            )
            CPSDialogCancelAcceptButtons(
                acceptTitle = "Save",
                onCancelClick = onCancelRequest,
                onAcceptClick = onSaveResuest,
            )
        }
        if (fetchState is FetchResult) {
            ApiAccessCheckResultMessage(
                result = fetchState,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun ApiAccessCheckButton(
    modifier: Modifier = Modifier,
    onCheckRequest: () -> Unit,
    fetchState: FetchState<*>?
) {
    TextButton(
        modifier = modifier,
        enabled = fetchState != Loading,
        onClick = onCheckRequest
    ) {
        val text = when (fetchState) {
            Loading -> "checking..."
            else -> "check"
        }
        Text(text = text)
    }
}

@Composable
private fun ApiAccessCheckResultMessage(
    modifier: Modifier = Modifier,
    result: FetchResult<*>
) {
    val text = when (result) {
        is Failure -> {
            val message = result.exception.niceMessage
            if (message == null) "check failed"
            else "check failed: $message"
        }
        is Success -> "successful check"
    }
    Text(
        text = text,
        modifier = modifier,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold
    )
}

private class ApiAccessCheckViewModel: ViewModel() {

    val flowOfFetchState: StateFlow<FetchState<Unit>?>
        field = MutableStateFlow(null)

    fun launchCheck(
        block: suspend () -> Unit
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            flowOfFetchState.emitAll(fetchFlowOf(block))
        }
    }
}