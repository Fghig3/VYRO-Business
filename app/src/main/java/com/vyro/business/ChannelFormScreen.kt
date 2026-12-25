@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vyro.business

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val slugRegex = Regex("^[a-z][a-z0-9_]{4,31}$")

@Composable
fun ChannelFormScreen(nav: Nav, editing: JSONObject?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEdit = editing != null

    var name by remember { mutableStateOf(editing?.s("name") ?: "") }
    var description by remember { mutableStateOf(editing?.s("description") ?: "") }
    var category by remember { mutableStateOf(editing?.s("category")?.ifBlank { null } ?: "") }
    var slug by remember { mutableStateOf(editing?.s("slug") ?: "") }
    var phone by remember { mutableStateOf(editing?.s("phone") ?: "") }
    var city by remember { mutableStateOf(editing?.s("city") ?: "") }
    var address by remember { mutableStateOf(editing?.s("address") ?: "") }

    var avatarUrl by remember { mutableStateOf(editing?.sOrNull("avatar_url")) }   // آدرس فعلی روی سرور
    var avatarUri by remember { mutableStateOf<Uri?>(null) }                          // عکس تازه انتخاب‌شده
    var avatarThumb by remember { mutableStateOf<Bitmap?>(null) }

    var slugState by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            avatarUri = uri
            scope.launch {
                avatarThumb = withContext(Dispatchers.IO) { ImagePrep.thumb(context.contentResolver, uri) }
            }
        }
    }

    // بررسی آزاد بودن لینک (فقط هنگام ساخت)
    LaunchedEffect(slug) {
        if (isEdit) return@LaunchedEffect
        if (slug.isEmpty()) {
            slugState = null
            return@LaunchedEffect
        }
        if (!slugRegex.matches(slug)) {
            slugState = false to "لینک باید ۵ تا ۳۲ نویسه باشد، با حرف شروع شود و فقط حروف انگلیسی، عدد و _ داشته باشد."
            return@LaunchedEffect
        }
        slugState = null
        delay(450)
        try {
            val r = Api.checkSlug(slug, 0)
            slugState = r.b("available") to r.s("message")
        } catch (e: ApiException) {
            slugState = null
        }
    }

    fun submit() {
        if (busy) return
        when {
            name.trim().length < 2 -> { error = "نام کانال را وارد کن (حداقل ۲ نویسه)."; return }
            category.isBlank() -> { error = "دسته‌بندی کسب‌وکار را انتخاب کن."; return }
            !isEdit && !slugRegex.matches(slug) -> { error = "لینک کانال معتبر نیست."; return }
            !isEdit && slugState?.first == false -> { error = slugState?.second; return }
        }
        busy = true
        error = null
        scope.launch {
            try {
                var finalAvatar = avatarUrl
                val picked = avatarUri
                if (picked != null) {
                    val bytes = withContext(Dispatchers.IO) { ImagePrep.forUpload(context.contentResolver, picked) }
                        ?: throw ApiException("خواندن عکس ناموفق بود.")
                    finalAvatar = Api.uploadImage(bytes)
                }
                val body = JSONObject()
                    .put("name", name.trim())
                    .put("description", description.trim())
                    .put("category", category)
                    .put("avatar_url", finalAvatar ?: JSONObject.NULL)
                    .put("phone", phone.trim())
                    .put("city", city.trim())
                    .put("address", address.trim())
                if (isEdit) {
                    body.put("action", "update").put("channel_id", editing?.i("id") ?: 0)
                    Api.channelAction(body)
                    toast(context, "تغییرات ذخیره شد.")
                    nav.pop()
                } else {
                    body.put("action", "create").put("slug", slug)
                    val res = Api.channelAction(body)
                    toast(context, "کانال ساخته شد.")
                    nav.replaceTop(Screen.Channel(res.i("channel_id")))
                }
            } catch (e: ApiException) {
                error = e.message
            } finally {
                busy = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(if (isEdit) "ویرایش کانال" else "ساخت کانال", onBack = { nav.pop() })

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // عکس کانال
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(SurfaceDark)
                        .clickable { picker.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    val thumb = avatarThumb
                    if (thumb != null) {
                        Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else if (avatarUrl != null) {
                        RemoteImage(avatarUrl, Modifier.fillMaxSize(), maxSide = 300)
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            VIcon(VI.Camera, 30.dp, AccentSoft)
                            VText("عکس کانال", 11, color = Muted)
                        }
                    }
                }
            }

            FieldLabel("نام کانال", required = true)
            VField(name, { name = it.take(100); error = null }, "مثلاً فروشگاه مد آرزو")

            FieldLabel("توضیحات")
            VField(
                description, { description = it.take(1000) }, "کانال شما درباره‌ی چیست؟ چه محصولاتی می‌فروشید؟",
                singleLine = false, minHeight = 110.dp
            )

            FieldLabel("دسته‌بندی کسب‌وکار", required = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BizCategories.forEach { cat ->
                    Chip(cat.label, category == cat.key, cat.icon) { category = cat.key; error = null }
                }
            }

            FieldLabel("لینک کانال", required = !isEdit)
            if (isEdit) {
                Column(Modifier.fillMaxWidth().vCard(16.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VText(Api.channelLink(slug), 12, color = AccentSoft, ltr = true)
                    VText("لینک کانال بعد از ساخت قابل تغییر نیست.", 11, color = Muted)
                }
            } else {
                VField(
                    value = slug,
                    onValueChange = { raw ->
                        slug = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(32)
                        error = null
                    },
                    hint = "مثلاً arezoo_shop",
                    ltr = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                )
                val st = slugState
                if (st != null) {
                    VText(st.second, 12, color = if (st.first) OnlineGreen else ErrorColor, modifier = Modifier.padding(horizontal = 4.dp))
                }
                if (slug.isNotEmpty()) {
                    VText("مشتری‌ها در VYRO Chat با نوشتن ${Api.channelLink(slug)} کانال را پیدا و عضو می‌شوند.", 11, color = Muted, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }

            VText("اطلاعات تماس (اختیاری)", 13, color = AccentSoft, bold = true, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
            VField(
                phone, { phone = it.take(20) }, "شماره تماس فروشگاه",
                ltr = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            VField(city, { city = it.take(80) }, "شهر")
            VField(address, { address = it.take(300) }, "آدرس", singleLine = false, minHeight = 80.dp)

            if (error != null) VText(error ?: "", 13, color = ErrorColor, modifier = Modifier.padding(horizontal = 4.dp))

            VButton(
                if (isEdit) "ذخیره‌ی تغییرات" else "ساخت کانال",
                Modifier.fillMaxWidth(),
                loading = busy,
                onClick = { submit() }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
