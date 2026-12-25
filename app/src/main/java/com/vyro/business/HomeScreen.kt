package com.vyro.business

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Vyro Business فقط برای مدیریت کانال و محصول است؛ عضویت و مشاهده از داخل VYRO Chat انجام می‌شود. */
@Composable
fun HomeScreen(nav: Nav, onLogout: () -> Unit) {
    var channels by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var orderCounts by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            try {
                channels = Api.myChannels().list("channels").filter { it.s("role") == "owner" }
                error = null
            } catch (e: ApiException) {
                error = e.message
            } finally {
                loading = false
            }
        }
        // شمار سفارش‌ها برای کارت «سفارش‌ها» (اگر سرور هنوز v4 نشده، کارت بدون عدد نشان داده می‌شود)
        scope.launch {
            orderCounts = try {
                Api.sellerOrders(limit = 1).objOrEmpty("counts")
            } catch (e: ApiException) {
                null
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(ScreenTop, Background)))
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                VText("Vyro Business", 18, bold = true)
                VText("سلام ${Session.displayName}", 11, color = Muted, maxLines = 1)
            }
            Box {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable { menu = true },
                    contentAlignment = Alignment.Center
                ) { Avatar(Session.displayName, null, 36.dp) }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    modifier = Modifier.vCard(16.dp)
                ) {
                    DropdownMenuItem(
                        text = { VText(Session.displayName.ifBlank { "حساب من" }, 14, bold = true) },
                        onClick = { menu = false },
                        enabled = false
                    )
                    DropdownMenuItem(
                        text = { VText(if (AppTheme.light) "تم تیره" else "تم روشن", 14) },
                        leadingIcon = { VIcon(VI.Photo, 20.dp, AccentSoft) },
                        onClick = { menu = false; AppTheme.set(!AppTheme.light) }
                    )
                    DropdownMenuItem(
                        text = { VText("خروج از حساب", 14, color = ErrorColor) },
                        leadingIcon = { VIcon(VI.Logout, 20.dp, ErrorColor) },
                        onClick = { menu = false; onLogout() }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { CreateCard { nav.push(Screen.CreateChannel) } }
            if (channels.isNotEmpty() || (orderCounts?.optInt("all", 0) ?: 0) > 0) {
                item { OrdersCard(orderCounts) { nav.push(Screen.Orders()) } }
            }

            if (loading && channels.isEmpty()) {
                item { LoadingBox() }
            } else if (error != null && channels.isEmpty()) {
                item { ErrorBox(error ?: "") { load() } }
            } else if (channels.isEmpty()) {
                item { EmptyBox("هنوز کانالی نساخته‌ای.\nاولین کانال کسب‌وکارت رو بساز؛ مشتری‌ها از داخل VYRO Chat با @لینک کانال عضو می‌شوند.") }
            } else {
                item { SectionTitle("کانال‌های من") }
                items(channels, key = { it.i("id") }) { c ->
                    ChannelRow(c) { nav.push(Screen.Channel(c.i("id"))) }
                }
            }
        }
    }
}

@Composable
private fun CreateCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2F8E6C), Color(0xFF244B3B))))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(PureWhite.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Plus, 26.dp, PureWhite, 2.2f) }
        Column(Modifier.weight(1f)) {
            VText("ساخت کانال", 17, bold = true, color = PureWhite)
            VText("محصولاتت رو توی کانال خودت معرفی کن و بفروش", 12, color = PureWhite.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun ChannelRow(c: JSONObject, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().vCard(18.dp).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Avatar(c.s("name"), c.sOrNull("avatar_url"), 50.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            VText(c.s("name"), 15, bold = true, maxLines = 1)
            VText(Api.channelLink(c.s("slug")), 12, color = AccentSoft, maxLines = 1, ltr = true)
            val preview = when (c.sOrNull("last_kind")) {
                "product" -> "محصول: " + (c.sOrNull("last_text") ?: "محصول جدید")
                "text" -> c.sOrNull("last_text") ?: ""
                else -> categoryOf(c.s("category")).label
            }
            VText(preview, 11, color = Muted, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            VText(timeAgo(c.sOrNull("last_post_at")).let { if (it == "—") "" else it }, 10, color = Muted)
            VText("${c.i("member_count").fa()} عضو", 10, color = Muted)
        }
    }
}

@Composable
private fun OrdersCard(counts: JSONObject?, onClick: () -> Unit) {
    val newCount = counts?.optInt("new", 0) ?: 0
    val open = (counts?.optInt("confirmed", 0) ?: 0) + (counts?.optInt("sent", 0) ?: 0)
    val all = counts?.optInt("all", 0) ?: 0
    Row(
        modifier = Modifier.fillMaxWidth().vCard(22.dp).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(AccentDeep),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Package, 24.dp, PureWhite, 2f) }
        Column(Modifier.weight(1f)) {
            VText("سفارش‌ها", 16, bold = true)
            val sub = when {
                counts == null -> "سفارش‌هایی که مشتری‌ها از VYRO Chat ثبت می‌کنند"
                all == 0 -> "هنوز سفارشی نرسیده"
                open > 0 -> "${open.fa()} سفارش در جریان • ${all.fa()} سفارش در کل"
                else -> "${all.fa()} سفارش در کل"
            }
            VText(sub, 12, color = Muted, maxLines = 1)
        }
        if (newCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(WarnColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) { VText("${newCount.fa()} جدید", 12, bold = true, color = Color(0xFF1A1A1A)) }
        }
    }
}
