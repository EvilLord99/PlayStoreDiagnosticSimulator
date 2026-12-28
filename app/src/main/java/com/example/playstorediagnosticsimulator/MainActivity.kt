package com.example.playstorediagnosticsimulator

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PACKAGE_NAME = "com.android.vending"

// Configure only with a trusted reference fingerprint.
private const val EXPECTED_PLAY_STORE_SHA256 = ""

private val Bg = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Accent = Color(0xFF9AA8FF)
private val Good = Color(0xFF55D6A2)
private val Warn = Color(0xFFFFC36A)
private val Muted = Color(0xFF9AA8C2)

data class PackageStatus(
    val installed: Boolean,
    val enabled: Boolean?,
    val versionName: String?,
    val versionCode: Long?,
    val label: String?,
    val message: String
)

data class SignatureStatus(
    val fingerprint: String?,
    val result: Boolean?,
    val message: String
)

data class MarketIntentStatus(
    val resolved: Boolean,
    val handlerPackage: String?,
    val handlerLabel: String?,
    val message: String
)

data class DiagnosticSnapshot(
    val pkg: PackageStatus,
    val signature: SignatureStatus,
    val marketIntent: MarketIntentStatus,
    val timestamp: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            DiagnosticApp()
        }
    }
}

private fun currentTimestamp(): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
}

@Suppress("DEPRECATION")
private fun getPackageInfoForInspection(pm: PackageManager): PackageInfo {
    return if (Build.VERSION.SDK_INT >= 33) {
        pm.getPackageInfo(
            PACKAGE_NAME,
            PackageManager.PackageInfoFlags.of(
                PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
    } else {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        pm.getPackageInfo(PACKAGE_NAME, flags)
    }
}

@Suppress("DEPRECATION")
private fun extractVersionCode(info: PackageInfo): Long {
    return if (Build.VERSION.SDK_INT >= 28) {
        info.longVersionCode
    } else {
        info.versionCode.toLong()
    }
}

@Suppress("DEPRECATION")
private fun inspectSignatureFromInfo(info: PackageInfo): SignatureStatus {
    return try {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= 28) {
            val signingInfo = info.signingInfo
                ?: return SignatureStatus(null, null, "Signing information unavailable.")
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            info.signatures ?: emptyArray()
        }

        if (signatures.isEmpty()) {
            return SignatureStatus(null, null, "No signing certificate found.")
        }

        val fingerprints = signatures.map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString(":") { "%02X".format(it) }
        }

        val actualFingerprint = fingerprints.joinToString("\n")

        if (EXPECTED_PLAY_STORE_SHA256.isBlank()) {
            SignatureStatus(
                fingerprint = actualFingerprint,
                result = null,
                message = "Reference fingerprint not configured."
            )
        } else {
            val expected = EXPECTED_PLAY_STORE_SHA256
                .replace(":", "")
                .replace(" ", "")
                .uppercase()

            val matches = fingerprints.any {
                it.replace(":", "").uppercase() == expected
            }

            SignatureStatus(
                fingerprint = actualFingerprint,
                result = matches,
                message = if (matches) {
                    "Certificate matches trusted reference."
                } else {
                    "Certificate does not match trusted reference."
                }
            )
        }
    } catch (e: Exception) {
        SignatureStatus(
            null,
            null,
            "Verification error: ${e.javaClass.simpleName}"
        )
    }
}

@Suppress("DEPRECATION")
private fun inspectMarketIntent(pm: PackageManager): MarketIntentStatus {
    return try {
        val testIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=com.example.test")
        )
        val resolveInfo = if (Build.VERSION.SDK_INT >= 33) {
            pm.resolveActivity(testIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.resolveActivity(testIntent, 0)
        }

        if (resolveInfo?.activityInfo == null) {
            MarketIntentStatus(
                resolved = false,
                handlerPackage = null,
                handlerLabel = null,
                message = "No handler found for market://details"
            )
        } else {
            val pkg = resolveInfo.activityInfo.packageName
            val label = resolveInfo.loadLabel(pm).toString()
            MarketIntentStatus(
                resolved = true,
                handlerPackage = pkg,
                handlerLabel = label,
                message = "Handled by $label ($pkg)"
            )
        }
    } catch (e: Exception) {
        MarketIntentStatus(
            resolved = false,
            handlerPackage = null,
            handlerLabel = null,
            message = "Intent check error: ${e.javaClass.simpleName}"
        )
    }
}

