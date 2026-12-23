@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vyro.business

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun mergeFresh(old: List<JSONObject>, fresh: List<JSONObject>, hasMoreFresh: Boolean): List<JSONObject> {
    if (fresh.isEmpty()) return if (!hasMoreFresh) emptyList() else old
    val minFresh = fresh.minOf { it.i("id") }
    val keepOld = if (hasMoreFresh) old.filter { it.i("id") < minFresh } else emptyList()
    return (fresh + keepOld).sortedByDescending { it.i("id") }
}

@Composable
fun ChannelScreen(nav: Nav, channelId: Int, slug: String?) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    var channel by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var posts by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<JSONObject?>(null) }
    var editTarget by remember { mutableStateOf<JSONObject?>(null) }

    val ch = channel
    val isOwner = ch?.s("role") == "owner"
    val isMember = ch?.sOrNull("role") != null
    val cid = ch?.i("id") ?: channelId

    fun loadChannel() {
        scope.launch {
            try {
                channel = Api.channelDetail(channelId, slug).objOrEmpty("channel")
                error = null
            } catch (e: ApiException) {
                error = e.message
            }
        }
    }

    suspend fun refreshPosts(id: Int) {
        try {
            val res = Api.posts(id)
            posts = mergeFresh(posts, res.list("posts"), res.b("has_more"))
            if (posts.size <= 30) hasMore = res.b("has_more")
        } catch (e: ApiException) {
            // خطای موقت شبکه؛ دفعه‌ی بعد دوباره امتحان می‌شود
        }
    }

    LaunchedEffect(channelId, slug) { loadChannel() }

    // با ارسال پیام یا ثبت محصول تازه (مدیر)، فید به آخر صفحه برمی‌گردد
    val newestPostId = posts.firstOrNull()?.i("id")
    LaunchedEffect(newestPostId, isOwner) {
        if (isOwner && newestPostId != null) listState.animateScrollToItem(0)
    }
    LaunchedEffect(ch?.i("id")) {
        val id = ch?.i("id") ?: return@LaunchedEffect
        refreshPosts(id)
        while (true) {
            delay(10_000)
            refreshPosts(id)
        }
    }

    fun loadOlder() {
        if (loadingMore || !hasMore || posts.isEmpty()) return
        scope.launch {
            loadingMore = true
            try {
                val res = Api.posts(cid, beforeId = posts.last().i("id"))
                posts = posts + res.list("posts")
                hasMore = res.b("has_more")
            } catch (e: ApiException) {
                toast(context, e.message ?: "خطا")
            } finally {
                loadingMore = false
            }
        }
    }

    fun sendText() {
        val text = input.trim()
        if (text.isEmpty() || sending) return
        sending = true
        scope.launch {
            try {
                Api.postAction(JSONObject().put("action", "add_text").put("channel_id", cid).put("content", text))
                input = ""
                refreshPosts(cid)
                listState.animateScrollToItem(0)
            } catch (e: ApiException) {
                toast(context, e.message ?: "ارسال نشد")
            } finally {
                sending = false
            }
        }
    }

    fun join() {
        scope.launch {
            try {
                Api.channelAction(JSONObject().put("action", "join").put("channel_id", cid))
                loadChannel()
            } catch (e: ApiException) {
                toast(context, e.message ?: "خطا")
            }
        }
    }

    if (confirmLeave) {
        ConfirmDialog(
            "ترک کانال", "از این کانال خارج می‌شوی. هر وقت خواستی دوباره عضو شو.", "ترک کانال", danger = true,
            onConfirm = {
                confirmLeave = false
                scope.launch {
                    try {
                        Api.channelAction(JSONObject().put("action", "leave").put("channel_id", cid))
                        nav.pop()
                    } catch (e: ApiException) {
                        toast(context, e.message ?: "خطا")
                    }
                }
            },
            onDismiss = { confirmLeave = false }
        )
    }

    val dt = deleteTarget
    if (dt != null) {
        val isProduct = dt.s("kind") == "product"
        ConfirmDialog(
            if (isProduct) "حذف محصول" else "حذف پیام",
            if (isProduct) "محصول با همه‌ی عکس‌هایش برای همیشه حذف می‌شود." else "این پیام از کانال حذف می‌شود.",
            "حذف", danger = true,
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        Api.postAction(JSONObject().put("action", "delete").put("post_id", dt.i("id")))
                        refreshPosts(cid)
                    } catch (e: ApiException) {
                        toast(context, e.message ?: "خطا")
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    val et = editTarget
    if (et != null) {
        var text by remember(et.i("id")) { mutableStateOf(et.s("content")) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            containerColor = SurfaceDark,
            title = { VText("ویرایش پیام", 17, bold = true) },
            text = { VField(text, { text = it.take(4000) }, "متن پیام", singleLine = false, minHeight = 100.dp) },
            confirmButton = {
                VText(
                    "ذخیره", 14, bold = true, color = AccentSoft,
                    modifier = Modifier.clickable {
                        val t = text.trim()
                        if (t.isNotEmpty()) {
                            editTarget = null
                            scope.launch {
                                try {
                                    Api.postAction(JSONObject().put("action", "edit").put("post_id", et.i("id")).put("content", t))
                                    refreshPosts(cid)
                                } catch (e: ApiException) {
                                    toast(context, e.message ?: "خطا")
                                }
                            }
                        }
                    }.padding(10.dp)
                )
            },
            dismissButton = { VText("انصراف", 14, color = Muted, modifier = Modifier.clickable { editTarget = null }.padding(10.dp)) }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ───── سربرگ کانال (مثل تلگرام) ─────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF101A13), Color(0xFF0C130F))))
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackButton { nav.pop() }
            Spacer(Modifier.size(10.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = ch != null) { nav.push(Screen.ChannelInfo(cid)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Avatar(ch?.s("name") ?: "؟", ch?.sOrNull("avatar_url"), 42.dp)
                Column(Modifier.weight(1f)) {
                    VText(ch?.s("name") ?: "در حال بارگذاری…", 15, bold = true, maxLines = 1)
                    VText(
                        if (ch == null) "" else "${ch.i("member_count").fa()} عضو • ${categoryOf(ch.s("category")).label}",
                        10, color = Muted, maxLines = 1
                    )
                }
            }
            Box {
                IconAction(VI.More, onClick = { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.vCard(16.dp)) {
                    DropdownMenuItem(
                        text = { VText("اطلاعات کانال", 14) },
                        leadingIcon = { VIcon(VI.Info, 20.dp, AccentSoft) },
                        onClick = { menu = false; nav.push(Screen.ChannelInfo(cid)) }
                    )
                    DropdownMenuItem(
                        text = { VText("کپی لینک", 14) },
                        leadingIcon = { VIcon(VI.Copy, 20.dp, AccentSoft) },
                        onClick = {
                            menu = false
                            ch?.let { clipboard.setText(AnnotatedString(Api.channelLink(it.s("slug")))); toast(context, "لینک کپی شد.") }
                        }
                    )
                    DropdownMenuItem(
                        text = { VText("اشتراک‌گذاری لینک", 14) },
                        leadingIcon = { VIcon(VI.Share, 20.dp, AccentSoft) },
                        onClick = {
                            menu = false
                            ch?.let { shareText(context, it.s("name") + "\n" + Api.channelLink(it.s("slug"))) }
                        }
                    )
                    if (isOwner) {
                        DropdownMenuItem(
                            text = { VText("ویرایش کانال", 14) },
                            leadingIcon = { VIcon(VI.Edit, 20.dp, AccentSoft) },
                            onClick = { menu = false; ch?.let { nav.push(Screen.EditChannel(it)) } }
                        )
                    } else if (isMember) {
                        DropdownMenuItem(
                            text = { VText("ترک کانال", 14, color = ErrorColor) },
                            leadingIcon = { VIcon(VI.Logout, 20.dp, ErrorColor) },
                            onClick = { menu = false; confirmLeave = true }
                        )
                    }
                }
            }
        }

        // ───── فید پست‌ها ─────
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                ch == null && error != null -> ErrorBox(error ?: "") { loadChannel() }
                ch == null -> LoadingBox()
                posts.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.padding(32.dp).vCard(22.dp).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VIcon(VI.Store, 40.dp, AccentSoft)
                        VText(if (isOwner) "کانال هنوز خالی است" else "هنوز پستی ثبت نشده", 15, bold = true)
                        if (isOwner) VText("با دکمه‌ی + پایین صفحه اولین محصولت رو اضافه کن.", 12, color = Muted, align = TextAlign.Center)
                    }
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(posts, key = { it.i("id") }) { post ->
                        val index = posts.indexOf(post)
                        val older = posts.getOrNull(index + 1)
                        val showDay = older == null || dayKeyOf(older.s("created_at")) != dayKeyOf(post.s("created_at"))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showDay) DayChip(dayHeaderText(post.s("created_at")))
                            PostBubble(
                                post = post,
                                isOwner = isOwner,
                                onOpenProduct = { nav.push(Screen.Product(post.i("product_id"))) },
                                onEditProduct = {
                                    scope.launch {
                                        try {
                                            val p = Api.product(post.i("product_id")).objOrEmpty("product")
                                            nav.push(Screen.ProductForm(cid, ch?.s("category") ?: "other", p))
                                        } catch (e: ApiException) {
                                            toast(context, e.message ?: "خطا")
                                        }
                                    }
                                },
                                onEditText = { editTarget = post },
                                onDelete = { deleteTarget = post },
                                onSaveCaption = { text ->
                                    try {
                                        Api.postAction(JSONObject().put("action", "edit").put("post_id", post.i("id")).put("content", text))
                                        posts = posts.map { if (it.i("id") == post.i("id")) JSONObject(it.toString()).put("content", text) else it }
                                        true
                                    } catch (e: ApiException) {
                                        toast(context, e.message ?: "ذخیره نشد")
                                        false
                                    }
                                }
                            )
                        }
                    }
                    if (hasMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(6.dp), contentAlignment = Alignment.Center) {
                                VOutlineButton(
                                    if (loadingMore) "در حال دریافت…" else "پست‌های قدیمی‌تر",
                                    Modifier.size(width = 170.dp, height = 42.dp),
                                    onClick = { loadOlder() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // ───── نوار پایین ─────
        if (ch != null) {
            if (isOwner) {
                OwnerComposer(
                    input = input,
                    onInput = { input = it },
                    sending = sending,
                    onSend = { sendText() },
                    onAddProduct = { nav.push(Screen.ProductForm(cid, ch.s("category"), null)) }
                )
            } else if (!isMember) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) {
                    VButton("عضو شدن در کانال", Modifier.fillMaxWidth(), onClick = { join() })
                }
            } else {
                Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    VText("فقط مدیر کانال می‌تواند پست بگذارد", 12, color = Muted)
                }
            }
        }
    }
}

