package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.ninemoonsmusic.dbmeter.R
import com.ninemoonsmusic.dbmeter.data.ads.AdsManager
import com.ninemoonsmusic.dbmeter.data.ads.BannerAdState
import com.ninemoonsmusic.dbmeter.data.ads.NativeAdState
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber

/**
 * Liquid Glass AdMob Adaptive Banner slot for the History screen.
 *
 * - Strictly gates loading behind UMP consent (`canRequestAds`).
 * - Leaves zero empty/black placeholder space when unloaded or when no ad fill is available.
 * - Shows `"Test Ad"` label strictly in Debug test mode (`AdsManager.isTestAdMode()`).
 */
@Composable
fun HistoryBannerAdCard(modifier: Modifier = Modifier) {
    if (!AdsManager.isAdsEnabled()) return

    val canRequestAds by AdsManager.canRequestAds.collectAsStateWithLifecycle()
    if (!canRequestAds) return

    val bannerState by AdsManager.bannerState.collectAsStateWithLifecycle()
    if (bannerState is BannerAdState.Failed || bannerState is BannerAdState.Disabled) return

    val bannerWidthDp = (LocalConfiguration.current.screenWidthDp - 52).coerceIn(280, 600)
    val isLoaded = bannerState is BannerAdState.Loaded
    val isTestMode = AdsManager.isTestAdMode()

    DisposableEffect(Unit) {
        AdsManager.resumeBanner()
        onDispose {
            AdsManager.pauseBanner()
        }
    }

    val bannerHost = remember(bannerWidthDp) {
        movableContentOf {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        val adView = AdsManager.acquireBannerAdView(ctx, bannerWidthDp)
                        if (adView != null) {
                            (adView.parent as? ViewGroup)?.removeView(adView)
                            addView(
                                adView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    Gravity.CENTER_HORIZONTAL
                                )
                            )
                        }
                    }
                },
                onRelease = { container ->
                    container.removeAllViews()
                }
            )
        }
    }

    if (isLoaded) {
        GlassCard(
            modifier = modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(180)),
            cornerRadius = AppGlassTokens.CardRadius,
            backdrop = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AdAttributionHeader(
                    isTestMode = isTestMode,
                    subtitle = "Sponsored"
                )
                Spacer(modifier = Modifier.height(6.dp))
                bannerHost()
            }
        }
    } else {
        // Silent zero-height preloader host giving AdView natural adaptive height so AdMob never rejects 1dp constraint
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(0f)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                    )
                    layout(placeable.width, 0) {
                        placeable.place(0, 0)
                    }
                }
        ) {
            bannerHost()
        }
    }
}

/**
 * Liquid Glass AdMob Native Advanced slot for the Analytics screen.
 *
 * - Renders nothing (`0.dp`) unless consent allows ads and a [NativeAd] is actually loaded.
 * - Uses official [NativeAdView] + [MediaView] + Google-required `"Ad"` attribution.
 * - Displays `"Test Ad"` strictly when [AdsManager.isTestAdMode] is true (Debug builds).
 */
