package app.kinora.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The colours of Kinora for computers
val ACCENT = Color(139, 123, 255)
val BG = Color(14, 16, 20)
val TEXT = Color(236, 238, 243)
val DIM = Color(160, 167, 182)
val ERROR = Color(255, 138, 138)
val PANEL = Color(18, 20, 27, 240)

/** TVs may cut the edges of the picture. */
val EDGE_X = 48.dp
val EDGE_Y = 27.dp

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 16,
    color: Color = TEXT,
    bold: Boolean = false,
    lines: Int = 1,
) = BasicText(
    text, modifier,
    style = TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
    maxLines = lines, overflow = TextOverflow.Ellipsis,
)

@Composable
fun Icon(icon: ImageVector, size: Dp = 24.dp, color: Color = TEXT) =
    Image(rememberVectorPainter(icon), null, Modifier.size(size), colorFilter = ColorFilter.tint(color))

/**
 * Something to choose with the remote: the chosen one is filled with the accent colour and slightly larger, so it is
 * visible from across the room. [first] takes the focus when it appears.
 */
@Composable
fun Pick(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    radius: Dp = 12.dp,
    fill: Color = Color.White.copy(alpha = 0.07f),
    grow: Float = 1.05f,
    onFocus: () -> Unit = {},
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) grow else 1f, label = "scale")
    val requester = remember { FocusRequester() }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(radius))
            .background(if (focused) ACCENT else fill)
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused && !focused) onFocus()
                focused = it.isFocused
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) { content(focused) }
    if (first) LaunchedEffect(Unit) { requester.requestFocus() }
}

/** A line of a list: icon, title and a note on the right. */
@Composable
fun Line(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String = "",
    icon: ImageVector? = null,
    first: Boolean = false,
    dim: Boolean = false,
    onFocus: () -> Unit = {},
) = Pick(onClick, modifier.fillMaxWidth(), first, grow = 1.02f, onFocus = onFocus) { focused ->
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val color = if (dim && !focused) DIM else TEXT
        if (icon != null) {
            Icon(icon, 22.dp, if (focused) Color.White else ACCENT)
            Spacer(Modifier.width(14.dp))
        }
        Txt(title, Modifier.weight(1f), color = color, lines = 2)
        if (note.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            Txt(note, size = 14, color = if (focused) Color.White else DIM)
        }
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Txt(text, modifier.padding(vertical = 10.dp), size = 14, color = ACCENT, bold = true)

@Composable
fun Button(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, first: Boolean = false) =
    Pick(onClick, modifier, first, fill = Color.White.copy(alpha = 0.12f)) {
        Txt(text, Modifier.padding(horizontal = 24.dp, vertical = 12.dp).align(Alignment.Center), bold = true)
    }

/** A text field that the remote can leave with the up and down buttons. */
@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    password: Boolean = false,
    last: Boolean = false,
    onDone: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value, onChange,
        modifier
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent {
                val way = when (it.key) {
                    Key.DirectionUp -> FocusDirection.Up
                    Key.DirectionDown -> FocusDirection.Down
                    else -> return@onPreviewKeyEvent false
                }
                if (it.type == KeyEventType.KeyDown) focus.moveFocus(way)
                true
            },
        singleLine = true,
        textStyle = TextStyle(color = TEXT, fontSize = 17.sp),
        cursorBrush = SolidColor(ACCENT),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { onDone() }),
        decorationBox = { input ->
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(shape).background(Color.White.copy(alpha = 0.07f))
                    .border(2.dp, if (focused) ACCENT else Color.Transparent, shape).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Txt(label, color = DIM)
                input()
            }
        },
    )
    if (first) LaunchedEffect(Unit) { requester.requestFocus() }
}

/** The format badge; every kind of HDR has its colours. */
@Composable
fun Badge(text: String, colors: Pair<Color, Color>? = null, dark: Boolean = false) {
    if (text.isEmpty()) return
    val plain = Color(18, 20, 27, 190)
    Box(
        Modifier.clip(RoundedCornerShape(7.dp))
            .background(Brush.horizontalGradient(listOf(colors?.first ?: plain, colors?.second ?: plain)))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) { Txt(text, size = 13, bold = true, color = if (dark) Color(20, 16, 10) else TEXT) }
}

@Composable
fun Spaced(space: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Row(modifier, Arrangement.spacedBy(space), Alignment.CenterVertically) { content() }

private fun icon(path: String) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(addPathNodes(path), fill = SolidColor(Color.White)).build()

/** Shapes from Google's Material Icons (Apache 2.0). */
object Icons {
    val Play = icon("M8,5v14l11,-7z")
    val Pause = icon("M6,19h4V5H6v14zM14,5v14h4V5h-4z")
    val Next = icon("M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
    val Previous = icon("M6,6h2v12H6zM9.5,12l8.5,6V6z")
    val Folder = icon("M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z")
    val Movie = icon("M18,4l2,4h-3l-2,-4h-2l2,4h-3l-2,-4H8l2,4H7L5,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V4h-4z")
    val Info = icon("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM13,17h-2v-6h2v6zM13,9h-2L11,7h2v2z")
    val Subtitles = icon("M20,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM4,12h4v2H4v-2zM14,18H4v-2h10v2zM20,18h-4v-2h4v2zM20,14H10v-2h10v2z")
    val Audio = icon("M12,3v9.28c-0.47,-0.17 -0.97,-0.28 -1.5,-0.28C8.01,12 6,14.01 6,16.5S8.01,21 10.5,21c2.31,0 4.2,-1.75 4.45,-4H15V6h4V3h-7z")
    val List = icon("M3,13h2v-2L3,11v2zM3,17h2v-2L3,15v2zM3,9h2L5,7L3,7v2zM7,13h14v-2L7,11v2zM7,17h14v-2L7,15v2zM7,7v2h14L21,7L7,7z")
    val Tune = icon("M3,17v2h6v-2L3,17zM3,5v2h10L13,5L3,5zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2L3,11v2h4v2h2L9,9L7,9zM21,13v-2L11,11v2h10zM15,9h2L17,7h4L21,5h-4L17,3h-2v6z")
    val Add = icon("M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    val Check = icon("M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z")
    val Drive = icon("M2,20h20v-4L2,16v4zM4,17h2v2L4,19v-2zM2,4v4h20L22,4L2,4zM6,7L4,7L4,5h2v2zM2,14h20v-4L2,10v4zM4,11h2v2L4,13v-2z")
    val Computer = icon("M20,18c1.1,0 1.99,-0.9 1.99,-2L22,6c0,-1.1 -0.9,-2 -2,-2H4c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2H0v2h24v-2h-4zM4,6h16v10H4V6z")
    val Settings = icon("M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z")
}
