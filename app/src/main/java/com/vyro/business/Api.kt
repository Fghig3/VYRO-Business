package com.vyro.business

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(message: String, val code: Int = 0) : Exception(message)

// ───────────── نشست کاربر (همان حساب VYRO) ─────────────
object Session {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences("vyro_business_session", Context.MODE_PRIVATE)
    }

    var token: String?
        get() = prefs.getString("token", null)
        set(v) {
            prefs.edit().apply { if (v == null) remove("token") else putString("token", v) }.apply()
        }

    var userId: Int
        get() = prefs.getInt("user_id", 0)
        set(v) { prefs.edit().putInt("user_id", v).apply() }

    var displayName: String
        get() = prefs.getString("display_name", "") ?: ""
        set(v) { prefs.edit().putString("display_name", v).apply() }

    var expiresAt: Long
        get() = prefs.getLong("expires_at", 0L)
        set(v) { prefs.edit().putLong("expires_at", v).apply() }

    fun isLoggedIn(): Boolean = !token.isNullOrBlank() && expiresAt > System.currentTimeMillis()

    fun clear() {
        prefs.edit().clear().apply()
    }
}

// ───────────── کمکی JSON ─────────────
fun JSONObject.s(key: String): String = if (isNull(key)) "" else optString(key, "")
fun JSONObject.sOrNull(key: String): String? = if (isNull(key)) null else optString(key, "").ifBlank { null }
fun JSONObject.i(key: String): Int = if (isNull(key)) 0 else optInt(key, 0)
fun JSONObject.l(key: String): Long = if (isNull(key)) 0L else optLong(key, 0L)
fun JSONObject.lOrNull(key: String): Long? = if (isNull(key)) null else optLong(key, 0L)
fun JSONObject.b(key: String): Boolean = if (isNull(key)) false else optBoolean(key, false)
fun JSONObject.objOrEmpty(key: String): JSONObject = optJSONObject(key) ?: JSONObject()
fun JSONObject.list(key: String): List<JSONObject> {
    val arr: JSONArray = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<JSONObject>(arr.length())
    for (n in 0 until arr.length()) arr.optJSONObject(n)?.let { out.add(it) }
    return out
}
fun JSONObject.strings(key: String): List<String> {
    val arr: JSONArray = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<String>(arr.length())
    for (n in 0 until arr.length()) {
        val v = arr.optString(n, "")
        if (v.isNotBlank()) out.add(v)
    }
    return out
}

// ───────────── ارتباط با سرور VYRO ─────────────
object Api {
    private const val SERVER = "https://5.144.133.108/"
    const val BASE_URL = SERVER + "vyro-api/"

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var onUnauthorized: (() -> Unit)? = null

    fun absoluteUrl(relative: String?): String? {
        if (relative.isNullOrBlank()) return null
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return BASE_URL + relative.trimStart('/')
    }

    /** لینک عمومی اشتراک‌گذاری کانال */
    fun channelLink(slug: String): String = "@" + slug

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    fun query(vararg pairs: Pair<String, Any?>): String {
        val parts = pairs.filter { it.second != null && it.second.toString().isNotEmpty() }
            .map { enc(it.first) + "=" + enc(it.second.toString()) }
        return if (parts.isEmpty()) "" else parts.joinToString("&", prefix = "?")
    }

    private fun readBody(connection: HttpURLConnection): Pair<Int, JSONObject?> {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        val json = try {
            JSONObject(text)
        } catch (e: Exception) {
            null
        }
        return code to json
    }

    private fun finish(code: Int, json: JSONObject?, auth: Boolean): JSONObject {
        if (code == 401 && auth) {
            mainHandler.post { onUnauthorized?.invoke() }
            throw ApiException("نشست منقضی شده؛ دوباره وارد شو.", 401)
        }
        if (json == null) throw ApiException("پاسخ سرور نامعتبر بود (کد $code).", code)
        if (code !in 200..299 || !json.optBoolean("success", false)) {
            throw ApiException(json.s("message").ifBlank { "خطای ناشناخته (کد $code)." }, code)
        }
        return json
    }

