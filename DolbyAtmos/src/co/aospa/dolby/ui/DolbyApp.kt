/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.dolby.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.aospa.dolby.R
import co.aospa.dolby.geq.ui.EqualizerTab
import co.aospa.dolby.geq.ui.EqualizerViewModel
import kotlinx.coroutines.launch

enum class DolbyTab {
    Home,
    Equalizer,
    Advanced,
}

/**
 * Hosts the Home, Equalizer and Advanced destinations behind a floating navigation bar.
 *
 * The scroll states live here so switching tabs does not lose the user's position.
 */
@Composable
fun DolbyApp(
    dolbyViewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel,
    initialTab: DolbyTab = DolbyTab.Home,
) {
    val state by dolbyViewModel.uiState.collectAsState()
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val homeScroll = rememberScrollState()
    val equalizerScroll = rememberScrollState()
    val advancedScroll = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetMessage = stringResource(R.string.dolby_profile_reset)
    val useRail = LocalConfiguration.current.screenWidthDp >= 840

    // The equalizer is backed by the active profile's preference file. Reload whenever the
    // Home tab switches profile so edits never land in the previous profile.
    LaunchedEffect(state.profile) { equalizerViewModel.reload() }

    // Equalizer edits go straight to the controller, so refresh the Home summary when coming back.
    // The Tuning Lab is probed only when the Advanced tab is actually visible, and again when the
    // active profile changes.
    LaunchedEffect(tab, state.profile) {
        when (tab) {
            DolbyTab.Home -> dolbyViewModel.refresh()
            DolbyTab.Advanced -> dolbyViewModel.refreshLabParams()
            DolbyTab.Equalizer -> Unit
        }
    }

    // Back from the equalizer returns to Home instead of leaving the app.
    BackHandler(enabled = tab != DolbyTab.Home) { tab = DolbyTab.Home }

    // A root Surface is required: it provides LocalContentColor, so Text outside the individual
    // cards inherits onBackground instead of the framework default (black).
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(Modifier.fillMaxSize()) {
            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val spatial = motionScheme.defaultSpatialSpec<IntOffset>()
                    val effects = motionScheme.defaultEffectsSpec<Float>()
                    (fadeIn(effects) +
                            slideInHorizontally(spatial) { width ->
                                if (forward) width / 10 else -width / 10
                            })
                        .togetherWith(
                            fadeOut(effects) +
                                slideOutHorizontally(spatial) { width ->
                                    if (forward) -width / 10 else width / 10
                                }
                        )
                },
                label = "dolby_tab",
            ) { current ->
                when (current) {
                    DolbyTab.Home ->
                        HomeScreen(
                            state = state,
                            scrollState = homeScroll,
                            onToggle = dolbyViewModel::setDsOn,
                            onProfile = dolbyViewModel::setProfile,
                            onIeq = dolbyViewModel::setIeq,
                            onDialogue = dolbyViewModel::setDialogue,
                            onBass = dolbyViewModel::setBass,
                            onVolumeLeveler = dolbyViewModel::setVolumeLeveler,
                            onSpeakerVirtualizer = dolbyViewModel::setSpeakerVirtualizer,
                            onHeadphoneVirtualizer = dolbyViewModel::setHeadphoneVirtualizer,
                            onStereo = dolbyViewModel::setStereo,
                            onOpenEqualizer = { tab = DolbyTab.Equalizer },
                            onReset = {
                                dolbyViewModel.resetProfile()
                                equalizerViewModel.reload()
                                scope.launch { snackbarHostState.showSnackbar(resetMessage) }
                            },
                            isRefreshing = false,
                            onRefresh = dolbyViewModel::refresh,
                        )
                    DolbyTab.Equalizer ->
                        EqualizerTab(
                            viewModel = equalizerViewModel,
                            profileName = state.profileName,
                            scrollState = equalizerScroll,
                        )
                    DolbyTab.Advanced ->
                        AdvancedScreen(
                            state = state,
                            scrollState = advancedScroll,
                            onBassLevel = dolbyViewModel::setBassLevel,
                            onBassCurve = dolbyViewModel::setBassCurve,
                            onMidLevel = dolbyViewModel::setMidLevel,
                            onTrebleLevel = dolbyViewModel::setTrebleLevel,
                            onVolumeLevelerAmount = dolbyViewModel::setVolumeLevelerAmount,
                            onIeqAmount = dolbyViewModel::setIeqAmount,
                            onDialogueDucking = dolbyViewModel::setDialogueDucking,
                            onVirtualBass = dolbyViewModel::setVirtualBass,
                            onReverbSuppression = dolbyViewModel::setReverbSuppression,
                            onReverbAmount = dolbyViewModel::setReverbAmount,
                            onLabParam = dolbyViewModel::setLabParam,
                            onResetLab = dolbyViewModel::resetLabParams,
                            onReset = {
                                dolbyViewModel.resetProfile()
                                equalizerViewModel.reload()
                                scope.launch { snackbarHostState.showSnackbar(resetMessage) }
                            },
                            isRefreshing = state.labLoading,
                            onRefresh = dolbyViewModel::refreshLabParams,
                        )
                }
            }

            if (useRail) {
                FloatingNavRail(
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp),
                )
            } else {
                FloatingNavBar(
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = if (useRail) 24.dp else 96.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingNavBar(
    selected: DolbyTab,
    onSelect: (DolbyTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    HorizontalFloatingToolbar(
        expanded = true,
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
    ) {
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavToolbarItem(
                tab = DolbyTab.Home,
                labelRes = R.string.dolby_home,
                iconRes = R.drawable.ic_home,
                filledIconRes = R.drawable.ic_home_filled,
                selected = selected == DolbyTab.Home,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Home)
                },
            )
            NavToolbarItem(
                tab = DolbyTab.Equalizer,
                labelRes = R.string.dolby_equalizer,
                iconRes = R.drawable.ic_equalizer,
                filledIconRes = R.drawable.ic_equalizer_filled,
                selected = selected == DolbyTab.Equalizer,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Equalizer)
                },
            )
            NavToolbarItem(
                tab = DolbyTab.Advanced,
                labelRes = R.string.dolby_advanced,
                iconRes = R.drawable.ic_advanced,
                filledIconRes = R.drawable.ic_advanced,
                selected = selected == DolbyTab.Advanced,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Advanced)
                },
            )
        }
    }
}

