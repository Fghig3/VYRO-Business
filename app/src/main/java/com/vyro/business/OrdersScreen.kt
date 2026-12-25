package com.vyro.business

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

// ======================================================================
//  نسخه ۴: بخش سفارش‌ها
//  سفارش از سبد خرید VYRO Chat ثبت می‌شود؛ اینجا فروشنده آن را مدیریت می‌کند.
// ======================================================================

/** وضعیت‌های سفارش به ترتیب مراحل (لغو جداست) */
val ORDER_FLOW = listOf("new", "confirmed", "sent", "done")

fun orderStatusLabel(key: String): String = when (key) {
    "new" -> "جدید"
    "confirmed" -> "تأیید شده"
    "sent" -> "ارسال شده"
    "done" -> "تحویل شده"
    "canceled" -> "لغو شده"
    else -> key
}

val SentBlue = Color(0xFF3FA7D6)

fun orderStatusColor(key: String): Color = when (key) {
    "new" -> WarnColor
    "confirmed" -> AccentSoft
    "sent" -> SentBlue
    "done" -> OnlineGreen
    "canceled" -> ErrorColor
    else -> Muted
}

/** کد را از متن واردشده (کد خالی یا لینک vyro://order/CODE) بیرون می‌کشد */
fun orderCodeFrom(input: String): String? {
    val m = Regex("([A-Za-z0-9]{6,12})\\s*$").find(input.trim()) ?: return null
    return m.groupValues[1].uppercase()
}

/** باز کردن یک لینک داخل VYRO Chat (vyro://dm/USER یا vyro://order/CODE) */
fun openInVyroChat(context: Context, link: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .setPackage("com.vyro.chat")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        toast(context, "VYRO Chat روی این گوشی نصب نیست.")
        false
    } catch (e: Exception) {
        toast(context, "باز کردن VYRO Chat ممکن نشد.")
        false
    }
}

fun messageCustomer(context: Context, buyerId: Int) {
    if (buyerId <= 0) {
        toast(context, "اطلاعات مشتری پیدا نشد.")
        return
    }
    openInVyroChat(context, "vyro://dm/$buyerId")
}

@Composable
fun OrderStatusChip(status: String, small: Boolean = false) {
    val c = orderStatusColor(status)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.14f))
            .border(1.dp, c.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = if (small) 9.dp else 12.dp, vertical = if (small) 3.dp else 5.dp)
    ) {
        VText(orderStatusLabel(status), if (small) 11 else 12, bold = true, color = c)
    }
}

// ───────────────────────────── فهرست سفارش‌ها ─────────────────────────────

private val orderFilters = listOf(
    "" to "همه",
    "new" to "جدید",
    "confirmed" to "تأیید شده",
    "sent" to "ارسال شده",
    "done" to "تحویل شده",
    "canceled" to "لغو شده"
)