    private fun <T> guarded(block: () -> T): T {
        try {
            return block()
        } catch (e: ApiException) {
            throw e
        } catch (e: java.net.UnknownHostException) {
            throw ApiException("اینترنت وصل نیست یا سرور پیدا نشد.")
        } catch (e: java.net.SocketTimeoutException) {
            throw ApiException("سرور جواب نداد؛ دوباره تلاش کن.")
        } catch (e: javax.net.ssl.SSLException) {
            throw ApiException("اتصال امن به سرور برقرار نشد.")
        } catch (e: java.io.IOException) {
            throw ApiException("خطا در ارتباط با سرور.")
        }
    }

    private fun call(path: String, method: String, body: JSONObject?, auth: Boolean): JSONObject = guarded {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.setRequestProperty("Accept", "application/json")
            if (auth) Session.token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val (code, json) = readBody(connection)
            finish(code, json, auth)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) { call(path, "GET", null, true) }

    suspend fun post(path: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) { call(path, "POST", body, true) }

    fun download(url: String): ByteArray? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            if (connection.responseCode !in 200..299) null else connection.inputStream.use { it.readBytes() }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    // ───── ورود و ثبت‌نام (سرور فعلی VYRO) ─────
    suspend fun login(phone: String, password: String) = withContext(Dispatchers.IO) {
        val res = call("login.php", "POST", JSONObject().put("phone", phone).put("password", password), false)
        val data = res.objOrEmpty("data")
        Session.token = data.s("token")
        val user = data.objOrEmpty("user")
        Session.userId = user.i("id")
        Session.displayName = user.s("display_name")
        // توکن ۳۰ روزه است؛ کمی زودتر منقضی حساب می‌کنیم
        Session.expiresAt = System.currentTimeMillis() + 29L * 24 * 60 * 60 * 1000
    }

    suspend fun register(name: String, phone: String, password: String) = withContext(Dispatchers.IO) {
        call(
            "register.php", "POST",
            JSONObject().put("display_name", name).put("phone", phone).put("password", password),
            false
        )
    }

    // ───── کانال‌ها ─────
    suspend fun myChannels() = get("biz_channels.php" + query("action" to "mine"))

    suspend fun searchChannels(q: String) = get("biz_channels.php" + query("action" to "search", "q" to q))

    suspend fun channelDetail(id: Int, slug: String? = null) =
        get("biz_channels.php" + query("action" to "detail", "id" to (if (id > 0) id else null), "slug" to slug))

    suspend fun checkSlug(slug: String, exceptId: Int) =
        get("biz_channels.php" + query("action" to "check_slug", "slug" to slug, "except_id" to (if (exceptId > 0) exceptId else null)))

    suspend fun channelAction(body: JSONObject) = post("biz_channels.php", body)

    // ───── پست‌ها ─────
    suspend fun posts(channelId: Int, beforeId: Int = 0, afterId: Int = 0) =
        get(
            "biz_posts.php" + query(
                "channel_id" to channelId,
                "before_id" to (if (beforeId > 0) beforeId else null),
                "after_id" to (if (afterId > 0) afterId else null),
                "limit" to 30
            )
        )

    suspend fun postAction(body: JSONObject) = post("biz_posts.php", body)

    // ───── محصولات ─────
    suspend fun product(id: Int) = get("biz_products.php" + query("action" to "detail", "id" to id))

    suspend fun products(channelId: Int) =
        get("biz_products.php" + query("action" to "list", "channel_id" to channelId))

    suspend fun productAction(body: JSONObject) = post("biz_products.php", body)

    // ───── سفارش‌ها (v4) ─────
    /** لینک هر سفارش؛ داخل VYRO Chat برای خریدار و فروشنده باز می‌شود */
    fun orderLink(code: String): String = "vyro://order/$code"

    suspend fun sellerOrders(channelId: Int = 0, status: String = "", offset: Int = 0, limit: Int = 30) =
        get(
            "biz_orders.php" + query(
                "action" to "seller",
                "channel_id" to (if (channelId > 0) channelId else null),
                "status" to status,
                "offset" to (if (offset > 0) offset else null),
                "limit" to limit
            )
        )

    suspend fun order(code: String) = get("biz_orders.php" + query("action" to "get", "code" to code))

