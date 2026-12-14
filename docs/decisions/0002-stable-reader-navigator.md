# Stable EPUB navigator for page interaction

The Readium 3.2 experimental Compose navigator uses immediate WebView scrolls for page buttons and lacks public animated page turns and text-hit selection hooks. Device feedback reports persistent flashing. Overlaying controls fixed app-driven reflow but did not resolve that rendering complaint.

Use Readium 3.2's stable EpubNavigatorFragment inside the Compose reader. Its documented goForward/goBackward animation and JavaScript integration APIs let the reader own interactions without copying engine internals or masking redraws with screenshots. Keep the existing parser, original EPUB copies, catalog, and serialized Readium locators.

The reader adapter owns fragment creation/disposal. Android's restored placeholder fragments use Readium's documented dummy factory and are removed before resume; the reader recreates at the latest publication-relative location. No Activity-bound fragment lives in the session ViewModel.

The alternative was forking the experimental navigator or animating captured page images; both add rendering complexity and fragile synchronization. The tradeoff is a FragmentActivity host and a small view adapter. Compilation and location tests verify compatibility, but actual page smoothness and selection still require device verification.