@Composable
fun OrdersScreen(nav: Nav, channelId: Int, channelName: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf(OrdersMemory.lastFilter ?: "") }
    var orders by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var counts by remember { mutableStateOf(JSONObject()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var codeInput by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf(0) }

    fun load(more: Boolean = false) {
        val mine = if (more) requestId else requestId + 1
        requestId = mine
        scope.launch {
            if (more) loadingMore = true else loading = true
            try {
                val res = Api.sellerOrders(channelId, filter, offset = if (more) orders.size else 0)
                if (mine != requestId) return@launch
                val fresh = res.list("orders")
                orders = if (more) (orders + fresh).distinctBy { it.s("code") } else fresh
                counts = res.objOrEmpty("counts")
                hasMore = res.b("has_more")
                error = null
            } catch (e: ApiException) {
                if (mine == requestId) error = e.message
            } finally {
                if (mine == requestId) {
                    loading = false
                    loadingMore = false
                }
            }
        }
    }

    LaunchedEffect(filter) {
        OrdersMemory.lastFilter = filter
        load()
    }

    fun openByCode() {
        val code = orderCodeFrom(codeInput)
        if (code == null) {
            toast(context, "کد یا لینک سفارش را درست وارد کن.")
            return
        }
        codeInput = ""
        nav.push(Screen.OrderDetail(code))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = "سفارش‌ها",
            subtitle = channelName ?: "همه‌ی کانال‌های من",
            onBack = { nav.pop() }
        ) {
            IconAction(VI.Refresh, onClick = { load() }, tint = AccentSoft)
        }

        // باز کردن سفارش با کد یا لینک
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VField(
                value = codeInput,
                onValueChange = { codeInput = it.take(60) },
                hint = "کد یا لینک سفارش…",
                modifier = Modifier.weight(1f),
                ltr = codeInput.isNotEmpty(),
                minHeight = 48.dp,
                trailing = {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).clickable { openByCode() },
                        contentAlignment = Alignment.Center
                    ) { VIcon(VI.Search, 20.dp, AccentSoft) }
                }
            )
        }

        // فیلتر وضعیت با تعداد هر کدام
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderFilters.forEach { (key, label) ->
                val n = counts.optInt(if (key == "") "all" else key, 0)
                Chip(if (n > 0) "$label ${n.fa()}" else label, filter == key) { filter = key }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && orders.isEmpty() -> LoadingBox()
                error != null && orders.isEmpty() -> ErrorBox(error ?: "") { load() }
                orders.isEmpty() -> EmptyBox(
                    if (filter == "") "هنوز سفارشی نرسیده.\nمشتری‌ها از سبد خرید VYRO Chat سفارش ثبت می‌کنند و همین‌جا می‌بینی."
                    else "سفارشی با وضعیت «${orderStatusLabel(filter)}» نداری."
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(orders, key = { it.s("code") }) { o ->
                        OrderRow(
                            o,
                            showChannel = channelId <= 0,
                            onClick = { nav.push(Screen.OrderDetail(o.s("code"))) },
                            onMessage = { messageCustomer(context, o.objOrEmpty("buyer").i("id")) }
                        )
                    }
                    if (hasMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                if (loadingMore) {
                                    CircularProgressIndicator(color = AccentSoft, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                } else {
                                    VOutlineButton("سفارش‌های بیشتر", Modifier.width(180.dp)) { load(more = true) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** آخرین فیلتر انتخاب‌شده تا بعد از برگشتن از جزئیات سفارش حفظ شود */
object OrdersMemory {
    var lastFilter: String? = null
}

@Composable
private fun OrderRow(o: JSONObject, showChannel: Boolean, onClick: () -> Unit, onMessage: () -> Unit) {
    val buyer = o.objOrEmpty("buyer")
    val items = o.list("items")
    val status = o.s("status")

    Column(
        modifier = Modifier.fillMaxWidth().vCard(20.dp).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VIcon(VI.Package, 18.dp, AccentSoft, 1.9f)
            Spacer(Modifier.width(8.dp))
            VText("#" + o.s("code"), 14, bold = true, ltr = true)
            Spacer(Modifier.weight(1f))
            OrderStatusChip(status, small = true)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(buyer.s("name"), buyer.sOrNull("avatar_url"), 38.dp)
            Column(Modifier.weight(1f)) {
                VText(buyer.s("name").ifBlank { "مشتری" }, 14, bold = true, maxLines = 1)
                val sub = if (showChannel) o.objOrEmpty("channel").s("name") + " • " + timeAgo(o.sOrNull("created_at"))
                else timeAgo(o.sOrNull("created_at"))
                VText(sub, 11, color = Muted, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AccentDeep)
                    .clickable(onClick = onMessage)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VIcon(VI.Chats, 15.dp, PureWhite, 2f)
                    VText("پیام", 12, bold = true, color = PureWhite)
                }
            }
        }

        // تصویر چند قلم اول + خلاصه
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.take(4).forEach { line ->
                RemoteImage(
                    line.sOrNull("cover_url"),
                    Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceLight),
                    maxSide = 160
                ) { VIcon(VI.Package, 18.dp, Muted) }
            }
            if (items.size > 4) VText("+" + (items.size - 4).fa(), 12, color = Muted)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                VText("${o.i("item_count").fa()} عدد", 11, color = Muted)
                VText(formatPrice(o.l("total")), 14, bold = true, color = AccentSoft)
            }
        }
    }
}

// ───────────────────────────── جزئیات سفارش ─────────────────────────────

@Composable
fun OrderDetailScreen(nav: Nav, code: String) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var order by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyStatus by remember { mutableStateOf<String?>(null) }
    var notifyBuyer by remember { mutableStateOf(true) }
    var confirmCancel by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var savingNote by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            try {
                val o = Api.order(code).objOrEmpty("order")
                order = o
                note = o.s("seller_note")
                error = null
            } catch (e: ApiException) {
                error = e.message
            }
        }
    }
    LaunchedEffect(code) { load() }

    fun changeStatus(newStatus: String) {
        val o = order ?: return
        if (busyStatus != null || o.s("status") == newStatus) return
        busyStatus = newStatus
        scope.launch {
            try {
                val updated = Api.setOrderStatus(code, newStatus).objOrEmpty("order")
                order = updated
                toast(context, "وضعیت سفارش: " + orderStatusLabel(newStatus))
                if (notifyBuyer) {
                    try {
                        Api.messageUser(updated.objOrEmpty("buyer").i("id"), statusMessage(updated))
                    } catch (e: ApiException) {
                        toast(context, "وضعیت ذخیره شد ولی پیام به مشتری نرسید: " + (e.message ?: ""))
                    }
                }
            } catch (e: ApiException) {
                toast(context, e.message ?: "تغییر وضعیت ناموفق بود.")
            } finally {
                busyStatus = null
            }
        }
    }

    fun saveNote() {
        if (savingNote) return
        savingNote = true
        scope.launch {
            try {
                order = Api.setSellerNote(code, note.trim()).objOrEmpty("order")
                toast(context, "توضیح ذخیره شد؛ مشتری هم آن را در جزئیات سفارش می‌بیند.")
            } catch (e: ApiException) {
                toast(context, e.message ?: "ذخیره ناموفق بود.")
            } finally {
                savingNote = false
            }
        }
    }

    val o = order
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = "سفارش #$code",
            subtitle = o?.objOrEmpty("channel")?.s("name"),
            onBack = { nav.pop() }
        ) {
            if (o != null) {
                IconAction(VI.Share, onClick = { shareText(context, orderShareText(o)) }, tint = AccentSoft)
            }
        }

        if (o == null) {
            if (error != null) ErrorBox(error ?: "") { load() } else LoadingBox()
        } else {
            run {
                val status = o.s("status")
                val buyer = o.objOrEmpty("buyer")
                val buyerId = buyer.i("id")
                val canceledByBuyer = status == "canceled" && o.s("canceled_by") == "buyer"
                val isSeller = o.s("role") == "seller"

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ───── خلاصه و لینک ─────
                    item {
                        Column(
                            Modifier.fillMaxWidth().vCard(22.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    VText("کد سفارش", 11, color = Muted)
                                    VText(code, 20, bold = true, ltr = true)
                                }
                                OrderStatusChip(status)
                            }
                            InfoRow("ثبت", formatDateTime(o.sOrNull("created_at")))
                            if (o.sOrNull("updated_at") != null && o.s("updated_at") != o.s("created_at")) {
                                InfoRow("آخرین تغییر", timeAgo(o.sOrNull("updated_at")))
                            }
                            // لینک سفارش: هم فروشنده هم خریدار همین لینک را دارند
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceLight)
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VIcon(VI.Link, 18.dp, AccentSoft)
                                Spacer(Modifier.width(8.dp))
                                VText(o.s("link"), 13, ltr = true, maxLines = 1, modifier = Modifier.weight(1f))
                                IconAction(VI.Copy, onClick = {
                                    clipboard.setText(AnnotatedString(o.s("link")))
                                    toast(context, "لینک سفارش کپی شد.")
                                }, tint = AccentSoft)
                            }
                            VText(
                                "این لینک را خریدار هم دارد؛ داخل VYRO Chat با لمس آن همین سفارش باز می‌شود.",
                                11, color = Muted
                            )
                        }
                    }

                    // ───── مشتری ─────
                    item {
                        Column(
                            Modifier.fillMaxWidth().vCard(22.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionTitle("مشتری")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Avatar(buyer.s("name"), buyer.sOrNull("avatar_url"), 48.dp)
                                Column(Modifier.weight(1f)) {
                                    VText(buyer.s("name").ifBlank { "مشتری" }, 15, bold = true, maxLines = 1)
                                    buyer.sOrNull("public_username")?.let { VText("@$it", 12, color = AccentSoft, ltr = true) }
                                }
                            }
                            VButton("پیام به مشتری", Modifier.fillMaxWidth()) { messageCustomer(context, buyerId) }
                            o.sOrNull("buyer_note")?.let {
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceLight).padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    VText("توضیح مشتری", 11, color = Muted, bold = true)
                                    VText(it, 13)
                                }
                            }
                        }
                    }

                    // ───── اقلام ─────
                    item {
                        Column(
                            Modifier.fillMaxWidth().vCard(22.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionTitle("اقلام سفارش")
                            o.list("items").forEach { line ->
                                val pid = if (line.isNull("product_id")) 0 else line.i("product_id")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = pid > 0) { nav.push(Screen.Product(pid)) },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RemoteImage(
                                        line.sOrNull("cover_url"),
                                        Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceLight),
                                        maxSide = 240
                                    ) { VIcon(VI.Package, 22.dp, Muted) }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        VText(line.s("title"), 13, bold = true, maxLines = 2)
                                        VText("${line.i("qty").fa()} × ${formatPrice(line.l("price"))}", 11, color = Muted)
                                    }
                                    VText(formatPrice(line.l("price") * line.i("qty")), 13, bold = true)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VText("جمع کل (${o.i("item_count").fa()} عدد)", 13, color = Muted, modifier = Modifier.weight(1f))
                                VText(formatPrice(o.l("total")), 17, bold = true, color = AccentSoft)
                            }
                            VText("پرداخت و ارسال با هماهنگی خودت و مشتری انجام می‌شود.", 11, color = Muted)
                        }
                    }

                    // ───── وضعیت ─────
                    if (isSeller) item {
                        Column(
                            Modifier.fillMaxWidth().vCard(22.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionTitle("وضعیت سفارش")
                            if (canceledByBuyer) {
                                VText("این سفارش را خود مشتری لغو کرده است.", 13, color = ErrorColor)
                            } else {
                                val currentStep = ORDER_FLOW.indexOf(status)
                                ORDER_FLOW.forEachIndexed { index, key ->
                                    val reached = currentStep >= index
                                    val selected = status == key
                                    val c = orderStatusColor(key)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) c.copy(alpha = 0.12f) else Color.Transparent)
                                            .border(1.dp, if (selected) c.copy(alpha = 0.5f) else Hairline, RoundedCornerShape(14.dp))
                                            .clickable(enabled = busyStatus == null && !selected) { changeStatus(key) }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (reached) c else SurfaceLight),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (busyStatus == key) {
                                                CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                            } else if (reached) {
                                                VIcon(VI.Check, 14.dp, PureWhite, 2.6f)
                                            } else {
                                                VText((index + 1).fa(), 11, color = Muted)
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            VText(orderStatusLabel(key), 14, bold = selected, color = if (reached) Color.White else Muted)
                                            VText(statusHint(key), 11, color = Muted)
                                        }
                                    }
                                }
                                if (status != "canceled") {
                                    VOutlineButton("لغو سفارش", Modifier.fillMaxWidth(), danger = true) { confirmCancel = true }
                                } else {
                                    VText("سفارش لغو شده؛ برای فعال‌کردن دوباره یکی از مراحل بالا را بزن.", 12, color = ErrorColor)
                                }
                                SwitchRow(
                                    "اطلاع به مشتری",
                                    notifyBuyer,
                                    { notifyBuyer = it },
                                    sub = "با هر تغییر وضعیت، پیامی با لینک سفارش در VYRO Chat برای مشتری فرستاده می‌شود."
                                )
                            }
                        }
                    }

                    // ───── توضیح فروشنده ─────
                    if (isSeller) item {
                        Column(
                            Modifier.fillMaxWidth().vCard(22.dp).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionTitle("توضیح برای مشتری")
                            VText("مثلاً کد رهگیری پست، زمان تحویل یا شماره کارت. مشتری آن را در جزئیات سفارش می‌بیند.", 11, color = Muted)
                            VField(
                                value = note,
                                onValueChange = { note = it.take(500) },
                                hint = "توضیح (اختیاری)",
                                singleLine = false,
                                minHeight = 90.dp
                            )
                            VButton(
                                "ذخیره توضیح",
                                Modifier.fillMaxWidth(),
                                enabled = note.trim() != o.s("seller_note").trim(),
                                loading = savingNote
                            ) { saveNote() }
                        }
                    }

                    item {
                        VOutlineButton("باز کردن سفارش در VYRO Chat", Modifier.fillMaxWidth()) {
                            openInVyroChat(context, o.s("link"))
                        }
                    }
                }
            }
        }
    }

    if (confirmCancel) {
        ConfirmDialog(
            title = "لغو سفارش",
            message = "سفارش #$code لغو شود؟" + if (notifyBuyer) "\nبه مشتری هم در VYRO Chat خبر داده می‌شود." else "",
            confirmText = "لغو سفارش",
            danger = true,
            onConfirm = {
                confirmCancel = false
                changeStatus("canceled")
            },
            onDismiss = { confirmCancel = false }
        )
    }
}

