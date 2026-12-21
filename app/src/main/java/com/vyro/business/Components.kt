@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vyro.business

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** سربرگ مشترک صفحه‌ها */
@Composable
fun TopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF101A13), Background)))
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            BackButton(onBack)
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            VText(title, 19, bold = true, maxLines = 1)
            if (subtitle != null) VText(subtitle, 11, color = Muted, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun BackButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(SurfaceDark)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { VIcon(VI.Back, 22.dp, Color.White, mirror = true) }
}

@Composable
fun IconAction(kind: VI, onClick: () -> Unit, tint: Color = Color.White) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { VIcon(kind, 22.dp, tint) }
}

/** پنجره‌ی تأیید برای کارهای حساس */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { VText(title, 17, bold = true) },
        text = { VText(message, 14, color = Muted) },
        confirmButton = {
            VText(
                confirmText, 14, bold = true,
                color = if (danger) ErrorColor else AccentSoft,
                modifier = Modifier.clickable(onClick = onConfirm).padding(10.dp)
            )
        },
        dismissButton = {
            VText("انصراف", 14, color = Muted, modifier = Modifier.clickable(onClick = onDismiss).padding(10.dp))
        }
    )
}

/** برچسب بالای هر فیلد فرم */
@Composable
fun FieldLabel(text: String, required: Boolean = false) {
    Row(Modifier.padding(horizontal = 4.dp)) {
        VText(text, 13, color = Muted, bold = true)
        if (required) VText(" *", 13, color = ErrorColor, bold = true)
    }
}

/** انتخاب تک‌گزینه‌ای یا چندگزینه‌ای با چیپ */
@Composable
fun ChipGroup(
    options: List<String>,
    selected: Set<String>,
    multi: Boolean,
    onChange: (Set<String>) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { opt ->
            val on = opt in selected
            Chip(opt, on) {
                if (multi) onChange(if (on) selected - opt else selected + opt)
                else onChange(if (on) emptySet() else setOf(opt))
            }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().vCard(16.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            VText(label, 14, bold = true)
            if (sub != null) VText(sub, 11, color = Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Accent,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = Color(0xFF1B2B23),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null))
}

fun dial(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' })))
    } catch (e: Exception) {
        toast(context, "برنامه‌ی تماس پیدا نشد.")
    }
}

/** اعداد فارسی/عربی را لاتین می‌کند و فقط رقم نگه می‌دارد */
fun digitsOnly(input: String, maxLen: Int = 12): String {
    val sb = StringBuilder()
    for (ch in input) {
        when (ch) {
            in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
            in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            in '0'..'9' -> sb.append(ch)
        }
        if (sb.length >= maxLen) break
    }
    return sb.toString()
}
