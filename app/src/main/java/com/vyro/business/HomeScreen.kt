package com.vyro.business

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun HomeScreen(nav: Nav, onLogout: () -> Unit) {
    var channels by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            try {
                channels = Api.myChannels().list("channels")
                error = null
            } catch (e: ApiException) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(350)
        try {
            results = Api.searchChannels(q).list("channels")
        } catch (e: ApiException) {
            results = emptyList()
        } finally {
            searching = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // سربرگ: لوگو + حساب
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF101A13), Background)))
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.vyro_business_logo),
                contentDescription = null,
                modifier = Modifier.height(40.dp).aspectRatio(777f / 396f),
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.width(10.dp))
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
                        text = { VText("خروج از حساب", 14, color = ErrorColor) },
                        leadingIcon = { VIcon(VI.Logout, 20.dp, ErrorColor) },
                        onClick = { menu = false; onLogout() }
                    )
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            VField(
                value = query,
                onValueChange = { query = it },
                hint = "جست‌وجوی کانال با نام یا لینک",
                trailing = { VIcon(VI.Search, 20.dp, Muted) }
            )
        }

        val q = query.trim()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (q.isNotEmpty()) {
                item { SectionTitle("نتیجه‌ی جست‌وجو") }
                if (searching && results.isEmpty()) item { LoadingBox() }
                else if (results.isEmpty()) item { EmptyBox("کانالی پیدا نشد.") }
                items(results, key = { "s" + it.i("id") }) { c ->
                    ChannelRow(c, searchMode = true) { nav.push(Screen.Channel(c.i("id"))) }
                }
            } else {
                item { CreateCard { nav.push(Screen.CreateChannel) } }

                if (loading && channels.isEmpty()) item { LoadingBox() }
                else if (error != null && channels.isEmpty()) item { ErrorBox(error ?: "") { load() } }
                else {
                    val mine = channels.filter { it.s("role") == "owner" }
                    val joined = channels.filter { it.s("role") != "owner" }
                    if (mine.isEmpty() && joined.isEmpty()) {
                        item { EmptyBox("هنوز کانالی نداری.\nاولین کانال کسب‌وکارت رو بساز یا با جست‌وجو عضو یکی بشو.") }
                    }
                    if (mine.isNotEmpty()) {
                        item { SectionTitle("کانال‌های من") }
                        items(mine, key = { "m" + it.i("id") }) { c ->
                            ChannelRow(c, searchMode = false) { nav.push(Screen.Channel(c.i("id"))) }
                        }
                    }
                    if (joined.isNotEmpty()) {
                        item { SectionTitle("کانال‌هایی که عضوشان هستم") }
                        items(joined, key = { "j" + it.i("id") }) { c ->
                            ChannelRow(c, searchMode = false) { nav.push(Screen.Channel(c.i("id"))) }
                        }
                    }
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
            .background(Brush.linearGradient(listOf(Color(0xFF2F8E6C), AccentDeep)))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Plus, 26.dp, Color.White, 2.2f) }
        Column(Modifier.weight(1f)) {
            VText("ساخت کانال", 17, bold = true)
            VText("محصولاتت رو توی کانال خودت معرفی کن و بفروش", 12, color = Color.White.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun ChannelRow(c: JSONObject, searchMode: Boolean, onClick: () -> Unit) {
    val role = c.sOrNull("role")
    Row(
        modifier = Modifier.fillMaxWidth().vCard(18.dp).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Avatar(c.s("name"), c.sOrNull("avatar_url"), 50.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VText(c.s("name"), 15, bold = true, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (role == "owner") {
                    Box(Modifier.background(AccentDeep, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                        VText("مدیر", 10, color = AccentSoft, bold = true)
                    }
                }
            }
            val preview = if (searchMode) {
                "@" + c.s("slug") + " • " + categoryOf(c.s("category")).label
            } else when (c.sOrNull("last_kind")) {
                "product" -> "🛍 " + (c.sOrNull("last_text") ?: "محصول جدید")
                "text" -> c.sOrNull("last_text") ?: ""
                else -> categoryOf(c.s("category")).label
            }
            VText(preview, 12, color = Muted, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!searchMode) VText(timeAgo(c.sOrNull("last_post_at")).let { if (it == "—") "" else it }, 10, color = Muted)
            VText("${c.i("member_count").fa()} عضو", 10, color = Muted)
            if (searchMode && role != null) VText(if (role == "owner") "مدیر" else "عضو هستی", 10, color = AccentSoft, bold = true)
        }
    }
}
