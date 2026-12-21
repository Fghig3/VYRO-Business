@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vyro.business

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed class FormImage {
    data class Remote(val url: String) : FormImage()
    class Local(val uri: Uri, val thumb: Bitmap?) : FormImage()
}

private const val MAX_IMAGES = 8

@Composable
fun ProductFormScreen(nav: Nav, channelId: Int, categoryKey: String, editing: JSONObject?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cat = categoryOf(categoryKey)
    val isEdit = editing != null

    val images = remember {
        mutableStateListOf<FormImage>().apply { editing?.strings("images")?.forEach { add(FormImage.Remote(it)) } }
    }
    var title by remember { mutableStateOf(editing?.s("title") ?: "") }
    var description by remember { mutableStateOf(editing?.s("description") ?: "") }
    var price by remember { mutableStateOf(editing?.lOrNull("price")?.toString() ?: "") }
    var oldPrice by remember { mutableStateOf(editing?.lOrNull("old_price")?.toString() ?: "") }
    var negotiable by remember { mutableStateOf(editing?.b("negotiable") ?: false) }
    var availability by remember { mutableStateOf(editing?.s("availability")?.ifBlank { null } ?: "available") }
    var stockQty by remember { mutableStateOf(editing?.lOrNull("stock_qty")?.toString() ?: "") }
    var sku by remember { mutableStateOf(editing?.s("sku") ?: "") }

    val attrs = remember {
        mutableStateMapOf<String, Any>().apply {
            val saved = editing?.objOrEmpty("attributes") ?: JSONObject()
            cat.attrs.forEach { d ->
                if (!saved.has(d.key) || saved.isNull(d.key)) return@forEach
                when (d.type) {
                    AttrType.TEXT, AttrType.SELECT -> put(d.key, saved.optString(d.key, ""))
                    AttrType.NUMBER -> put(d.key, saved.opt(d.key)?.toString()?.let { digitsOnly(it) } ?: "")
                    AttrType.MULTI -> {
                        val arr = saved.optJSONArray(d.key)
                        if (arr != null) put(d.key, (0 until arr.length()).map { arr.optString(it) }.toSet())
                    }
                    AttrType.BOOL -> put(d.key, saved.optBoolean(d.key, false))
                }
            }
        }
    }

    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val room = MAX_IMAGES - images.size
        uris.take(room.coerceAtLeast(0)).forEach { uri ->
            scope.launch {
                val thumb = withContext(Dispatchers.IO) { ImagePrep.thumb(context.contentResolver, uri) }
                if (images.size < MAX_IMAGES) images.add(FormImage.Local(uri, thumb))
            }
        }
    }

    val priceValue = price.toLongOrNull()
    val oldValue = oldPrice.toLongOrNull()
    val discount = if (!negotiable && priceValue != null && oldValue != null && oldValue > priceValue)
        ((oldValue - priceValue) * 100 / oldValue).toInt() else null

    fun strAttr(k: String): String = attrs[k] as? String ?: ""
    fun multiAttr(k: String): Set<String> = (attrs[k] as? Set<*>)?.map { it.toString() }?.toSet() ?: emptySet()

    fun submit() {
        if (busy) return
        when {
            images.isEmpty() -> { error = "حداقل یک عکس برای محصول انتخاب کن."; return }
            title.trim().length < 2 -> { error = "نام محصول را وارد کن."; return }
            !negotiable && priceValue == null -> { error = "قیمت را وارد کن یا «قیمت توافقی» را روشن کن."; return }
        }
        busy = true
        error = null
        scope.launch {
            try {
                val urls = ArrayList<String>()
                val total = images.count { it is FormImage.Local }
                var done = 0
                for (img in images.toList()) {
                    when (img) {
                        is FormImage.Remote -> urls.add(img.url)
                        is FormImage.Local -> {
                            done++
                            progress = "در حال آپلود عکس ${done.fa()} از ${total.fa()}…"
                            val bytes = withContext(Dispatchers.IO) { ImagePrep.forUpload(context.contentResolver, img.uri) }
                                ?: throw ApiException("خواندن یکی از عکس‌ها ناموفق بود.")
                            urls.add(Api.uploadImage(bytes))
                        }
                    }
                }
                progress = "در حال ذخیره‌ی محصول…"

                val aj = JSONObject()
                cat.attrs.forEach { d ->
                    val v = attrs[d.key]
                    when (d.type) {
                        AttrType.TEXT, AttrType.SELECT ->
                            (v as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { aj.put(d.key, it) }
                        AttrType.NUMBER ->
                            (v as? String)?.let { digitsOnly(it) }?.takeIf { it.isNotEmpty() }?.toLongOrNull()?.let { aj.put(d.key, it) }
                        AttrType.MULTI ->
                            (v as? Set<*>)?.takeIf { it.isNotEmpty() }?.let { s -> aj.put(d.key, jsonArrayOf(s.map { x -> x.toString() })) }
                        AttrType.BOOL ->
                            (v as? Boolean)?.let { aj.put(d.key, it) }
                    }
                }

                val body = JSONObject()
                    .put("title", title.trim())
                    .put("description", description.trim())
                    .put("price", if (negotiable) JSONObject.NULL else (priceValue ?: JSONObject.NULL))
                    .put("old_price", if (negotiable || oldValue == null) JSONObject.NULL else oldValue)
                    .put("negotiable", negotiable)
                    .put("availability", availability)
                    .put("stock_qty", stockQty.toLongOrNull() ?: JSONObject.NULL)
                    .put("sku", sku.trim())
                    .put("attributes", aj)
                    .put("images", jsonArrayOf(urls))

                if (isEdit) {
                    body.put("action", "update").put("product_id", editing?.i("id") ?: 0)
                } else {
                    body.put("action", "create").put("channel_id", channelId)
                }
                Api.productAction(body)
                toast(context, if (isEdit) "محصول ذخیره شد." else "محصول اضافه شد.")
                nav.pop()
            } catch (e: ApiException) {
                error = e.message
            } finally {
                busy = false
                progress = ""
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(if (isEdit) "ویرایش محصول" else "افزودن محصول", cat.icon + " " + cat.label, onBack = { if (!busy) nav.pop() })

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ───── تصاویر ─────
            SectionTitle("تصاویر محصول")
            VText("عکس اول، جلد محصول است و توی کانال نمایش داده می‌شود. تا ${MAX_IMAGES.fa()} عکس.", 11, color = Muted, modifier = Modifier.padding(horizontal = 6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(images.toList()) { index, img ->
                    ImageTile(
                        img = img,
                        isCover = index == 0,
                        onRemove = { images.remove(img) },
                        onMakeCover = { images.remove(img); images.add(0, img) }
                    )
                }
                if (images.size < MAX_IMAGES) {
                    item {
                        Box(
                            Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, Accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .clickable { picker.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                VIcon(VI.Plus, 26.dp, AccentSoft)
                                VText("افزودن عکس", 11, color = AccentSoft)
                            }
                        }
                    }
                }
            }

            // ───── اطلاعات اصلی ─────
            SectionTitle("اطلاعات اصلی")
            FieldLabel("نام محصول", required = true)
            VField(title, { title = it.take(150); error = null }, "مثلاً مانتو کتان تابستانی")
            FieldLabel("توضیحات")
            VField(
                description, { description = it.take(4000) }, "ویژگی‌ها، نحوه‌ی استفاده، شرایط ارسال و…",
                singleLine = false, minHeight = 120.dp, maxLines = 12
            )

            // ───── قیمت ─────
            SectionTitle("قیمت")
            SwitchRow("قیمت توافقی", negotiable, { negotiable = it; error = null }, sub = "قیمت نمایش داده نمی‌شود و مشتری باید تماس بگیرد")
            if (!negotiable) {
                FieldLabel("قیمت (تومان)", required = true)
                VField(
                    price, { price = digitsOnly(it); error = null }, "مثلاً ۱۲۵۰۰۰۰",
                    ltr = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailing = { VText("تومان", 12, color = Muted) }
                )
                if (priceValue != null) VText(formatPrice(priceValue), 12, color = AccentSoft, modifier = Modifier.padding(horizontal = 6.dp))

                FieldLabel("قیمت قبل از تخفیف (اختیاری)")
                VField(
                    oldPrice, { oldPrice = digitsOnly(it) }, "اگر تخفیف دارد، قیمت قبلی را بزن",
                    ltr = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailing = { VText("تومان", 12, color = Muted) }
                )
                if (discount != null) {
                    VText("${discount.fa()}٪ تخفیف", 12, color = OnlineGreen, bold = true, modifier = Modifier.padding(horizontal = 6.dp))
                } else if (oldValue != null && priceValue != null) {
                    VText("قیمت قبلی باید از قیمت فعلی بیشتر باشد؛ در غیر این صورت نادیده گرفته می‌شود.", 11, color = WarnColor, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }

            // ───── موجودی ─────
            SectionTitle("موجودی")
            ChipGroup(
                options = listOf("موجود", "ناموجود", "پیش‌سفارش"),
                selected = setOf(availabilityLabel(availability)),
                multi = false
            ) { sel ->
                val label = sel.firstOrNull() ?: return@ChipGroup
                availability = when (label) { "ناموجود" -> "out_of_stock"; "پیش‌سفارش" -> "preorder"; else -> "available" }
            }
            if (availability == "available") {
                FieldLabel("تعداد موجودی (اختیاری)")
                VField(
                    stockQty, { stockQty = digitsOnly(it, 7) }, "مثلاً ۱۲",
                    ltr = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailing = { VText("عدد", 12, color = Muted) }
                )
            }
            FieldLabel(cat.skuLabel + " (اختیاری)")
            VField(sku, { sku = it.take(60) }, "برای پیگیری خودت", ltr = true)

            // ───── ویژگی‌های مخصوص دسته‌بندی ─────
            SectionTitle("مشخصات ${cat.label}")
            cat.attrs.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (d.type != AttrType.BOOL) FieldLabel(d.label)
                    when (d.type) {
                        AttrType.TEXT -> VField(strAttr(d.key), { attrs[d.key] = it.take(300) }, d.hint.ifBlank { d.label })
                        AttrType.NUMBER -> VField(
                            strAttr(d.key), { attrs[d.key] = digitsOnly(it) }, d.hint.ifBlank { d.label },
                            ltr = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            trailing = { if (d.unit.isNotBlank()) VText(d.unit, 12, color = Muted) }
                        )
                        AttrType.SELECT -> ChipGroup(d.options, setOfNotBlank(strAttr(d.key)), multi = false) { sel ->
                            if (sel.isEmpty()) attrs.remove(d.key) else attrs[d.key] = sel.first()
                        }
                        AttrType.MULTI -> ChipGroup(d.options, multiAttr(d.key), multi = true) { sel ->
                            if (sel.isEmpty()) attrs.remove(d.key) else attrs[d.key] = sel
                        }
                        AttrType.BOOL -> SwitchRow(d.label, (attrs[d.key] as? Boolean) ?: false, { attrs[d.key] = it })
                    }
                }
            }

            if (error != null) VText(error ?: "", 13, color = ErrorColor, modifier = Modifier.padding(horizontal = 4.dp))
            if (busy && progress.isNotBlank()) VText(progress, 12, color = AccentSoft, modifier = Modifier.padding(horizontal = 4.dp))

            VButton(
                if (isEdit) "ذخیره‌ی تغییرات" else "ثبت محصول در کانال",
                Modifier.fillMaxWidth(),
                loading = busy,
                onClick = { submit() }
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun setOfNotBlank(s: String): Set<String> = if (s.isBlank()) emptySet() else setOf(s)

@Composable
private fun ImageTile(img: FormImage, isCover: Boolean, onRemove: () -> Unit, onMakeCover: () -> Unit) {
    Box(
        Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceLight)
    ) {
        when (img) {
            is FormImage.Local -> {
                val t = img.thumb
                if (t != null) Image(t.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            is FormImage.Remote -> RemoteImage(img.url, Modifier.fillMaxSize(), maxSide = 300)
        }
        Box(
            Modifier.align(Alignment.TopStart).padding(6.dp).size(26.dp)
                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Close, 14.dp, Color.White, 2.4f) }

        if (isCover) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(6.dp)
                    .background(Accent, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
            ) { VText("جلد", 10, bold = true) }
        } else {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onMakeCover).padding(horizontal = 8.dp, vertical = 2.dp)
            ) { VText("انتخاب جلد", 10) }
        }
    }
}