@Composable
private fun DayChip(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 4.dp)) {
            VText(text, 11, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** نوار نوشتن مدیر: پیام‌ها دقیقاً بالای همین کادر قرار می‌گیرند؛ دکمه‌ی + برای افزودن محصول داخل نوار است */
@Composable
private fun OwnerComposer(
    input: String,
    onInput: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onAddProduct: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .padding(top = 4.dp, bottom = 9.dp)
            .heightIn(min = 58.dp)
            .vCard(30.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val canSend = input.isNotBlank() && !sending
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    if (canSend) Brush.linearGradient(listOf(Accent, AccentDeep)) else SolidColor(SurfaceLight),
                    CircleShape
                )
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Send, 24.dp, if (canSend) Color.White else Muted, 2f, mirror = false) }

        Spacer(Modifier.size(8.dp))

        BasicTextField(
            value = input,
            onValueChange = onInput,
            cursorBrush = SolidColor(Color.White),
            modifier = Modifier.weight(1f).heightIn(min = 35.dp, max = 140.dp),
            textStyle = TextStyle(
                textDirection = TextDirection.ContentOrRtl,
                textAlign = TextAlign.Start,
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = YekanFontFamily
            ),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    if (input.isEmpty()) VText("اعلان یا پیام برای کانال…", 12, color = Muted)
                    inner()
                }
            }
        )

        Spacer(Modifier.size(8.dp))

        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF4FBF93), Color(0xFF2F8E6C))), CircleShape)
                .clickable(onClick = onAddProduct),
            contentAlignment = Alignment.Center
        ) { VIcon(VI.Plus, 24.dp, Color.White, 2.4f) }
    }
}

