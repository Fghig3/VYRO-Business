package com.vyro.business

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import org.json.JSONObject

sealed class Screen {
    object Home : Screen()
    object CreateChannel : Screen()
    data class EditChannel(val channel: JSONObject) : Screen()
    data class Channel(val id: Int, val slug: String? = null) : Screen()
    data class ChannelInfo(val id: Int) : Screen()
    data class Product(val id: Int) : Screen()
    data class ProductForm(val channelId: Int, val category: String, val editing: JSONObject?) : Screen()
    data class Orders(val channelId: Int = 0, val channelName: String? = null) : Screen()
    data class OrderDetail(val code: String) : Screen()
}

class Nav(val stack: SnapshotStateList<Screen>) {
    val top: Screen get() = stack.last()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replaceTop(s: Screen) { stack[stack.lastIndex] = s }
    fun resetToHome() { stack.clear(); stack.add(Screen.Home) }
}

class MainActivity : ComponentActivity() {
    private var pendingSlug by mutableStateOf<String?>(null)
    private var pendingOrder by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(applicationContext)
        AppTheme.init(applicationContext)
        pendingOrder = orderFrom(intent?.data)
        pendingSlug = if (pendingOrder == null) slugFrom(intent?.data) else null

        setContent {
            MaterialTheme(
                colorScheme = if (AppTheme.light) lightColorScheme(
                    background = Background,
                    surface = SurfaceDark,
                    primary = Accent,
                    onPrimary = Color.White,
                    onBackground = TextMain,
                    onSurface = TextMain
                ) else darkColorScheme(
                    background = Background,
                    surface = SurfaceDark,
                    primary = Accent,
                    onPrimary = Color.White,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                // رنگ نوار وضعیت و نوار دکمه‌ها با تم عوض می‌شود
                val view = LocalView.current
                SideEffect {
                    val w = (view.context as ComponentActivity).window
                    w.statusBarColor = ScreenTop.toArgb()
                    w.navigationBarColor = Background.toArgb()
                    val ctl = WindowCompat.getInsetsController(w, view)
                    ctl.isAppearanceLightStatusBars = AppTheme.light
                    ctl.isAppearanceLightNavigationBars = AppTheme.light
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BusinessRoot(
                        pendingSlug = pendingSlug,
                        onSlugConsumed = { pendingSlug = null },
                        pendingOrder = pendingOrder,
                        onOrderConsumed = { pendingOrder = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val order = orderFrom(intent.data)
        if (order != null) pendingOrder = order else slugFrom(intent.data)?.let { pendingSlug = it }
    }

    /** vyrobiz://order/CODE → صفحه‌ی همان سفارش */
    private fun orderFrom(uri: Uri?): String? {
        if (uri == null || uri.scheme != "vyrobiz" || uri.host != "order") return null
        val code = uri.pathSegments.firstOrNull()?.trim()?.uppercase() ?: return null
        return if (Regex("^[A-Z0-9]{6,12}$").matches(code)) code else null
    }

    private fun slugFrom(uri: Uri?): String? {
        if (uri == null) return null
        val raw = when {
            uri.scheme == "vyrobiz" -> uri.pathSegments.firstOrNull()
            else -> uri.getQueryParameter("u")
        }
        val slug = raw?.trim()?.trimStart('@')?.lowercase()
        return if (!slug.isNullOrBlank()) slug else null
    }
}

@Composable
private fun BusinessRoot(
    pendingSlug: String?,
    onSlugConsumed: () -> Unit,
    pendingOrder: String?,
    onOrderConsumed: () -> Unit
) {
    var loggedIn by remember { mutableStateOf(Session.isLoggedIn()) }
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val nav = remember { Nav(stack) }

    DisposableEffect(Unit) {
        Api.onUnauthorized = {
            Session.clear()
            loggedIn = false
            nav.resetToHome()
        }
        onDispose { Api.onUnauthorized = null }
    }

    // لینک کانال (بعد از ورود) مستقیم کانال را باز می‌کند
    LaunchedEffect(loggedIn, pendingSlug) {
        if (loggedIn && pendingSlug != null) {
            nav.push(Screen.Channel(0, pendingSlug))
            onSlugConsumed()
        }
    }

    // لینک سفارش (از VYRO Chat) مستقیم جزئیات سفارش را باز می‌کند
    LaunchedEffect(loggedIn, pendingOrder) {
        if (loggedIn && pendingOrder != null) {
            nav.push(Screen.OrderDetail(pendingOrder))
            onOrderConsumed()
        }
    }

    BackHandler(enabled = loggedIn && stack.size > 1) { nav.pop() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (!loggedIn) {
            AuthScreen(onDone = {
                loggedIn = true
                nav.resetToHome()
            })
        } else {
            when (val s = nav.top) {
                is Screen.Home -> HomeScreen(nav = nav, onLogout = {
                    Session.clear()
                    loggedIn = false
                    nav.resetToHome()
                })
                is Screen.CreateChannel -> ChannelFormScreen(nav = nav, editing = null)
                is Screen.EditChannel -> ChannelFormScreen(nav = nav, editing = s.channel)
                is Screen.Channel -> ChannelScreen(nav = nav, channelId = s.id, slug = s.slug)
                is Screen.ChannelInfo -> ChannelInfoScreen(nav = nav, channelId = s.id)
                is Screen.Product -> ProductScreen(nav = nav, productId = s.id)
                is Screen.ProductForm -> ProductFormScreen(
                    nav = nav,
                    channelId = s.channelId,
                    categoryKey = s.category,
                    editing = s.editing
                )
                is Screen.Orders -> OrdersScreen(nav = nav, channelId = s.channelId, channelName = s.channelName)
                is Screen.OrderDetail -> OrderDetailScreen(nav = nav, code = s.code)
            }
        }
    }
}