@Composable
private fun NavToolbarItem(
    tab: DolbyTab,
    @StringRes labelRes: Int,
    @DrawableRes iconRes: Int,
    @DrawableRes filledIconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(id = labelRes)
    val container by
        animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            label = "nav_item_container",
        )
    val content by
        animateColorAsState(
            targetValue =
                if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                },
            label = "nav_item_content",
        )
    val iconScale by
        animateFloatAsState(
            targetValue = if (selected) 1f else 0.92f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
            label = "nav_icon_scale",
        )

    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(container)
                .selectable(
                    selected = selected,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(horizontal = if (selected) 16.dp else 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavGlyph(
            tab = tab,
            iconRes = iconRes,
            filledIconRes = filledIconRes,
            selected = selected,
            label = label,
            content = content,
            iconScale = iconScale,
        )

        AnimatedVisibility(
            visible = selected,
            enter =
                expandHorizontally(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    expandFrom = Alignment.Start,
                ) + fadeIn(animationSpec = tween(durationMillis = 120)),
            exit =
                shrinkHorizontally(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    shrinkTowards = Alignment.Start,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(start = 7.dp),
            )
        }
    }
}

@Composable
private fun NavGlyph(
    tab: DolbyTab,
    @DrawableRes iconRes: Int,
    @DrawableRes filledIconRes: Int,
    selected: Boolean,
    label: String,
    content: Color,
    iconScale: Float,
) {
    if (tab == DolbyTab.Equalizer) {
        AnimatedEqualizerIcon(
            color = content,
            modifier =
                Modifier.semantics {
                    if (!selected) contentDescription = label
                }.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
    } else {
        val idle = rememberInfiniteTransition(label = "nav_idle")
        val bob by
            idle.animateFloat(
                initialValue = 0f,
                targetValue = -2.5f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "nav_bob",
            )
        val tilt by
            idle.animateFloat(
                initialValue = -4f,
                targetValue = 4f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 2100, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "nav_tilt",
            )
        Icon(
            painter = painterResource(id = if (selected) filledIconRes else iconRes),
            contentDescription = if (selected) null else label,
            tint = content,
            modifier =
                Modifier.size(21.dp)
                    .offset(y = bob.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                        rotationZ = tilt
                    },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingNavRail(
    selected: DolbyTab,
    onSelect: (DolbyTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    VerticalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
    ) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            NavRailItem(
                tab = DolbyTab.Home,
                labelRes = R.string.dolby_home,
                iconRes = R.drawable.ic_home,
                filledIconRes = R.drawable.ic_home_filled,
                selected = selected == DolbyTab.Home,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Home)
                },
            )
            NavRailItem(
                tab = DolbyTab.Equalizer,
                labelRes = R.string.dolby_equalizer,
                iconRes = R.drawable.ic_equalizer,
                filledIconRes = R.drawable.ic_equalizer_filled,
                selected = selected == DolbyTab.Equalizer,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Equalizer)
                },
            )
            NavRailItem(
                tab = DolbyTab.Advanced,
                labelRes = R.string.dolby_advanced,
                iconRes = R.drawable.ic_advanced,
                filledIconRes = R.drawable.ic_advanced,
                selected = selected == DolbyTab.Advanced,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(DolbyTab.Advanced)
                },
            )
        }
    }
}

@Composable
private fun NavRailItem(
    tab: DolbyTab,
    @StringRes labelRes: Int,
    @DrawableRes iconRes: Int,
    @DrawableRes filledIconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(id = labelRes)
    val container by
        animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            label = "rail_item_container",
        )
    val content by
        animateColorAsState(
            targetValue =
                if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                },
            label = "rail_item_content",
        )
    val iconScale by
        animateFloatAsState(
            targetValue = if (selected) 1f else 0.92f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
            label = "rail_icon_scale",
        )

    Column(
        modifier =
            Modifier.clip(RoundedCornerShape(22.dp))
                .background(container)
                .selectable(
                    selected = selected,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NavGlyph(
            tab = tab,
            iconRes = iconRes,
            filledIconRes = filledIconRes,
            selected = selected,
            label = label,
            content = content,
            iconScale = iconScale,
        )
        AnimatedVisibility(
            visible = selected,
            enter =
                expandVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = tween(durationMillis = 120)),
            exit =
                shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
