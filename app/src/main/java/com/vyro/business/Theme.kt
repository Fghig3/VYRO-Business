package com.vyro.business

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// ───────────── رنگ‌ها و قلم (همان تم VYRO Chat) ─────────────
/** تم برنامه: پیش‌فرض تیره؛ تم روشن از منوی حساب روشن می‌شود. */
object AppTheme {
    var light by mutableStateOf(false)
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("vyro_business_theme", Context.MODE_PRIVATE)
        light = prefs?.getBoolean("light", false) ?: false
    }

    fun set(value: Boolean) {
        light = value
        prefs?.edit()?.putBoolean("light", value)?.apply()
    }
}

private fun pick(dark: Long, light: Long): Color = Color(if (AppTheme.light) light else dark)

val Background: Color get() = pick(0xFF070A08, 0xFFF2F5F3)
val SurfaceDark: Color get() = pick(0xFF111914, 0xFFFFFFFF)
val SurfaceLight: Color get() = pick(0xFF19231D, 0xFFE6EDE9)
val Muted: Color get() = pick(0xFFA6B0A9, 0xFF5B6860)
val Accent = Color(0xFF477B63)
val AccentDeep = Color(0xFF244B3B)
val AccentSoft: Color get() = pick(0xFF8BC7A8, 0xFF2E7D5B)
val Hairline: Color get() = if (AppTheme.light) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.075f)
val ErrorColor: Color get() = pick(0xFFFF7777, 0xFFD14343)
val OnlineGreen: Color get() = pick(0xFF3DDC84, 0xFF1FA463)
val WarnColor: Color get() = pick(0xFFFFC857, 0xFFC98A00)
val ChannelBubble: Color get() = pick(0xFF17211B, 0xFFFFFFFF)
val ScreenTop: Color get() = pick(0xFF101A13, 0xFFE3ECE7)
val SwitchTrackOff: Color get() = pick(0xFF1B2B23, 0xFFD3DDD7)

/** رنگ متن و آیکون اصلی (سفید در تم تیره، تقریباً سیاه در تم روشن) */
val TextMain: Color get() = pick(0xFFFFFFFF, 0xFF14201A)

/** برای لایه‌های نیمه‌شفاف روی سطح (در تم روشن سیاه می‌شود) */
val InkTint: Color get() = if (AppTheme.light) Color.Black else Color.White

/** سفید واقعی برای متن و آیکونِ روی دکمه‌های رنگی و روی عکس؛ با تم عوض نمی‌شود */
val PureWhite = Color(0xFFFFFFFE)

/** هر جا Color.White پیش‌فرض نوشته شده، در تم روشن به رنگ متن اصلی تبدیل می‌شود */
fun resolveInk(c: Color): Color = if (c == Color.White) TextMain else c

val YekanFontFamily = FontFamily(
    Font(R.font.yekan_newface_light, FontWeight.Normal),
    Font(R.font.yekan_newface_bold, FontWeight.Bold)
)

fun Modifier.vCard(radius: Dp = 20.dp, fill: Color = SurfaceDark): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(fill, shape)
        .border(1.dp, Hairline, shape)
}

@Composable
fun VText(
    text: String,
    size: Int = 14,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    bold: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    ltr: Boolean = false,
    align: TextAlign = TextAlign.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        color = resolveInk(color),
        fontSize = size.sp,
        textAlign = if (ltr) TextAlign.Left else align,
        style = if (ltr) TextStyle(textDirection = TextDirection.Ltr) else TextStyle.Default,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = YekanFontFamily,
        lineHeight = (size * 1.48f).sp,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis
    )
}

// ───────────── اعداد و تاریخ فارسی ─────────────
fun String.fa(): String {
    val sb = StringBuilder(length)
    for (ch in this) sb.append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch)
    return sb.toString()
}

fun Int.fa(): String = this.toString().fa()

fun faGrouped(n: Long): String = String.format(Locale.US, "%,d", n).replace(',', '٬').fa()

