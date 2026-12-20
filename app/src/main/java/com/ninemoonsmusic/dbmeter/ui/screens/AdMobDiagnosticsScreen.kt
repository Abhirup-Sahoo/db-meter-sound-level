package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.data.ads.AdDiagnosticCode
import com.ninemoonsmusic.dbmeter.data.ads.AdFormatDiagnostic
import com.ninemoonsmusic.dbmeter.data.ads.AdsManager
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.GlassTopBar
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelRed

/**
 * Developer-only AdMob & UMP diagnostic report.
 * Only accessible inside Debug builds (`BuildConfig.DEBUG == true`) so private account details
 * or internal diagnostic traces are never shown to ordinary release users.
 */
@Composable
fun AdMobDiagnosticsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!BuildConfig.DEBUG) {
        onNavigateBack()
        return
    }

    val context = LocalContext.current
    val snap by AdsManager.diagnostics.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = "AdMob Diagnostics (Dev)",
            onNavigateBack = onNavigateBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AppGlassTokens.HeroRadius,
                accentColor = ElectricCyan,
                backdrop = null
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "SDK & Consent Pipeline",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan
                    )
                    DiagRow("Build Type", snap.buildTypeLabel.uppercase())
                    DiagRow("Network Connected", snap.isNetworkConnected.toString())
                    DiagRow("Ads Enabled", snap.isAdsEnabled.toString())
                    DiagRow("Test Ad Mode", if (snap.isTestAdMode) "Active (Google Demo Units + Label)" else "Production IDs")
                    DiagRow("MobileAds SDK Ready", snap.isSdkInitialized.toString())
                    DiagRow("Adapters", snap.adapterStatusSummary)
                    DiagRow("UMP Consent Status", snap.consentStatusLabel)
                    DiagRow("Can Request Ads", snap.canRequestAds.toString())
                    DiagRow("Privacy Options Req", snap.privacyOptionsRequired.toString())
                    DiagRow("Registered Test Devices", snap.registeredTestDevicesCount.toString())
                    snap.adInspectorStatus?.let { DiagRow("Ad Inspector", it) }

                    Spacer(modifier = Modifier.height(6.dp))
                    GlassButton(
                        onClick = { AdsManager.openAdInspector(context) },
                        isPrimary = true,
                        accentColor = ElectricCyan,
                        cornerRadius = AppGlassTokens.ButtonRadius,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text(
                            text = "LAUNCH GOOGLE AD INSPECTOR",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                }
            }

            AdFormatDiagnosticCard(snap.bannerDiagnostic)
            AdFormatDiagnosticCard(snap.nativeDiagnostic)

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AppGlassTokens.CardRadius,
                accentColor = LevelOrange,
                backdrop = null
            ) {
                val acct = snap.accountEligibility
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Distribution & Ad Readiness",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LevelOrange
                    )
                    DiagRow("Distribution Channel", acct.distributionChannel)
                    DiagRow(
                        "Store Link Requirement",
                        if (acct.requiresSupportedStoreLink) "AdMob-supported store required" else "Verified"
                    )
                    DiagRow("Supported AdMob Stores", acct.supportedStores.joinToString(", "))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = acct.note,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AdFormatDiagnosticCard(diag: AdFormatDiagnostic) {
    val badgeColor = when (diag.diagnosticCode) {
        AdDiagnosticCode.READY -> LevelGreen
        AdDiagnosticCode.NO_FILL,
        AdDiagnosticCode.CONSENT_REQUIRED,
        AdDiagnosticCode.SDK_NOT_INITIALIZED -> LevelOrange
        else -> LevelRed
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppGlassTokens.CardRadius,
        backdrop = null
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = diag.formatName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${diag.diagnosticCode.name} — ${diag.diagnosticCode.label}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = badgeColor
            )
            DiagRow("Request Status", diag.requestStatus)
            DiagRow("Unit Type", if (diag.usingTestAdUnit) "Google Official Test Unit" else "Production Ad Unit")
            DiagRow("Configured Unit", diag.adUnitSummary)
            diag.loadAdErrorCode?.let { DiagRow("LoadAdError Code", it.toString()) }
            diag.errorDomain?.let { DiagRow("Error Domain", it) }
            diag.errorMessage?.let { DiagRow("Error Message", it) }
            diag.responseInfoSummary?.let { DiagRow("ResponseInfo", it) }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