    suspend fun setOrderStatus(code: String, status: String) =
        post("biz_orders.php", JSONObject().put("action", "status").put("code", code).put("status", status))

    suspend fun setSellerNote(code: String, note: String) =
        post("biz_orders.php", JSONObject().put("action", "seller_note").put("code", code).put("note", note))

    /**
     * پیام خودکار به مشتری داخل VYRO Chat (همان حساب و همان سرور).
     * endpointهای گفتگو همیشه success برنمی‌گردانند؛ برای همین سخت‌گیری نمی‌کنیم.
     */
    suspend fun messageUser(userId: Int, text: String) = withContext(Dispatchers.IO) {
        val chat = lenientPost("create_chat.php", JSONObject().put("type", "private").put("target_user_id", userId))
        val chatId = chat.optInt("chat_id", chat.optJSONObject("data")?.optInt("chat_id") ?: 0)
        if (chatId <= 0) throw ApiException("گفتگو با مشتری ساخته نشد.")
        lenientPost("send_message.php", JSONObject().put("chat_id", chatId).put("content", text))
        chatId
    }

    private fun lenientPost(path: String, body: JSONObject): JSONObject = guarded {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.setRequestProperty("Accept", "application/json")
            Session.token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val (code, json) = readBody(connection)
            if (code == 401) {
                mainHandler.post { onUnauthorized?.invoke() }
                throw ApiException("نشست منقضی شده؛ دوباره وارد شو.", 401)
            }
            if (json == null) throw ApiException("پاسخ سرور نامعتبر بود (کد $code).", code)
            if (code !in 200..299 || !json.optBoolean("success", true)) {
                throw ApiException(json.s("message").ifBlank { "خطای ناشناخته (کد $code)." }, code)
            }
            json
        } finally {
            connection.disconnect()
        }
    }

    // ───── آپلود تصویر ─────
    suspend fun uploadImage(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        guarded { uploadMultipart(bytes, "----VyroBiz" + System.currentTimeMillis()) }
    }

    private fun uploadMultipart(bytes: ByteArray, boundary: String): String {
        val connection = URL(BASE_URL + "biz_upload.php").openConnection() as HttpURLConnection
        try {
            val head = ("--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"file\"; filename=\"image.jpg\"\r\n" +
                "Content-Type: image/jpeg\r\n\r\n").toByteArray(Charsets.UTF_8)
            val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            Session.token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            connection.setFixedLengthStreamingMode((head.size + bytes.size + tail.size).toLong())

            DataOutputStream(connection.outputStream).use {
                it.write(head)
                it.write(bytes)
                it.write(tail)
                it.flush()
            }
            val (code, json) = readBody(connection)
            val res = finish(code, json, true)
            return res.s("url")
        } finally {
            connection.disconnect()
        }
    }
}

// ───────────── آماده‌سازی تصویر انتخاب‌شده (چرخش EXIF، کوچک‌کردن، JPEG) ─────────────
object ImagePrep {
    private fun readAll(resolver: ContentResolver, uri: Uri): ByteArray? =
        try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }

    private fun rotation(bytes: ByteArray): Int = try {
        val exif = ExifInterface(bytes.inputStream())
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (e: Exception) {
        0
    }

    fun decode(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) sample *= 2
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null

        val deg = rotation(bytes)
        val scale = maxSide.toFloat() / maxOf(raw.width, raw.height)
        val m = Matrix()
        if (deg != 0) m.postRotate(deg.toFloat())
        if (scale < 1f) m.postScale(scale, scale)
        return if (deg == 0 && scale >= 1f) raw
        else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }

    /** برای نمایش در فرم (کوچک) */
    fun thumb(resolver: ContentResolver, uri: Uri): Bitmap? =
        readAll(resolver, uri)?.let { decode(it, 360) }

    /** برای آپلود: حداکثر ۱۶۰۰ پیکسل، JPEG با کیفیت ۸۵ */
    fun forUpload(resolver: ContentResolver, uri: Uri): ByteArray? {
        val bytes = readAll(resolver, uri) ?: return null
        val bmp = decode(bytes, 1600) ?: return null
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }
}
