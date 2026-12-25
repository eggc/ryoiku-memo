package net.eggc.ryoikumemo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

private const val SHORT_SCREEN_HEIGHT_DP = 480

/** 横向きの端末のように、固定の部品を縦に積むと中身が見えなくなる高さかどうか */
@Composable
fun isShortScreen(): Boolean = LocalConfiguration.current.screenHeightDp < SHORT_SCREEN_HEIGHT_DP
