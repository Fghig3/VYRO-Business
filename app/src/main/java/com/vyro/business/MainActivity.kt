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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(applicationContext)
        pendingSlug = slugFrom(intent?.data)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Background,
                    surface = SurfaceDark,
                    primary = Accent,
                    onPrimary = Color.White,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BusinessRoot(pendingSlug = pendingSlug, onSlugConsumed = { pendingSlug = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        slugFrom(intent.data)?.let { pendingSlug = it }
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
private fun BusinessRoot(pendingSlug: String?, onSlugConsumed: () -> Unit) {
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
            }
        }
    }
}