@Composable
private fun PostBubble(
    post: JSONObject,
    isOwner: Boolean,
    onOpenProduct: () -> Unit,
    onEditProduct: () -> Unit,
    onEditText: () -> Unit,
    onDelete: () -> Unit,
    onSaveCaption: suspend (String) -> Boolean
) {
    var menu by remember { mutableStateOf(false) }
    val isProduct = post.s("kind") == "product"

    // پست‌های کانال سمت چپ صفحه (مثل پیام‌های دیگران در چت)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(ChannelBubble, RoundedCornerShape(topStart = 19.dp, topEnd = 19.dp, bottomStart = 19.dp, bottomEnd = 5.dp))
                .padding(if (isProduct) 5.dp else 12.dp)
        ) {
            if (isProduct) {
                Box {
                    ProductImageBlock(post, onClick = onOpenProduct, onLongClick = { if (isOwner) menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.vCard(16.dp)) {
                        DropdownMenuItem(
                            text = { VText("ویرایش محصول", 14) },
                            leadingIcon = { VIcon(VI.Edit, 20.dp, AccentSoft) },
                            onClick = { menu = false; onEditProduct() }
                        )
                        DropdownMenuItem(
                            text = { VText("حذف محصول", 14, color = ErrorColor) },
                            leadingIcon = { VIcon(VI.Trash, 20.dp, ErrorColor) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
                CaptionBox(
                    saved = post.s("content"),
                    editable = isOwner,
                    key = post.i("id"),
                    onSave = onSaveCaption
                )
            } else {
                Box {
                    Column(
                        Modifier.combinedClickable(onClick = {}, onLongClick = { if (isOwner) menu = true })
                    ) {
                        VText(post.s("content"), 14)
                        Spacer(Modifier.height(4.dp))
                        VText(clockText(post.s("created_at")), 10, color = Muted, modifier = Modifier.align(Alignment.End))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.vCard(16.dp)) {
                        DropdownMenuItem(
                            text = { VText("ویرایش", 14) },
                            leadingIcon = { VIcon(VI.Edit, 20.dp, AccentSoft) },
                            onClick = { menu = false; onEditText() }
                        )
                        DropdownMenuItem(
                            text = { VText("حذف", 14, color = ErrorColor) },
                            leadingIcon = { VIcon(VI.Trash, 20.dp, ErrorColor) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

/** فقط عکس محصول؛ با چیپ تعداد عکس، برچسب موجودی و ساعت */
@Composable
private fun ProductImageBlock(post: JSONObject, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp, bottomStart = 15.dp, bottomEnd = 15.dp))
            .background(SurfaceLight)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        RemoteImage(post.sOrNull("cover_url"), Modifier.fillMaxSize(), maxSide = 800)

        val availability = post.s("availability")
        if (availability == "out_of_stock") {
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) { VText("ناموجود", 11, color = ErrorColor, bold = true) }
        } else if (availability == "preorder") {
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) { VText("پیش‌سفارش", 11, color = WarnColor, bold = true) }
        }
        if (post.i("images_count") > 1) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VIcon(VI.Photo, 13.dp, Color.White, 2f)
                VText(post.i("images_count").fa(), 11, bold = true)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(8.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) { VText(clockText(post.s("created_at")), 10) }
    }
}

/** کادر کپشن زیر عکس: مدیر می‌نویسد، بقیه فقط می‌خوانند */
@Composable
private fun CaptionBox(saved: String, editable: Boolean, key: Int, onSave: suspend (String) -> Boolean) {
    if (!editable && saved.isBlank()) return
    if (!editable) {
        VText(saved, 14, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
        return
    }

    val scope = rememberCoroutineScope()
    var text by remember(key) { mutableStateOf(saved) }
    var saving by remember(key) { mutableStateOf(false) }
    val dirty = text.trim() != saved.trim()

    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(1000) },
            cursorBrush = SolidColor(AccentSoft),
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                textDirection = TextDirection.ContentOrRtl,
                textAlign = TextAlign.Start,
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = YekanFontFamily
            ),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .background(Color.Black.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (text.isEmpty()) VText("کپشن بنویس…", 13, color = Muted)
                    inner()
                }
            }
        )
        if (dirty) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VText(
                    if (saving) "در حال ذخیره…" else "ثبت کپشن", 13, bold = true, color = AccentSoft,
                    modifier = Modifier.clickable(enabled = !saving) {
                        saving = true
                        scope.launch {
                            onSave(text.trim())
                            saving = false
                        }
                    }.padding(vertical = 4.dp)
                )
                VText("لغو", 13, color = Muted, modifier = Modifier.clickable { text = saved }.padding(vertical = 4.dp))
            }
        }
    }
}
