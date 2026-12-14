@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import io.github.arnautovpeter.readerc.R
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.ReadingProgression
import org.readium.r2.shared.publication.Locator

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
    val pinyinNavigator = remember(state.publication) { arrayOfNulls<EpubNavigatorFragment>(1) }
    var pinyinAnchor by remember(
        state.publication,
    ) { mutableStateOf((model.latestLocation ?: state.initialLocator).takeIf { options.pinyin }) }
    var pinyinFailed by remember(state.publication) { mutableStateOf(false) }
    val pinyin =
        remember(state.publication) {
            ReaderPinyin(options.pinyin, scope, onApplied = { href ->
                val current = pinyinNavigator[0]
                val anchor = pinyinAnchor
                if (current != null && anchor != null && anchor.href == href && current.currentLocator.value.href == href) {
                    pinyinAnchor = null
                    current.go(anchor, animated = false)
                }
            }, onFailed = {
                pinyinFailed = true
                pinyinAnchor?.let { pinyinNavigator[0]?.go(it, animated = false) }
                pinyinAnchor = null
            })
        }
    val navigator =
        remember(state.publication) {
            EpubNavigatorFactory(state.publication)
                .createFragmentFactory(
                    initialLocator = model.latestLocation ?: state.initialLocator,
                    initialPreferences = options.preferences(dark),
                    configuration =
                        EpubNavigatorFragment
                            .Configuration(
                                servedAssets = listOf("reader/selection.js", "reader/pinyin.js", "reader/vendor/pinyin-pro-3.29.5.js"),
                                shouldApplyInsetsPadding = false,
                                selectionActionModeCallback = ReaderSelectionActionMode(),
                            ).apply {
                                val resources =
                                    state.publication.readingOrder
                                        .map { it.url().removeFragment() }
                                        .toSet()
                                registerJavascriptInterface("readerPinyinConfig") { resource ->
                                    pinyin.document(resource.url().removeFragment()).takeIf { resource.url().removeFragment() in resources }
                                }
                                registerJavascriptInterface("readerSelection") { resource ->
                                    bridge.takeIf { resource.url().removeFragment() in resources }
                                }
                            },
                ).instantiate(activity.classLoader, EpubNavigatorFragment::class.java.name) as EpubNavigatorFragment
        }
    DisposableEffect(navigator) {
        pinyinNavigator[0] = navigator
        onReady(navigator)
        onDispose {
            bridge.active = false
            pinyin.active = false
            pinyinNavigator[0] = null
            val current = navigator.currentLocator.value
            model.rememberLocation(
                model.latestLocation?.takeIf { it.href == current.href && it.locations.progression == current.locations.progression }
                    ?: current,
            )
            onReady(null)
            if (navigator.isAdded) manager.beginTransaction().remove(navigator).commitNowAllowingStateLoss()
        }
    }
    LaunchedEffect(navigator, options.pinyin) {
        if (pinyin.enabled != options.pinyin) {
            pinyinAnchor = mergeReadingAnchor(navigator.currentLocator.value, navigator.firstVisibleElementLocator())
            pinyin.enabled = options.pinyin
            pinyinFailed = false
        }
        navigator.evaluateJavascript("window.readerPinyin?.apply();")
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
        var previousHref: org.readium.r2.shared.util.Url? = null
        navigator.currentLocator.collect { location ->
            selection = null
            if (previousHref != location.href) {
                previousHref = location.href
                pinyinFailed = false
                navigator.evaluateJavascript("window.readerPinyin?.apply();")
            }
        }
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
        if (pinyinFailed) Surface { Text(stringResource(R.string.reader_pinyin_error)) }
    }
}
