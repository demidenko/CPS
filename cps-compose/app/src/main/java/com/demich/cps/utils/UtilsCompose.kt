package com.demich.cps.utils

import android.annotation.SuppressLint
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.material.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

val context: Context
    @Composable
    @ReadOnlyComposable
    inline get() = LocalContext.current


@Composable
fun ProvideContentColor(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides color, content = content)
}

inline fun <T: Any> State<T?>.onNotNull(block: (T) -> Unit) {
    value?.let(block)
}

private object StateOfNothing : State<Nothing?> {
    override val value: Nothing?
        get() = null
}

@Stable
fun <T> stateOfNull(): State<T?> = StateOfNothing

inline fun <reified T> Json.asSaver() =
    Saver<T, String>(
        restore = ::decodeFromString,
        save = { encodeToString(it) }
    )

@JvmName("offsetSaver")
@Stable
companion fun Offset.saver() = listSaver(
    save = {
        listOf(it.x, it.y)
    },
    restore = {
        Offset(x = it[0], y = it[1])
    }
)

@JvmName("sizeSaver")
@Stable
companion fun Size.saver() = listSaver(
    save = {
        listOf(it.width, it.height)
    },
    restore = {
        Size(width = it[0], height = it[1])
    }
)

@JvmName("rectSaver")
@Stable
companion fun Rect.saver() = listSaver(
    save = {
        listOf(it.left, it.top, it.right, it.bottom)
    },
    restore = {
        Rect(
            left = it[0],
            top = it[1],
            right = it[2],
            bottom = it[3]
        )
    }
)

@Composable
fun <T : Any> rememberSaveableList(
    saver: Saver<T, out Any>,
    init: () -> List<T>
): List<T> {
    return rememberSaveable(
        saver = remember(saver) { saver.asListSaver() },
        init = init
    )
}

private fun <T : Any, Saveable : Any> Saver<T, Saveable>.asListSaver(): Saver<List<T>, Any> {
    val itemSaver = this
    return listSaver(
        save = { list ->
            list.map { item ->
                with(itemSaver) { save(item) }
            }
        },
        restore = { list ->
            @Suppress("UNCHECKED_CAST")
            list.map { savedItem ->
                requireNotNull(itemSaver.restore(savedItem as Saveable))
            }
        }
    )
}

inline fun Dp.plusIf(condition: Boolean, value: () -> Dp): Dp =
    if (condition) this + value() else this

// TODO: rename? its not `then` actually
inline fun Modifier.ifThen(condition: Boolean, block: Modifier.() -> Modifier): Modifier =
    if (condition) block() else this

fun AnnotatedString.Builder.append(
    text: String,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null
) {
    append(
        AnnotatedString(
            text = text,
            spanStyle = SpanStyle(
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontStyle = fontStyle
            )
        )
    )
}

fun Modifier.clickableNoRipple(
    enabled: Boolean = true,
    onClick: () -> Unit
) = clickable(
    enabled = enabled,
    indication = null,
    interactionSource = null,
    onClick = onClick
)

fun Modifier.ignoreInputEvents(enabled: Boolean) =
    ifThen(enabled) {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                        .changes
                        .forEach { it.consume() }
                }
            }
        }
    }

inline fun Modifier.backgroundColor(crossinline color: () -> Color): Modifier =
    this.drawBehind { drawRect(color = color()) }

@Composable
fun animateToggleColorAsState(
    enabledColor: Color,
    disabledColor: Color,
    isEnabled: Boolean,
    animationSpec: AnimationSpec<Float>
): State<Color> {
    return animateToggleColorAsState(
        enabledColorState = rememberUpdatedState(enabledColor),
        disabledColor = disabledColor,
        isEnabled = isEnabled,
        animationSpec = animationSpec
    )
}

@Composable
fun animateToggleColorAsState(
    enabledColorState: State<Color>,
    disabledColor: Color,
    isEnabled: Boolean,
    animationSpec: AnimationSpec<Float>
): State<Color> {
    val disabledColorState = rememberUpdatedState(disabledColor)
    val fractionState = animateFloatAsState(
        targetValue = if (isEnabled) 1f else 0f,
        animationSpec = animationSpec,
        label = "color_fraction"
    )
    return remember(disabledColorState, enabledColorState, fractionState) {
        computedStateOf {
            lerp(
                start = disabledColorState.value,
                stop = enabledColorState.value,
                fraction = fractionState.value
            )
        }
    }
}

@Composable
fun spawnDpState(value: Dp, initialValue: Dp = 0.dp): State<Dp> {
    val anim = remember {
        Animatable(initialValue = initialValue, typeConverter = Dp.VectorConverter)
    }
    LaunchedEffect(anim, value) {
        anim.animateTo(value)
    }
    return anim.asState()
}

@Composable
inline fun LaunchedEffectOneTime(
    crossinline block: suspend CoroutineScope.() -> Unit
) {
    val state = rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (!state.value) {
            state.value = true
            block()
        }
    }
}

@Composable
fun rememberFocusOnCreationRequester(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffectOneTime {
        withFrameMillis {  }
        requester.requestFocus()
    }
    return requester
}

@Stable
fun enterInColumn(): EnterTransition = expandVertically() + fadeIn()

@Stable
fun exitInColumn(): ExitTransition = shrinkVertically() + fadeOut()

@Stable
fun springIntLow() = spring(stiffness = Spring.StiffnessLow, visibilityThreshold = Int.VisibilityThreshold)


@Composable
inline fun <reified T: ViewModel> sharedViewModel(): T =
    viewModel(viewModelStoreOwner = context as ComponentActivity)


@JvmInline
value class ResetableUUIDState(private val state: MutableState<Uuid>): State<Uuid> by state {
    fun reset() {
        state.value = Uuid.random()
    }
}

@Composable
fun rememberUUIDState(): ResetableUUIDState {
    val uuidState = rememberSaveable { mutableStateOf(Uuid.random()) }

    @SuppressLint("UnrememberedMutableState")
    return ResetableUUIDState(state = uuidState)
}