private fun runDiagnostics(context: Context): DiagnosticSnapshot {
    val pm = context.packageManager
    val marketIntent = inspectMarketIntent(pm)
    val now = currentTimestamp()

    return try {
        val info = getPackageInfoForInspection(pm)
        val setting = pm.getApplicationEnabledSetting(PACKAGE_NAME)
        val enabled =
            setting != PackageManager.COMPONENT_ENABLED_STATE_DISABLED &&
            setting != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER &&
            setting != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED

        val label = info.applicationInfo?.let {
            pm.getApplicationLabel(it).toString()
        } ?: "Unknown"

        val pkgStatus = PackageStatus(
            installed = true,
            enabled = enabled,
            versionName = info.versionName ?: "Unknown",
            versionCode = extractVersionCode(info),
            label = label,
            message = "Package is visible to this app."
        )

        DiagnosticSnapshot(
            pkg = pkgStatus,
            signature = inspectSignatureFromInfo(info),
            marketIntent = marketIntent,
            timestamp = now
        )
    } catch (_: PackageManager.NameNotFoundException) {
        DiagnosticSnapshot(
            pkg = PackageStatus(
                installed = false,
                enabled = null,
                versionName = null,
                versionCode = null,
                label = null,
                message = "Package not found or not visible to this app."
            ),
            signature = SignatureStatus(null, null, "Package not found."),
            marketIntent = marketIntent,
            timestamp = now
        )
    } catch (e: Exception) {
        DiagnosticSnapshot(
            pkg = PackageStatus(
                installed = false,
                enabled = null,
                versionName = null,
                versionCode = null,
                label = null,
                message = "Inspection error: ${e.javaClass.simpleName}"
            ),
            signature = SignatureStatus(
                null,
                null,
                "Verification error: ${e.javaClass.simpleName}"
            ),
            marketIntent = marketIntent,
            timestamp = now
        )
    }
}

