// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * 滑动列表立即关闭键盘（与 iOS 搜索页 scrollDismissesKeyboard 对齐）。
 * 所有带搜索输入面的滚动容器都应挂上；同一页面有多个滚动状态时逐个调用。
 * 仅响应用户拖动，程序滚动（requestScrollToItem 等）不触发。
 */
@Composable
internal fun DismissKeyboardOnScroll(state: LazyListState) =
    DismissKeyboardOnDrag(state.interactionSource)

@Composable
internal fun DismissKeyboardOnScroll(state: ScrollState) =
    DismissKeyboardOnDrag(state.interactionSource)

@Composable
private fun DismissKeyboardOnDrag(source: InteractionSource) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(source) {
        source.interactions.collect {
            if (it is DragInteraction.Start) {
                keyboard?.hide()
                focusManager.clearFocus()
            }
        }
    }
}
