package com.alaqel.station.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alaqel.station.security.AppLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun LockScreen(lock: AppLock, onUnlocked: () -> Unit, trialDaysLeft: Int? = null) {
    val ar = remember { Locale.getDefault().language == "ar" }
    val setupMode = remember { !lock.isConfigured }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var remainingMs by remember { mutableLongStateOf(lock.lockRemainingMs()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(remainingMs > 0L) {
        while (lock.lockRemainingMs() > 0L) {
            remainingMs = lock.lockRemainingMs()
            delay(1000)
        }
        remainingMs = 0L
    }

    fun submit() {
        if (busy || remainingMs > 0L) return
        if (setupMode) {
            when {
                password.length < AppLock.MIN_LENGTH ->
                    error = if (ar) "كلمة المرور يجب ألا تقل عن 8 أحرف" else "Password must be at least 8 characters"
                password != confirm ->
                    error = if (ar) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                else -> {
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.Default) { lock.setPassword(password) }
                        busy = false
                        onUnlocked()
                    }
                }
            }
        } else {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.Default) { lock.verify(password) }
                busy = false
                if (ok) {
                    lock.recordSuccess()
                    onUnlocked()
                } else {
                    lock.recordFailure()
                    remainingMs = lock.lockRemainingMs()
                    password = ""
                    error = if (ar) "كلمة المرور غير صحيحة" else "Incorrect password"
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (ar) "محطة العاقل" else "Al-Aqel Power",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        setupMode && ar -> "أنشئ كلمة مرور لحماية التطبيق"
                        setupMode -> "Create a password to protect the app"
                        ar -> "أدخل كلمة المرور للمتابعة"
                        else -> "Enter your password to continue"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text(if (ar) "كلمة المرور" else "Password") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (setupMode) ImeAction.Next else ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("lock_password")
                )
                if (setupMode) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; error = null },
                        label = { Text(if (ar) "تأكيد كلمة المرور" else "Confirm password") },
                        singleLine = true,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth().testTag("lock_confirm")
                    )
                }

                val shownError = when {
                    remainingMs > 0L -> {
                        val secs = (remainingMs / 1000L).toInt() + 1
                        if (ar) "محاولات كثيرة. انتظر $secs ثانية" else "Too many attempts. Wait $secs s"
                    }
                    else -> error
                }
                if (shownError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(shownError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                if (trialDaysLeft != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (ar) "نسخة تجريبية — متبقي $trialDaysLeft يوم" else "Trial version — $trialDaysLeft days left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { submit() },
                    enabled = !busy && remainingMs == 0L && password.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("lock_submit")
                ) {
                    Text(
                        when {
                            setupMode && ar -> "حفظ ودخول"
                            setupMode -> "Save & enter"
                            ar -> "دخول"
                            else -> "Unlock"
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun TrialExpiredScreen() {
    val ar = remember { Locale.getDefault().language == "ar" }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (ar) "انتهت صلاحية النسخة التجريبية" else "Trial period has ended",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (ar) "تواصل مع المطوّر للحصول على النسخة الكاملة." else "Please contact the developer to get the full version.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
