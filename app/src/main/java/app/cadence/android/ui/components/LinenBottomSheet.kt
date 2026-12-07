package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

private val LinenSheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

/**
 * Linen Cobalt 同源底部抽屉：
 * 底色 `colors.drawer`、顶角 `20.dp`、居中 `36×4.dp` 把手 `colors.hairline`。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinenBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalLinenColors.current
    val scrimColor = Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.34f)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = LinenSheetShape,
        containerColor = colors.drawer,
        contentColor = colors.ink,
        tonalElevation = 0.dp,
        scrimColor = scrimColor,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(colors.hairline, CircleShape),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = LinenCobaltSpacing.margin)
                .padding(bottom = 20.dp),
            content = content,
        )
    }
}

/**
 * 实底主操作按钮：严格遵守 `colors.cobaltFill` + `colors.onCobalt` 令牌分离铁律。
 */
@Composable
fun LinenPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val bg = if (enabled) colors.cobaltFill else colors.well
    val fg = if (enabled) colors.onCobalt else colors.tertiary

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .linenPressScale(interaction, pressedScale = 0.96f, enabled = enabled)
            .background(bg, LinenCobaltRadius.FieldShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            style = LinenCobaltTypography.action,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LinenSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val bg = if (isDanger) colors.dangerSoft else colors.well
    val fg = if (isDanger) colors.danger else colors.text
    val borderColor = if (isDanger) colors.danger.copy(alpha = 0.24f) else colors.hairline

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .linenPressScale(interaction, pressedScale = 0.96f)
            .background(bg, LinenCobaltRadius.FieldShape)
            .border(0.75.dp, borderColor, LinenCobaltRadius.FieldShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            style = LinenCobaltTypography.action,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
