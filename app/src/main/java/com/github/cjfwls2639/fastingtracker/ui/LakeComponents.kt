package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.ui.theme.Forest
import com.github.cjfwls2639.fastingtracker.ui.theme.Pine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun LakeIcon(id: Int, description: String? = null, size: Int = 22) {
    Icon(painterResource(id), description, Modifier.size(size.dp))
}

// Keep labels and the clock separate from the decorative artwork.
@Composable
internal fun LakeHeader(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(
            Brush.verticalGradient(
                0f to Color(0xFFD1E9E6), .44f to Color(0xFFEDF5E7),
                .72f to Color(0xFFFFEBC0), 1f to Color(0xFFFFD491)
            )
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CompositionLocalProvider(LocalContentColor provides Forest) { content() }
        Image(
            painterResource(R.drawable.lakeside_horizon), null,
            modifier = Modifier.fillMaxWidth().aspectRatio(400f / 182f),
            contentScale = ContentScale.FillBounds
        )
    }
}

@Composable
internal fun LakeBrand(large: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.lake_sun), null, Modifier.size(if (large) 31.dp else 25.dp), tint = Pine)
        Text("Fasting Tracker", fontWeight = FontWeight.Bold, fontSize = if (large) 27.sp else 20.sp,
            lineHeight = if (large) 34.sp else 26.sp, letterSpacing = (-0.6).sp)
    }
}

@Composable
internal fun AccountMenu(onLogout: () -> Unit, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    if (deleting) {
        AccountDeletionDialog(onDismiss = { deleting = false })
    }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            LakeIcon(R.drawable.lake_account, "계정 메뉴", 26)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("로그아웃") }, onClick = {
                open = false
                onLogout()
            })
            DropdownMenuItem(
                text = { Text("회원 탈퇴", color = MaterialTheme.colorScheme.error) },
                enabled = enabled,
                onClick = {
                    open = false
                    deleting = true
                }
            )
        }
    }
}

@Composable
internal fun RecordRow(
    meal: Boolean,
    title: String,
    subtitle: String,
    time: String = "",
    enabled: Boolean = true,
    edit: (() -> Unit)? = null,
    delete: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 78.dp)
            .then(if (edit != null) Modifier.clickable(
                enabled = enabled, onClickLabel = "$title 수정", onClick = edit
            ) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (meal) colors.tertiaryContainer else colors.secondaryContainer,
            contentColor = if (meal) colors.onTertiaryContainer else colors.onSecondaryContainer
        ) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                LakeIcon(if (meal) R.drawable.lake_bowl else R.drawable.lake_watch)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.bodyLarge)
        if (edit != null && delete == null) {
            Text("›", Modifier.padding(start = 8.dp), color = colors.onSurfaceVariant, fontSize = 22.sp)
        }
        if (edit != null && delete != null) {
            var open by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { open = true }, enabled = enabled) {
                    LakeIcon(R.drawable.lake_more, "$title 수정 또는 삭제")
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(text = { Text("수정") }, onClick = { open = false; edit() })
                    DropdownMenuItem(text = { Text("삭제", color = colors.error) },
                        onClick = { open = false; delete() })
                }
            }
        }
    }
}

internal fun timestamp(value: String?): LocalDateTime? =
    value?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

internal fun LocalDateTime.display(pattern: String): String =
    format(DateTimeFormatter.ofPattern(pattern, Locale.KOREAN))

internal fun LocalDateTime.dayLabel(): String {
    val today = LocalDate.now()
    val prefix = when (toLocalDate()) {
        today -> "오늘 · "
        today.minusDays(1) -> "어제 · "
        else -> ""
    }
    return prefix + display(if (year == today.year) "M월 d일" else "yyyy년 M월 d일")
}

@Composable
internal fun DayHeading(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.width(16.dp))
        Spacer(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}
