package app.cadence.android.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.LinenBottomSheet
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LocalLinenColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailBottomSheet(
    group: CourseConflictGroup,
    timeSlots: List<TimeSlotEntity>,
    onEditCourse: (Long) -> Unit,
    onRequestDelete: (DayCourseItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    var selectedIdx by remember(group) { mutableIntStateOf(0) }
    val safeIndex = selectedIdx.coerceIn(0, (group.allItems.size - 1).coerceAtLeast(0))
    val activeItem = group.allItems[safeIndex]
    val visualStyle = if (activeItem.isCurrentWeek) {
        LinenCoursePalette.resolveCardStyle(activeItem.course.colorHex, colors.isDark)
    } else {
        LinenCoursePalette.resolveNonCurrentWeekStyle(colors)
    }

    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }
    val startClock = slotMap[activeItem.startNode]?.startTime
    val endClock = slotMap[activeItem.endNode]?.endTime
    val nodeRangeText = if (activeItem.startNode == activeItem.endNode) {
        "第 ${activeItem.startNode} 节"
    } else {
        "第 ${activeItem.startNode}-${activeItem.endNode} 节"
    }
    val timeDetailText = buildString {
        append(WeekRangeFormatter.dayOfWeekFullLabel(activeItem.node.dayOfWeek))
        append(" · ")
        append(nodeRangeText)
        if (startClock != null && endClock != null) {
            append(" ($startClock–$endClock)")
        }
    }

    LinenBottomSheet(onDismissRequest = onDismiss) {
        if (group.hasConflict) {
            val isSameCourseMultiSlot = remember(group.allItems) {
                group.allItems.map { it.course.id }.distinct().size == 1
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isSameCourseMultiSlot) {
                        "该课程在此位置有 ${group.allItems.size} 个不同周次安排"
                    } else {
                        "该时段有 ${group.allItems.size} 门冲突课程"
                    },
                    color = colors.secondary,
                    style = LinenCobaltTypography.caption,
                )
            }
            Spacer(Modifier.height(8.dp))
            val tabLabels = remember(group.allItems, isSameCourseMultiSlot) {
                if (isSameCourseMultiSlot) {
                    group.allItems.map { item ->
                        WeekRangeFormatter.format(item.node.weeks).take(8)
                    }
                } else {
                    group.allItems.mapIndexed { idx, item ->
                        val shortName = item.course.name.take(5)
                        if (group.allItems.size <= 3) shortName else "${idx + 1}.$shortName"
                    }
                }
            }
            LinenSegmentedPillRow(
                options = tabLabels,
                selectedIndex = safeIndex,
                onSelect = { selectedIdx = it },
            )
            Spacer(Modifier.height(14.dp))
        }

        // 顶部课程标题行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(visualStyle.accentBar, CircleShape),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = activeItem.course.name,
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            LinenPill(
                text = if (activeItem.isCurrentWeek) "本周" else "非本周",
                tone = if (activeItem.isCurrentWeek) LinenPillTone.COBALT else LinenPillTone.NEUTRAL,
            )
        }

        Spacer(Modifier.height(14.dp))

        // 详情分组卡片
        LinenGroupedCard {
            DetailInfoRow(
                icon = Icons.Rounded.Schedule,
                label = "时间",
                value = timeDetailText,
            )
            LinenInsetDivider()
            DetailInfoRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "周次",
                value = WeekRangeFormatter.format(activeItem.node.weeks),
            )
            if (activeItem.node.room.isNotBlank()) {
                LinenInsetDivider()
                DetailInfoRow(
                    icon = Icons.Rounded.LocationOn,
                    label = "教室",
                    value = activeItem.node.room,
                )
            }
            if (activeItem.node.teacher.isNotBlank()) {
                LinenInsetDivider()
                DetailInfoRow(
                    icon = Icons.Rounded.Person,
                    label = "教师",
                    value = CourseCardFormatter.formatTeachers(activeItem.node.teacher),
                )
            }
            activeItem.course.credit?.let { credit ->
                LinenInsetDivider()
                DetailInfoRow(
                    icon = Icons.Rounded.School,
                    label = "学分",
                    value = if (credit % 1f == 0f) "${credit.toInt()} 学分" else "$credit 学分",
                )
            }
            if (activeItem.course.note.isNotBlank()) {
                LinenInsetDivider()
                DetailInfoRow(
                    icon = Icons.Rounded.Description,
                    label = "备注",
                    value = activeItem.course.note,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LinenSecondaryButton(
                text = "删除",
                isDanger = true,
                onClick = {
                    haptics.reject()
                    onDismiss()
                    onRequestDelete(activeItem)
                },
                modifier = Modifier.weight(0.38f),
            )
            LinenPrimaryButton(
                text = "编辑课程",
                onClick = {
                    haptics.click()
                    onDismiss()
                    onEditCourse(activeItem.course.id)
                },
                modifier = Modifier.weight(0.62f),
            )
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = LocalLinenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
        Text(
            text = label,
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
            modifier = Modifier.width(44.dp),
        )
        Text(
            text = value,
            color = colors.ink,
            style = LinenCobaltTypography.body,
            modifier = Modifier.weight(1f),
        )
    }
}