fun formatBytes(bytes: Long?): String {
    if (bytes == null) return "—"
    val units = arrayOf("بایت", "کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.size - 1) {
        v /= 1024; i++
    }
    val txt = if (i == 0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
    return (txt.fa() + " " + units[i])
}

private fun toJalali(gy: Int, gm: Int, gd: Int): IntArray {
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
    var jy = -1595 + (33 * (days / 12053))
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
        jm = 1 + days / 31
        jd = 1 + days % 31
    } else {
        jm = 7 + (days - 186) / 30
        jd = 1 + (days - 186) % 30
    }
    return intArrayOf(jy, jm, jd)
}

private val TEHRAN: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

private val monthNames = arrayOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)

/** رشته‌ی UTC سرور ("yyyy-MM-dd HH:mm:ss") را به زمان میلی‌ثانیه تبدیل می‌کند */
fun parseServerTime(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        f.parse(value.trim().take(19))?.time
    } catch (e: Exception) {
        null
    }
}

/** مثلاً «۲۵ آذر ۱۴۰۵ — ۰۶:۲۰» به وقت تهران */
fun formatDateTime(value: String?): String {
    val ms = parseServerTime(value) ?: return "—"
    val c = Calendar.getInstance(TEHRAN)
    c.timeInMillis = ms
    val j = toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    val time = String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    return "${j[2]} ${monthNames[j[1] - 1]} ${j[0]} — $time".fa()
}

/** تاریخ بدون ساعت از رشته‌ی yyyy-MM-dd (روز تهران) → «۲۵ آذر» */
fun formatDayShort(ymd: String): String {
    val p = ymd.split("-")
    if (p.size != 3) return ymd
    val j = toJalali(p[0].toInt(), p[1].toInt(), p[2].toInt())
    return "${j[2]} ${monthNames[j[1] - 1]}".fa()
}

fun timeAgo(value: String?): String {
    val ms = parseServerTime(value) ?: return "—"
    val diff = (System.currentTimeMillis() - ms) / 1000
    return when {
        diff < 60 -> "همین الان"
        diff < 3600 -> "${diff / 60} دقیقه پیش".fa()
        diff < 86400 -> "${diff / 3600} ساعت پیش".fa()
        diff < 86400 * 30 -> "${diff / 86400} روز پیش".fa()
        else -> formatDateTime(value)
    }
}

// ───────────── تصویر از اینترنت (آواتار و پیوست‌ها) ─────────────
object Img {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun cached(url: String): Bitmap? = cache.get(url)

    fun load(url: String, maxSide: Int): Bitmap? {
        cache.get(url)?.let { return it }
        return try {
            val bytes = Api.download(url) ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (bmp != null) cache.put(url, bmp)
            bmp
        } catch (e: Throwable) {
            null
        }
    }
}

@Composable
fun RemoteImage(
    relativeUrl: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxSide: Int = 512,
    placeholder: @Composable () -> Unit = {}
) {
    val url = Api.absoluteUrl(relativeUrl)
    var bmp by remember(url) { mutableStateOf(if (url != null) Img.cached(url) else null) }
    LaunchedEffect(url) {
        if (url != null && bmp == null) {
            bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Img.load(url, maxSide) }
        }
    }
    val current = bmp
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { placeholder() }
    }
}

@Composable
fun Avatar(name: String, avatarUrl: String?, size: Dp = 44.dp, online: Boolean = false) {
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(AccentDeep, Accent))),
            contentAlignment = Alignment.Center
        ) {
            val letter = name.trim().firstOrNull()?.toString() ?: "?"
            VText(letter, (size.value * 0.42f).toInt(), bold = true, color = PureWhite)
            if (!avatarUrl.isNullOrBlank()) {
                RemoteImage(avatarUrl, Modifier.size(size).clip(CircleShape), maxSide = 160)
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .background(Background, CircleShape)
                    .padding(2.dp)
                    .background(OnlineGreen, CircleShape)
            )
        }
    }
}

