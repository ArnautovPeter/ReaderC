@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.readium.r2.navigator.preferences.Theme

@Composable
internal fun ReaderSystemBars(fullscreen: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity =
        remember(context) { generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() }
    DisposableEffect(activity, view, fullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousCutout = if (Build.VERSION.SDK_INT >= 28) window?.attributes?.layoutInDisplayCutoutMode else null
        if (Build.VERSION.SDK_INT >= 28) {
            window?.attributes =
                window?.attributes?.apply {
                    layoutInDisplayCutoutMode =
                        if (Build.VERSION.SDK_INT >=
                            30
                        ) {
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        } else {
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                }
        }
        val previousBehavior = controller?.systemBarsBehavior
        val statusVisible = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: true
        val navigationVisible = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.navigationBars()) ?: true
        if (fullscreen) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= 28 &&
                previousCutout != null
            ) {
                window?.attributes = window?.attributes?.apply { layoutInDisplayCutoutMode = previousCutout }
            }
            if (previousBehavior != null) controller?.systemBarsBehavior = previousBehavior
            if (statusVisible) {
                controller?.show(
                    WindowInsetsCompat.Type.statusBars(),
                )
            } else {
                controller?.hide(WindowInsetsCompat.Type.statusBars())
            }
            if (navigationVisible) {
                controller?.show(
                    WindowInsetsCompat.Type.navigationBars(),
                )
            } else {
                controller?.hide(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }
}

private fun readerTheme(
    options: ReaderOptions,
    dark: Boolean,
): Theme =
    when (options.theme) {
        ReaderTheme.System -> if (dark) Theme.DARK else Theme.LIGHT
        ReaderTheme.Dark -> Theme.DARK
        ReaderTheme.Paper -> Theme.LIGHT
        ReaderTheme.Sepia -> Theme.SEPIA
    }

internal fun readerPageColor(
    options: ReaderOptions,
    dark: Boolean,
): Color = Color(readerTheme(options, dark).backgroundColor)

internal fun readerTextColor(
    options: ReaderOptions,
    dark: Boolean,
): Color = Color(readerTheme(options, dark).contentColor)
