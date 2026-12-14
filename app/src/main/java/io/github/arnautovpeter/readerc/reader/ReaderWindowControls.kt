@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import org.readium.navigator.common.InputListener
import org.readium.navigator.common.TapContext
import org.readium.navigator.common.TapEvent
import org.readium.navigator.common.moveLeft
import org.readium.navigator.common.moveRight
import org.readium.navigator.web.reflowable.ReflowableWebRenditionController

@Composable
internal fun readerInputListener(
    controller: ReflowableWebRenditionController?,
    edgeTaps: Boolean,
    onToggleControls: () -> Unit,
): InputListener {
    val scope = rememberCoroutineScope()
    return remember(controller, edgeTaps, onToggleControls) {
        object : InputListener {
            override fun onTap(
                event: TapEvent,
                context: TapContext,
            ) {
                when (readerTap(event.offset.x.value, context.viewport.width.value, edgeTaps, controller?.overflow?.scroll == true)) {
                    ReaderTap.Left -> scope.launch { controller?.moveLeft() }
                    ReaderTap.Right -> scope.launch { controller?.moveRight() }
                    ReaderTap.Controls -> onToggleControls()
                }
            }
        }
    }
}

@Composable
internal fun ReaderSystemBars(fullscreen: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity =
        remember(context) { generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() }
    DisposableEffect(activity, view, fullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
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
