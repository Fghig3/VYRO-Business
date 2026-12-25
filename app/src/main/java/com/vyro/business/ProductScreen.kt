package com.vyro.business

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun ProductScreen(nav: Nav, productId: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var fullscreenAt by remember { mutableStateOf<Int?>(null) }

    fun load() {
        scope.launch {
            try {
                data = Api.product(productId)
                error = null
            } catch (e: ApiException) {
                error = e.message
            }
        }
    }
    LaunchedEffect(productId) { load() }

    if (confirmDelete) {
        ConfirmDialog(
            "حذف محصول", "محصول با همه‌ی عکس‌هایش از کانال حذف می‌شود.", "حذف", danger = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        Api.productAction(JSONObject().put("action", "delete").put("product_id", productId))
                        toast(context, "محصول حذف شد.")
                        nav.pop()
                    } catch (e: ApiException) {
                        toast(context, e.message ?: "خطا")
                    }
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }

    val d = data
    val images = d?.objOrEmpty("product")?.strings("images") ?: emptyList()

    val full = fullscreenAt
    if (full != null && images.isNotEmpty()) {
        BackHandler { fullscreenAt = null }
        val pager = rememberPagerState(initialPage = full.coerceIn(0, images.size - 1), pageCount = { images.size })
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                RemoteImage(images[page], Modifier.fillMaxSize(), ContentScale.Fit, maxSide = 1800)
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(16.dp).size(42.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .clickable { fullscreenAt = null },
                contentAlignment = Alignment.Center
            ) { VIcon(VI.Close, 22.dp, PureWhite) }
            VText(
                "${(pager.currentPage + 1).fa()} از ${images.size.fa()}", 12, color = PureWhite,
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("محصول", onBack = { nav.pop() })
        when {
            d == null && error == null -> LoadingBox()
            d == null -> ErrorBox(error ?: "") { load() }
            else -> ProductContent(
                nav = nav,
                d = d,
                onReload = { load() },
                onOpenImage = { fullscreenAt = it },
                onDelete = { confirmDelete = true }
            )
        }
    }
}

@Composable
private fun ProductContent(nav: Nav, d: JSONObject, onReload: () -> Unit, onOpenImage: (Int) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = d.objOrEmpty("product")
    val ch = d.objOrEmpty("channel")
    val isOwner = d.b("is_owner")
    val cat = categoryOf(ch.s("category"))
    val images = p.strings("images")
    val availability = p.s("availability")
    val price = p.lOrNull("price")
    val oldPrice = p.lOrNull("old_price")
    val negotiable = false
    val discount = if (price != null && oldPrice != null && oldPrice > price) ((oldPrice - price) * 100 / oldPrice).toInt() else null

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ───── گالری ─────
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp)).background(SurfaceLight)
        ) {
            val pager = rememberPagerState(pageCount = { images.size.coerceAtLeast(1) })
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                RemoteImage(
                    images.getOrNull(page),
                    Modifier.fillMaxSize().clickable { onOpenImage(page) },
                    maxSide = 1200
                )
            }
            if (images.size > 1) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    images.indices.forEach { i ->
                        Box(
                            Modifier.size(if (i == pager.currentPage) 8.dp else 6.dp)
                                .background(if (i == pager.currentPage) PureWhite else PureWhite.copy(alpha = 0.45f), CircleShape)
                        )
                    }
                }
            }
            val badgeColor = when (availability) { "out_of_stock" -> ErrorColor; "preorder" -> WarnColor; else -> OnlineGreen }
            Box(
                Modifier.align(Alignment.TopStart).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) { VText(availabilityLabel(availability), 12, color = badgeColor, bold = true) }
        }

        // ───── عنوان و قیمت ─────
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            VText(p.s("title"), 21, bold = true)

            Column(Modifier.fillMaxWidth().vCard(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (negotiable || price == null) {
                    VText("قیمت ثبت نشده", 20, bold = true, color = AccentSoft)
                    VText("برای اطلاع از قیمت با فروشنده تماس بگیر.", 12, color = Muted)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VText(formatPrice(price), 22, bold = true, color = AccentSoft)
                        if (discount != null) {
                            Box(Modifier.background(ErrorColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                VText("${discount.fa()}٪", 12, bold = true, color = ErrorColor)
                            }
                        }
                    }
                    if (oldPrice != null && discount != null) {
                        Text2(formatPrice(oldPrice))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        VIcon(VI.Eye, 15.dp, Muted)
                        VText(p.i("views").fa(), 11, color = Muted)
                    }
                    p.sOrNull("sku")?.let { VText("${cat.skuLabel}: ${it.fa()}", 11, color = Muted) }
                }
            }

            if (availability == "available" && p.lOrNull("stock_qty") != null) {
                VText("موجودی: ${p.i("stock_qty").fa()} عدد", 12, color = Muted, modifier = Modifier.padding(horizontal = 6.dp))
            }

            // ───── توضیحات ─────
            p.sOrNull("description")?.let { desc ->
                SectionTitle("توضیحات")
                Column(Modifier.fillMaxWidth().vCard(20.dp).padding(16.dp)) { VText(desc, 14) }
            }

            // ───── مشخصات ─────
            val specs = cat.attrs.mapNotNull { def ->
                attrDisplay(def, p.objOrEmpty("attributes"))?.let { def.label to it }
            }
            if (specs.isNotEmpty()) {
                SectionTitle("مشخصات")
                Column(Modifier.fillMaxWidth().vCard(20.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    specs.forEach { (label, value) -> InfoRow(label, value) }
                }
            }

            // ───── فروشنده ─────
            SectionTitle("فروشنده")
            Column(Modifier.fillMaxWidth().vCard(20.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { nav.push(Screen.Channel(ch.i("id"))) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Avatar(ch.s("name"), ch.sOrNull("avatar_url"), 46.dp)
                    Column(Modifier.weight(1f)) {
                        VText(ch.s("name"), 15, bold = true, maxLines = 1)
                        VText("@" + ch.s("slug"), 11, color = Muted, ltr = true)
                    }
                    VText("مشاهده‌ی کانال", 12, color = AccentSoft, bold = true)
                }
                val phone = ch.sOrNull("phone")
                val city = ch.sOrNull("city")
                if (city != null) InfoRow("شهر", city)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (phone != null) VButton("تماس با فروشنده", Modifier.weight(1f), onClick = { dial(context, phone) })
                    VOutlineButton("اشتراک‌گذاری", Modifier.weight(1f)) {
                        val priceLine = if (negotiable || price == null) "قیمت ثبت نشده" else formatPrice(price)
                        shareText(context, p.s("title") + "\n" + priceLine + "\n" + ch.s("name") + "\n" + Api.channelLink(ch.s("slug")))
                    }
                }
            }

            // ───── مدیریت (فقط مدیر) ─────
            if (isOwner) {
                SectionTitle("مدیریت محصول")
                ChipGroup(
                    options = listOf("موجود", "ناموجود", "پیش‌سفارش"),
                    selected = setOf(availabilityLabel(availability)),
                    multi = false
                ) { sel ->
                    val label = sel.firstOrNull() ?: return@ChipGroup
                    val value = when (label) { "ناموجود" -> "out_of_stock"; "پیش‌سفارش" -> "preorder"; else -> "available" }
                    scope.launch {
                        try {
                            Api.productAction(JSONObject().put("action", "set_availability").put("product_id", p.i("id")).put("availability", value))
                            onReload()
                        } catch (e: ApiException) {
                            toast(context, e.message ?: "خطا")
                        }
                    }
                }
                VButton("ویرایش محصول", Modifier.fillMaxWidth(), onClick = {
                    nav.push(Screen.ProductForm(ch.i("id"), ch.s("category"), p))
                })
                VOutlineButton("حذف محصول", Modifier.fillMaxWidth(), danger = true, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun Text2(text: String) {
    androidx.compose.material3.Text(
        text = text,
        color = Muted,
        fontSize = 13.sp,
        fontFamily = YekanFontFamily,
        textDecoration = TextDecoration.LineThrough
    )
}