@Composable
fun DiagnosticApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var snapshot by remember { mutableStateOf(runDiagnostics(context)) }
    var demo by remember { mutableStateOf<Boolean?>(null) }
    var copiedFingerprint by remember { mutableStateOf(false) }

    val actual = snapshot.pkg
    val signature = snapshot.signature
    val marketIntent = snapshot.marketIntent

    val shownFound = demo ?: actual.installed
    val currentFingerprint = signature.fingerprint

    val report = """
        Play Store Diagnostic Simulator (v${BuildConfig.VERSION_NAME})

        Package: $PACKAGE_NAME

        Actual package visible: ${actual.installed}
        Actual enabled: ${actual.enabled ?: "Unknown"}
        Actual version name: ${actual.versionName ?: "Unknown"}
        Actual version code: ${actual.versionCode ?: "Unknown"}
        Actual app label: ${actual.label ?: "Unknown"}

        market:// handler: ${marketIntent.message}

        Signature verification: ${signature.message}
        SHA-256 fingerprint:
        ${signature.fingerprint ?: "Unavailable"}

        Demo mode: ${demo != null}
        Simulated result: ${demo?.let { if (it) "Found" else "Missing" } ?: "Not active"}

        Last run: ${snapshot.timestamp}

        Device: ${Build.MANUFACTURER} ${Build.MODEL}
        Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})

        Note: Package visibility and certificate comparison do not establish
        Play Integrity, licensing, or Google services functionality.
    """.trimIndent()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            secondary = Good,
            background = Bg,
            surface = Panel
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Bg
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = Panel
                    ) {
                        Icon(
                            Icons.Default.BugReport,
                            null,
                            tint = Accent,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(28.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            "Play Store Diagnostics",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            "Package compatibility checker",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF203B3A)
                    ) {
                        Text(
                            "v${BuildConfig.VERSION_NAME}",
                            color = Good,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 11.sp
                        )
                    }
                }

                // Package status
                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Android, null, tint = Accent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Package status",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.weight(1f))
                            Pill(if (shownFound) "FOUND" else "NOT FOUND", shownFound)
                        }

                        Text(PACKAGE_NAME, color = Muted, fontSize = 13.sp)

                        Text(
                            if (demo != null) {
                                "Demo result only — actual package state is unchanged."
                            } else {
                                actual.message
                            },
                            color = if (demo != null) Warn else Muted,
                            fontSize = 13.sp
                        )

                        HorizontalDivider(color = Color(0xFF29344D))

                        Info(
                            "Installed / visible",
                            if (demo != null) {
                                "Simulated: ${if (demo == true) "Yes" else "No"}"
                            } else if (actual.installed) {
                                "Yes"
                            } else {
                                "No"
                            }
                        )

                        Info(
                            "Enabled",
                            if (demo != null) "Not changed"
                            else actual.enabled?.let { if (it) "Yes" else "No" } ?: "Unknown"
                        )

                        Info(
                            "Version name",
                            if (demo != null) "Demo mode" else actual.versionName ?: "—"
                        )

                        Info(
                            "Version code",
                            if (demo != null) "Demo mode" else actual.versionCode?.toString() ?: "—"
                        )

                        Info(
                            "App label",
                            if (demo != null) "Demo mode" else actual.label ?: "—"
                        )

                        Info("Last checked", snapshot.timestamp)

                        Button(
                            onClick = {
                                snapshot = runDiagnostics(context)
                                demo = null
                                copiedFingerprint = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(7.dp))
                            Text("Refresh actual package status")
                        }
                    }
                }

                // Diagnostics
                Text(
                    "Diagnostics",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Diagnostic(
                            "Package visibility",
                            if (actual.installed) "Package detected" else "Not detected",
                            actual.installed
                        )

                        Diagnostic(
                            "Package query",
                            "Declared for $PACKAGE_NAME & market://",
                            true
                        )

                        Diagnostic(
                            "market:// intent handler",
                            marketIntent.message,
                            marketIntent.resolved
                        )

                        Diagnostic(
                            "Signature verification",
                            signature.message,
                            signature.result
                        )

                        if (currentFingerprint != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "SHA-256 fingerprint",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(currentFingerprint))
                                            copiedFingerprint = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            if (copiedFingerprint) Icons.Default.Check else Icons.Default.ContentCopy,
                                            null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (copiedFingerprint) "Copied" else "Copy",
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Surface(
                                    color = Bg,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        currentFingerprint,
                                        color = Muted,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        Diagnostic("Play Integrity", "Not tested", null)
                        Diagnostic("Google services", "Not tested", null)

                        OutlinedButton(
                            onClick = {
                                snapshot = runDiagnostics(context)
                                copiedFingerprint = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Icon(Icons.Default.Security, null)
                            Spacer(Modifier.width(7.dp))
                            Text("Run diagnostics")
                        }
                    }
                }

                // Demo scenarios
                Text(
                    "Demo scenarios",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Preview different outcomes. These buttons only change this screen.",
                            color = Muted,
                            fontSize = 13.sp
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { demo = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Simulate found")
                            }
                            OutlinedButton(
                                onClick = { demo = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Simulate missing")
                            }
                        }
                    }
                }

                // Device info
                Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, tint = Accent, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Device information",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Info("Manufacturer", Build.MANUFACTURER)
                        Info("Model", Build.MODEL)
                        Info("Android version", Build.VERSION.RELEASE)
                        Info("SDK level", Build.VERSION.SDK_INT.toString())
                    }
                }

                // Share report
                Button(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Play Store diagnostic report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(send, "Share diagnostic report"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(Icons.Default.Share, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Share diagnostic report")
                }

                Text(
                    "Package visibility does not prove an app is genuine or that Google Play services work.",
                    color = Muted,
                    fontSize = 11.sp
                )

                Text(
                    "Made for Android diagnostics",
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, good: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (good) Color(0xFF173C35) else Color(0xFF493326)
    ) {
        Text(
            text,
            color = if (good) Good else Warn,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun Info(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Muted, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Diagnostic(title: String, detail: String, passed: Boolean?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            when (passed) {
                true -> Icons.Default.CheckCircle
                false -> Icons.Default.Warning
                null -> Icons.Default.Info
            },
            null,
            tint = when (passed) {
                true -> Good
                false -> Warn
                null -> Muted
            },
            modifier = Modifier.size(20.dp)
        )

        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = Muted, fontSize = 11.sp)
        }

        Text(
            when (passed) {
                true -> "PASS"
                false -> "FAIL"
                null -> "N/A"
            },
            color = when (passed) {
                true -> Good
                false -> Warn
                null -> Muted
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
