package com.gozcuyol.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gozcuyol.app.BuildConfig
import com.gozcuyol.app.data.local.DrivingPreferencesStore
import com.gozcuyol.app.data.local.EmergencyContactStore
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitCard
import com.gozcuyol.app.ui.theme.GozcuYolTheme
import com.gozcuyol.app.ui.theme.SafeGreen
import com.gozcuyol.app.ui.theme.TextPrimary
import com.gozcuyol.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    flavorLabel: String = BuildConfig.FLAVOR_LABEL,
    directSmsEnabled: Boolean = BuildConfig.ENABLE_DIRECT_SMS
) {
    val context = LocalContext.current
    val store = remember { EmergencyContactStore(context) }
    val prefsStore = remember { DrivingPreferencesStore(context) }
    val savedContact by store.contact.collectAsStateWithLifecycle()
    val drivingPrefs by prefsStore.preferences.collectAsStateWithLifecycle()

    var nameInput by remember(savedContact.name) { mutableStateOf(savedContact.name) }
    var phoneInput by remember(savedContact.phone) { mutableStateOf(savedContact.phone) }
    var autoSosEnabled by remember(savedContact.autoSosEnabled) { mutableStateOf(savedContact.autoSosEnabled) }
    var savedBanner by remember { mutableStateOf(false) }

    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ayarlar & Acil Kişi (ICE)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CockpitCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Acil Durum Kişisi (Kaza SOS)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        savedBanner = false
                    },
                    label = { Text("Yakın Adı (ör. Anne / Kardeş)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        phoneInput = it
                        savedBanner = false
                    },
                    label = { Text("Telefon Numarası (ör. +90555...)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "15 sn sonra otomatik SOS gönder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Switch(
                        checked = autoSosEnabled,
                        onCheckedChange = {
                            autoSosEnabled = it
                            savedBanner = false
                        }
                    )
                }

                Button(
                    onClick = {
                        store.save(nameInput, phoneInput, autoSosEnabled)
                        savedBanner = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeGreen,
                        contentColor = AmoledBlack
                    )
                ) {
                    Text("Acil Kişiyi Kaydet", fontWeight = FontWeight.Bold)
                }

                if (savedBanner) {
                    Text(
                        text = "Acil kişi bilgileri yerel depoya kaydedildi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SafeGreen
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CockpitCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Performans, Gece & Kara Kutu (Faz 3)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                PreferenceToggleRow(
                    title = "Adaptif FPS (10–24 FPS) & Termal Koruma",
                    subtitle = "Uyanıkken 10 FPS (düşük pilde 6 FPS) ile pil ve ısınmayı azaltır",
                    checked = drivingPrefs.adaptiveFpsEnabled,
                    onCheckedChange = { enabled -> prefsStore.update { it.copy(adaptiveFpsEnabled = enabled) } }
                )

                PreferenceToggleRow(
                    title = "Sürüş Modunda Otomatik Ekran Karartma",
                    subtitle = "Sürüş Modu'nda parlaklığı %10'a indirir, alarm anında anında açar",
                    checked = drivingPrefs.autoDimDrivingEnabled,
                    onCheckedChange = { enabled -> prefsStore.update { it.copy(autoDimDrivingEnabled = enabled) } }
                )

                PreferenceToggleRow(
                    title = "Gece Kırmızı Çerçeve Işığı (620 nm)",
                    subtitle = "Karanlık kabinde gece görüşünü bozmadan ön kamerayı destekler",
                    checked = drivingPrefs.nightRedGlowEnabled,
                    onCheckedChange = { enabled -> prefsStore.update { it.copy(nightRedGlowEnabled = enabled) } }
                )

                PreferenceToggleRow(
                    title = "Güneş Gözlüğü Fallback Modu",
                    subtitle = "Göz takibi yerine hassas baş düşmesi (14°) + esneme moduna geçer",
                    checked = drivingPrefs.sunglassesModeEnabled,
                    onCheckedChange = { enabled -> prefsStore.update { it.copy(sunglassesModeEnabled = enabled) } }
                )

                PreferenceToggleRow(
                    title = "Crash-Safe 30 sn Kara Kutu Tamponu",
                    subtitle = "1 Hz döngüsel kare (<1.5 MB); kaza anında JSON ile atomik kilitler",
                    checked = drivingPrefs.blackboxEnabled,
                    onCheckedChange = { enabled -> prefsStore.update { it.copy(blackboxEnabled = enabled) } }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CockpitCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Aktif Derleme Modu (Build Flavor)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Text(
                    text = flavorLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SafeGreen
                )
                Text(
                    text = if (directSmsEnabled) {
                        "Doğrudan internetsiz SMS (SmsManager) aktif — Yarışma/APK modu."
                    } else {
                        "Play Store uyumlu SOS modu (hazır SMS ekranı, SEND_SMS izni yok)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                if (directSmsEnabled && !hasSmsPermission) {
                    OutlinedButton(
                        onClick = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("İnternetsiz SMS İzni Ver (SEND_SMS)")
                    }
                } else if (directSmsEnabled) {
                    Text(
                        text = "SEND_SMS izni aktif ✓",
                        style = MaterialTheme.typography.labelMedium,
                        color = SafeGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsScreenPreview() {
    GozcuYolTheme {
        SettingsScreen(
            flavorLabel = "Yarışma / Offline SMS",
            directSmsEnabled = true
        )
    }
}
