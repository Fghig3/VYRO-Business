package com.vyro.business

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(onDone: () -> Unit) {
    var registerMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (loading) return
        val cleanPhone = digitsOnly(phone, 13)
        if (registerMode && name.trim().length < 2) {
            error = "نام نمایشی را وارد کن (حداقل ۲ نویسه)."
            return
        }
        if (cleanPhone.length < 10) {
            error = "شماره موبایل را درست وارد کن."
            return
        }
        if (password.isEmpty()) {
            error = "رمز عبور را وارد کن."
            return
        }
        if (registerMode && password.length < 8) {
            error = "رمز عبور باید حداقل ۸ کاراکتر باشد."
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                if (registerMode) Api.register(name.trim(), cleanPhone, password)
                Api.login(cleanPhone, password)
                onDone()
            } catch (e: ApiException) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF101A13), Background)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.vyro_business_logo),
                contentDescription = "Vyro Business",
                modifier = Modifier.width(230.dp).aspectRatio(777f / 396f),
                contentScale = ContentScale.Fit
            )
            VText("Vyro Business", 24, bold = true)
            Spacer(Modifier.height(4.dp))
            VText("کانال کسب‌وکار خودت رو بساز", 13, color = Muted)
            Spacer(Modifier.height(24.dp))

            // انتخاب ورود / ثبت‌نام
            Row(
                modifier = Modifier.fillMaxWidth().vCard(16.dp).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModeTab("ورود با حساب VYRO", !registerMode, Modifier.weight(1f)) { registerMode = false; error = null }
                ModeTab("ثبت‌نام", registerMode, Modifier.weight(1f)) { registerMode = true; error = null }
            }
            Spacer(Modifier.height(16.dp))

            if (registerMode) {
                VField(name, { name = it; error = null }, "نام نمایشی")
                Spacer(Modifier.height(12.dp))
            }
            VField(
                value = phone,
                onValueChange = { phone = it; error = null },
                hint = "شماره موبایل",
                ltr = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            Spacer(Modifier.height(12.dp))
            VField(
                value = password,
                onValueChange = { password = it; error = null },
                hint = if (registerMode) "رمز عبور (حداقل ۸ کاراکتر)" else "رمز عبور",
                password = !showPass,
                ltr = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailing = {
                    VText(
                        if (showPass) "پنهان" else "نمایش", 12,
                        color = AccentSoft, bold = true,
                        modifier = Modifier.clickable { showPass = !showPass }.padding(6.dp)
                    )
                }
            )

            if (error != null) {
                Spacer(Modifier.height(12.dp))
                VText(error ?: "", 13, color = ErrorColor, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }

            Spacer(Modifier.height(22.dp))
            VButton(
                if (registerMode) "ساخت حساب و ورود" else "ورود",
                Modifier.fillMaxWidth(),
                loading = loading,
                onClick = { submit() }
            )

            Spacer(Modifier.height(16.dp))
            VText(
                if (registerMode) "حسابی که می‌سازی در VYRO Chat هم کار می‌کند."
                else "با همان شماره و رمز VYRO Chat وارد شو.",
                11, color = Muted, align = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ModeTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(42.dp)
            .background(if (selected) AccentDeep else Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        VText(text, 13, bold = selected, color = if (selected) Color.White else Muted)
    }
}