@Composable
fun AnalyticsNativeAdCard(modifier: Modifier = Modifier) {
    if (!AdsManager.isAdsEnabled()) return

    val context = LocalContext.current
    val canRequestAds by AdsManager.canRequestAds.collectAsStateWithLifecycle()
    val nativeState by AdsManager.nativeState.collectAsStateWithLifecycle()

    LaunchedEffect(canRequestAds) {
        if (canRequestAds) {
            AdsManager.loadNativeAdIfNeeded(context)
        }
    }

    if (!canRequestAds) return
    val loadedState = nativeState as? NativeAdState.Loaded ?: return

    val dark = isAppDarkTheme()
    val primaryTextArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val secondaryTextArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val ctaFillArgb = (if (dark) AppGlassTokens.DarkSelectionFill else AppGlassTokens.LightSelectionFill).toArgb()
    val isTestMode = AdsManager.isTestAdMode()

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = AppGlassTokens.CardRadius,
        backdrop = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            AdAttributionHeader(
                isTestMode = isTestMode,
                subtitle = if (isTestMode) "Sponsored Native Ad" else "Sponsored"
            )
            Spacer(modifier = Modifier.height(8.dp))

            val nativeAd = loadedState.nativeAd
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { ctx ->
                    val adView = LayoutInflater.from(ctx)
                        .inflate(R.layout.layout_native_test_ad, null, false) as NativeAdView
                    adView.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    adView.iconView = adView.findViewById(R.id.ad_app_icon)
                    adView.headlineView = adView.findViewById(R.id.ad_headline)
                    adView.advertiserView = adView.findViewById(R.id.ad_advertiser)
                    adView.bodyView = adView.findViewById(R.id.ad_body)
                    adView.mediaView = adView.findViewById(R.id.ad_media)
                    adView.callToActionView = adView.findViewById(R.id.ad_call_to_action)
                    adView
                },
                update = { adView ->
                    bindNativeAdView(
                        adView = adView,
                        nativeAd = nativeAd,
                        primaryTextArgb = primaryTextArgb,
                        secondaryTextArgb = secondaryTextArgb,
                        ctaFillArgb = ctaFillArgb
                    )
                },
                onRelease = { adView ->
                    adView.mediaView?.mediaContent = null
                    adView.tag = null
                }
            )
        }
    }
}

private fun bindNativeAdView(
    adView: NativeAdView,
    nativeAd: NativeAd,
    primaryTextArgb: Int,
    secondaryTextArgb: Int,
    ctaFillArgb: Int
) {
    val headlineTv = adView.headlineView as? TextView
    val advertiserTv = adView.advertiserView as? TextView
    val bodyTv = adView.bodyView as? TextView
    val iconIv = adView.iconView as? ImageView
    val mediaView = adView.mediaView
    val ctaBtn = adView.callToActionView as? Button

    headlineTv?.text = nativeAd.headline.orEmpty()
    headlineTv?.setTextColor(primaryTextArgb)

    if (!nativeAd.advertiser.isNullOrBlank()) {
        advertiserTv?.text = nativeAd.advertiser
        advertiserTv?.setTextColor(secondaryTextArgb)
        advertiserTv?.visibility = android.view.View.VISIBLE
    } else {
        advertiserTv?.visibility = android.view.View.GONE
    }

    if (!nativeAd.body.isNullOrBlank()) {
        bodyTv?.text = nativeAd.body
        bodyTv?.setTextColor(secondaryTextArgb)
        bodyTv?.visibility = android.view.View.VISIBLE
    } else {
        bodyTv?.visibility = android.view.View.GONE
    }

    val iconDrawable = nativeAd.icon?.drawable
    if (iconDrawable != null) {
        iconIv?.setImageDrawable(iconDrawable)
        iconIv?.visibility = android.view.View.VISIBLE
    } else {
        iconIv?.visibility = android.view.View.GONE
    }

    val mediaContent = nativeAd.mediaContent
    if (mediaContent != null && mediaView != null) {
        mediaView.mediaContent = mediaContent
        mediaView.visibility = android.view.View.VISIBLE
    } else {
        mediaView?.visibility = android.view.View.GONE
    }

    if (!nativeAd.callToAction.isNullOrBlank() && ctaBtn != null) {
        val radiusPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 14f, adView.resources.displayMetrics
        )
        ctaBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(ctaFillArgb)
        }
        ctaBtn.setTextColor(android.graphics.Color.WHITE)
        ctaBtn.text = nativeAd.callToAction
        ctaBtn.visibility = android.view.View.VISIBLE
    } else {
        ctaBtn?.visibility = android.view.View.GONE
    }

    if (adView.tag !== nativeAd) {
        adView.tag = nativeAd
        adView.setNativeAd(nativeAd)
    }
}

@Composable
private fun AdAttributionHeader(
    isTestMode: Boolean,
    subtitle: String
) {
    val badgeShape = RoundedCornerShape(8.dp)
    val badgeColor = if (isTestMode) WarmAmber else ElectricCyan
    val badgeText = if (isTestMode) "Test Ad" else "Ad"
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .clip(badgeShape)
                .background(badgeColor.copy(alpha = 0.20f), badgeShape)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp
                ),
                color = badgeColor
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