// ───────────── اجزای مشترک ─────────────
@Composable
fun VButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val fill = if (danger) Brush.linearGradient(listOf(Color(0xFFEF5B5B), Color(0xFFC93A3A)))
    else Brush.linearGradient(listOf(Color(0xFF4FBF93), Color(0xFF2F8E6C)))
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) fill else SolidColor(SurfaceLight))
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            VText(text, 15, bold = true, color = if (enabled) PureWhite else Muted)
        }
    }
}

@Composable
fun VOutlineButton(
    text: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val c = if (danger) ErrorColor else AccentSoft
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        VText(text, 14, bold = true, color = c)
    }
}

@Composable
fun VField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    ltr: Boolean = false,
    singleLine: Boolean = true,
    minHeight: Dp = 54.dp,
    maxLines: Int = if (singleLine) 1 else 8,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .vCard(16.dp, SurfaceDark)
            .padding(horizontal = 16.dp, vertical = if (singleLine) 0.dp else 12.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) VText(hint, 14, color = Muted)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                textStyle = TextStyle(
                    color = TextMain,
                    fontSize = 15.sp,
                    fontFamily = YekanFontFamily,
                    textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content,
                    textAlign = if (ltr) TextAlign.Left else TextAlign.Start
                ),
                cursorBrush = SolidColor(AccentSoft),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = keyboardOptions,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AccentSoft, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp).vCard(20.dp).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        VText(message, 14, color = ErrorColor, align = TextAlign.Center)
        VOutlineButton("تلاش دوباره", Modifier.width(160.dp), onClick = onRetry)
    }
}

@Composable
fun EmptyBox(text: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        VText(text, 14, color = Muted, align = TextAlign.Center)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    VText(text, 13, color = AccentSoft, bold = true, modifier = modifier.padding(horizontal = 6.dp))
}

@Composable
fun Chip(text: String, selected: Boolean, icon: VI? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AccentDeep else SurfaceDark)
            .border(1.dp, if (selected) Accent else Hairline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (icon != null) {
                VIcon(icon, 17.dp, if (selected) Color.White else Muted, 1.9f)
            }
            VText(text, 13, bold = selected, color = if (selected) PureWhite else Muted)
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, accent: Color = AccentSoft, sub: String? = null) {
    Column(
        modifier = modifier.vCard(20.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        VText(label, 12, color = Muted)
        VText(value, 24, bold = true, color = accent)
        if (sub != null) VText(sub, 11, color = Muted)
    }
}

@Composable
fun InfoRow(label: String, value: String, ltr: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        VText(label, 13, color = Muted)
        Spacer(Modifier.width(12.dp))
        VText(value, 13, ltr = ltr, maxLines = 2, modifier = Modifier.weight(1f, fill = false), align = TextAlign.End)
    }
}


// ───────────── کمکی‌های تاریخ برای فید کانال ─────────────
fun clockText(value: String?): String {
    val ms = parseServerTime(value) ?: return ""
    val c = Calendar.getInstance(TEHRAN)
    c.timeInMillis = ms
    return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)).fa()
}

fun dayKeyOf(value: String?): Int {
    val ms = parseServerTime(value) ?: return 0
    val c = Calendar.getInstance(TEHRAN)
    c.timeInMillis = ms
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

fun dayHeaderText(value: String?): String {
    val ms = parseServerTime(value) ?: return ""
    val now = Calendar.getInstance(TEHRAN)
    val key = dayKeyOf(value)
    val todayKey = now.get(Calendar.YEAR) * 10000 + (now.get(Calendar.MONTH) + 1) * 100 + now.get(Calendar.DAY_OF_MONTH)
    now.add(Calendar.DAY_OF_MONTH, -1)
    val yKey = now.get(Calendar.YEAR) * 10000 + (now.get(Calendar.MONTH) + 1) * 100 + now.get(Calendar.DAY_OF_MONTH)
    if (key == todayKey) return "امروز"
    if (key == yKey) return "دیروز"
    val c = Calendar.getInstance(TEHRAN)
    c.timeInMillis = ms
    val j = toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    return "${j[2]} ${monthNames[j[1] - 1]} ${j[0]}".fa()
}

fun formatPrice(value: Long?): String = if (value == null) "—" else faGrouped(value) + " تومان"