private fun statusHint(key: String): String = when (key) {
    "new" -> "سفارش رسیده و منتظر بررسی توست"
    "confirmed" -> "موجودی و قیمت را تأیید کردی"
    "sent" -> "کالا برای مشتری فرستاده شد"
    "done" -> "مشتری کالا را تحویل گرفت"
    else -> ""
}

/** متن پیام خودکار به مشتری بعد از تغییر وضعیت */
private fun statusMessage(o: JSONObject): String {
    val code = o.s("code")
    val shop = o.objOrEmpty("channel").s("name")
    val head = when (o.s("status")) {
        "new" -> "🕒 سفارش #$code شما در «$shop» در حال بررسی است."
        "confirmed" -> "✅ سفارش #$code شما در «$shop» تأیید شد."
        "sent" -> "🚚 سفارش #$code شما از «$shop» ارسال شد."
        "done" -> "🎉 سفارش #$code شما تحویل شد. ممنون از خریدتان!"
        "canceled" -> "❌ سفارش #$code شما در «$shop» لغو شد."
        else -> "وضعیت سفارش #$code تغییر کرد."
    }
    val note = o.sOrNull("seller_note")
    return buildString {
        append(head)
        if (note != null) append("\n📝 ").append(note)
        append("\n").append(o.s("link"))
    }
}

private fun orderShareText(o: JSONObject): String = buildString {
    append("سفارش #").append(o.s("code"))
    append(" — ").append(o.objOrEmpty("channel").s("name")).append("\n")
    o.list("items").forEach {
        append("• ").append(it.s("title")).append(" × ").append(it.i("qty").fa()).append("\n")
    }
    append("جمع: ").append(formatPrice(o.l("total"))).append("\n")
    append(o.s("link"))
}
