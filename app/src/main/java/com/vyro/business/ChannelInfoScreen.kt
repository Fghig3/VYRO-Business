package com.vyro.business

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun ChannelInfoScreen(nav: Nav, channelId: Int) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var channel by remember { mutableStateOf<JSONObject?>(null) }
    var products by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            try {
                channel = Api.channelDetail(channelId).objOrEmpty("channel")
                products = Api.products(channelId).list("products")
                error = null
            } catch (e: ApiException) {
                error = e.message
            }
        }
    }
    LaunchedEffect(channelId) { load() }

    if (confirmDelete) {
        ConfirmDialog(
            "حذف کانال",
            "کانال با همه‌ی پست‌ها، محصولات و عکس‌هایش برای همیشه پاک می‌شود و برگشتی ندارد.",
            "حذف دائمی", danger = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        Api.channelAction(JSONObject().put("action", "delete").put("channel_id", channelId))
                        toast(context, "کانال حذف شد.")
                        nav.resetToHome()
                    } catch (e: ApiException) {
                        toast(context, e.message ?: "خطا")
                    }
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
    if (confirmLeave) {
        ConfirmDialog(
            "ترک کانال", "از این کانال خارج می‌شوی.", "ترک کانال", danger = true,
            onConfirm = {
                confirmLeave = false
                scope.launch {
                    try {
                        Api.channelAction(JSONObject().put("action", "leave").put("channel_id", channelId))
                        nav.resetToHome()
                    } catch (e: ApiException) {
                        toast(context, e.message ?: "خطا")
                    }
                }
            },
            onDismiss = { confirmLeave = false }
        )
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("اطلاعات کانال", onBack = { nav.pop() })
        val c = channel
        when {
            c == null && error == null -> LoadingBox()
            c == null -> ErrorBox(error ?: "") { load() }
            else -> {
                val isOwner = c.s("role") == "owner"
                val isMember = c.sOrNull("role") != null
                val link = Api.channelLink(c.s("slug"))
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().vCard(22.dp).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Avatar(c.s("name"), c.sOrNull("avatar_url"), 92.dp)
                        VText(c.s("name"), 20, bold = true, align = TextAlign.Center)
                        VText("@" + c.s("slug"), 13, color = Muted, ltr = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val cat = categoryOf(c.s("category"))
                            Chip(cat.icon + " " + cat.label, true) {}
                        }
                        c.sOrNull("description")?.let {
                            Spacer(Modifier.height(4.dp))
                            VText(it, 13, color = Color.White.copy(alpha = 0.85f), align = TextAlign.Center)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("اعضا", c.i("member_count").fa(), Modifier.weight(1f))
                        StatCard("محصولات", c.i("product_count").fa(), Modifier.weight(1f))
                    }

                    // لینک
                    Column(Modifier.fillMaxWidth().vCard(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VIcon(VI.Link, 18.dp, AccentSoft)
                            VText("لینک کانال", 13, color = Muted, bold = true)
                        }
                        VText(link, 12, ltr = true, color = AccentSoft)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VOutlineButton("کپی لینک", Modifier.weight(1f)) {
                                clipboard.setText(AnnotatedString(link))
                                toast(context, "لینک کپی شد.")
                            }
                            VOutlineButton("اشتراک‌گذاری", Modifier.weight(1f)) {
                                shareText(context, c.s("name") + "\n" + link)
                            }
                        }
                    }

                    // تماس
                    val phone = c.sOrNull("phone")
                    val city = c.sOrNull("city")
                    val address = c.sOrNull("address")
                    if (phone != null || city != null || address != null) {
                        Column(Modifier.fillMaxWidth().vCard(20.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                            if (phone != null) InfoRow("تلفن", phone.fa(), ltr = true)
                            if (city != null) InfoRow("شهر", city)
                            if (address != null) InfoRow("آدرس", address)
                        }
                        if (phone != null) VButton("تماس با فروشگاه", Modifier.fillMaxWidth(), onClick = { dial(context, phone) })
                    }

                    // محصولات
                    if (products.isNotEmpty()) {
                        SectionTitle("محصولات کانال")
                        products.chunked(3).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowItems.forEach { p -> ProductTile(p, Modifier.weight(1f)) { nav.push(Screen.Product(p.i("id"))) } }
                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }

                    // مدیریت
                    if (isOwner) {
                        SectionTitle("مدیریت")
                        VButton("افزودن محصول", Modifier.fillMaxWidth(), onClick = {
                            nav.push(Screen.ProductForm(channelId, c.s("category"), null))
                        })
                        VOutlineButton("ویرایش کانال", Modifier.fillMaxWidth(), onClick = { nav.push(Screen.EditChannel(c)) })
                        VOutlineButton("حذف کانال", Modifier.fillMaxWidth(), danger = true, onClick = { confirmDelete = true })
                    } else if (isMember) {
                        VOutlineButton("ترک کانال", Modifier.fillMaxWidth(), danger = true, onClick = { confirmLeave = true })
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ProductTile(p: JSONObject, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(SurfaceLight)
        ) {
            RemoteImage(p.sOrNull("cover_url"), Modifier.fillMaxSize(), maxSide = 400)
            if (p.s("availability") == "out_of_stock") {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    VText("ناموجود", 11, color = ErrorColor, bold = true)
                }
            }
        }
        VText(p.s("title"), 11, maxLines = 1)
        VText(
            if (p.b("negotiable")) "توافقی" else formatPrice(p.lOrNull("price")),
            10, color = AccentSoft, maxLines = 1
        )
    }
}
