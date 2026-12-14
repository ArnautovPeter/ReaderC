@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.ReadingProgression

/** Install Readium's documented placeholder before Android restores constructor-based fragments. */
internal fun prepareReaderRestore(activity: FragmentActivity) {
    activity.supportFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory()
}

internal fun removeRestoredReader(activity: FragmentActivity) {
    val manager = activity.supportFragmentManager
    manager.fragments.filterIsInstance<EpubNavigatorFragment>().forEach {
        manager.beginTransaction().remove(it).commitNow()
    }
}

@Composable
internal fun ReaderNavigator(
    state: ReaderState.Ready,
    model: ReadiumSession,
    options: ReaderOptions,
    dark: Boolean,
    modifier: Modifier,
    onReady: (EpubNavigatorFragment?) -> Unit,
) {
    val activity = requireNotNull(LocalActivity.current as? FragmentActivity)
    val manager = activity.supportFragmentManager
    var selection by remember(state.publication) { mutableStateOf<ReaderSelection?>(null) }
    val scope = rememberCoroutineScope()
    val bridge = remember(state.publication) { ReaderSelectionBridge(scope) { selection = it } }
    val navigator =
        remember(state.publication) {
            EpubNavigatorFactory(state.publication)
                .createFragmentFactory(
                    initialLocator = model.latestLocation ?: state.initialLocator,
                    initialPreferences = options.preferences(dark),
                    configuration =
                        EpubNavigatorFragment
                            .Configuration(
                                servedAssets = listOf("reader/selection.js"),
                                shouldApplyInsetsPadding = false,
                                selectionActionModeCallback = ReaderSelectionActionMode(),
                            ).apply {
                                val resources =
                                    state.publication.readingOrder
                                        .map { it.url().removeFragment() }
                                        .toSet()
                                registerJavascriptInterface("readerSelection") { resource ->
                                    bridge.takeIf { resource.url().removeFragment() in resources }
                                }
                            },
                ).instantiate(activity.classLoader, EpubNavigatorFragment::class.java.name) as EpubNavigatorFragment
        }
    DisposableEffect(navigator) {
        onReady(navigator)
        onDispose {
            bridge.active = false
            model.rememberLocation(navigator.currentLocator.value)
            onReady(null)
            if (navigator.isAdded) manager.beginTransaction().remove(navigator).commitNowAllowingStateLoss()
        }
    }
    LaunchedEffect(navigator, options, dark) { navigator.submitPreferences(options.preferences(dark)) }
    DisposableEffect(navigator, options.edgeTaps) {
        val input =
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    val view = navigator.publicationView
                    return when (readerTap(event.point.x, view.width.toFloat(), options.edgeTaps, navigator.settings.value.scroll)) {
                        ReaderTap.Left -> {
                            if (navigator.settings.value.readingProgression ==
                                ReadingProgression.LTR
                            ) {
                                navigator.goBackward(animated = true)
                            } else {
                                navigator.goForward(animated = true)
                            }
                            true
                        }

                        ReaderTap.Right -> {
                            if (navigator.settings.value.readingProgression ==
                                ReadingProgression.LTR
                            ) {
                                navigator.goForward(animated = true)
                            } else {
                                navigator.goBackward(animated = true)
                            }
                            true
                        }

                        ReaderTap.Controls -> {
                            true
                        }
                    }
                }
            }
        navigator.addInputListener(input)
        onDispose { navigator.removeInputListener(input) }
    }
    LaunchedEffect(navigator) {
        navigator.currentLocator.collect { selection = null }
    }
    Box(modifier) {
        selection?.let { selected ->
            ReaderSelectionPopup(selected) {
                selection = null
                navigator.clearSelection()
            }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                FragmentContainerView(context).apply {
                    id = View.generateViewId()
                    doOnAttach { if (!navigator.isAdded) manager.beginTransaction().add(id, navigator).commitNow() }
                }
            },
        )
    }
}
