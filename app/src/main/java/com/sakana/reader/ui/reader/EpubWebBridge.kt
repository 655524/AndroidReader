package com.sakana.reader.ui.reader

import com.sakana.reader.data.local.AnnotationEntity
import com.sakana.reader.data.model.CustomFontItem
import com.sakana.reader.data.model.CustomHighlightColor
import com.sakana.reader.data.model.EpubLayoutMode
import com.sakana.reader.data.model.PageTurnMode
import com.sakana.reader.data.model.ReaderSettings
import com.sakana.reader.data.model.resolveBuiltInFont
import com.sakana.reader.data.model.resolveHighlightStyle
import com.sakana.reader.engine.ChineseScriptConverter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Generates responsive CSS and JS injection scripts for the EPUB WebView engine:
 * - Enforces proper mobile <meta name="viewport"> so EPUB XHTML never shrinks to desktop 980px top-left!
 * - Auto-detects cover / image-only chapters and centers them cleanly full-screen.
 * - Computes exact multi-column pagination from live window.innerWidth / window.innerHeight.
 * - Full typography controls, custom @font-face, highlights, selection callback, footnote back-jump.
 */
object EpubWebBridge {

    fun buildTypographyCss(
        settings: ReaderSettings,
        isDark: Boolean,
        isLandscape: Boolean,
        layoutMode: EpubLayoutMode,
        customFonts: List<CustomFontItem>,
    ): String {
        val bg = settings.presetTheme.bgHex(isDark)
        val fg = settings.presetTheme.textHex(isDark)
        val sec = settings.presetTheme.secondaryHex(isDark)

        val customFont = customFonts.firstOrNull { it.id == settings.fontFamilyId }
        val builtInFont = resolveBuiltInFont(settings.fontFamilyId)
        val fontFaceRule = when {
            customFont != null && File(customFont.filePath).exists() -> {
                val lowerPath = customFont.filePath.lowercase()
                val fmtHint = when {
                    lowerPath.endsWith(".woff2") -> " format('woff2')"
                    lowerPath.endsWith(".otf") -> " format('opentype')"
                    else -> " format('truetype')"
                }
                """
                @font-face {
                    font-family: 'SakanaCustomFont';
                    src: url('https://sakana-fonts.local/custom/${customFont.id}')$fmtHint;
                    font-style: normal;
                    font-display: swap;
                }
                """.trimIndent()
            }
            builtInFont.assetFileName != null -> {
                val weightDecl = if (builtInFont.isVariableWeight) "font-weight: 100 900;" else ""
                """
                @font-face {
                    font-family: 'SakanaBundled_${builtInFont.id}';
                    src: url('https://sakana-fonts.local/bundled/${builtInFont.assetFileName}') format('woff2');
                    $weightDecl
                    font-style: normal;
                    font-display: swap;
                }
                """.trimIndent()
            }
            else -> ""
        }

        val fontFamilyCss = if (customFont != null) {
            "'SakanaCustomFont', 'Noto Serif CJK SC', serif"
        } else {
            builtInFont.cssFontFamily
        }

        if (layoutMode == EpubLayoutMode.FIXED) {
            return """
                $fontFaceRule
                * { box-sizing: border-box !important; }
                html, body {
                    background-color: $bg !important;
                    margin: 0 !important;
                    padding: 0 !important;
                    width: 100vw !important;
                    min-height: 100vh !important;
                    display: flex !important;
                    align-items: center !important;
                    justify-content: center !important;
                    overflow: auto !important;
                }
                img, svg {
                    max-width: 100vw !important;
                    max-height: 100vh !important;
                    width: auto !important;
                    height: auto !important;
                    object-fit: contain !important;
                }
            """.trimIndent()
        }

        val isVertical = settings.pageTurnMode == PageTurnMode.VERTICAL_SCROLL
        val padH = settings.marginHorizontalDp.toInt().coerceIn(8, 72)
        val padV = settings.marginVerticalDp.toInt().coerceIn(0, 64)
        val weight = settings.fontWeightValue.coerceIn(300, 700).toString()
        val align = if (settings.justifyText) "justify" else "left"
        val pMarginBottom = String.format(java.util.Locale.US, "%.2f", settings.paragraphSpacingEm.coerceIn(0f, 2.0f))
        val pTextIndent = if (settings.firstLineIndent) "2em" else "0"
        val cjkBreakCss = if (settings.cjkPunctuationCompression) {
            "line-break: strict; overflow-wrap: break-word; hanging-punctuation: allow-end; text-spacing-trim: space-first;"
        } else {
            "line-break: auto; overflow-wrap: break-word; text-spacing-trim: space-all;"
        }

        val baseLayoutRule = if (isVertical) {
            """
            html {
                width: 100% !important;
                max-width: 100% !important;
                height: auto !important;
                margin: 0 !important;
                padding: 0 !important;
                border: 0 !important;
                overflow-x: hidden !important;
                overflow-y: auto !important;
                background-color: $bg !important;
            }
            body {
                margin: 0 !important;
                padding: ${padV}px ${padH}px ${padV + 48}px ${padH}px !important;
                border: 0 !important;
                box-sizing: border-box !important;
                width: 100% !important;
                max-width: 100% !important;
                min-height: 100vh !important;
                background-color: $bg !important;
            }
            """.trimIndent()
        } else {
            // Pixel-exact symmetric horizontal pagination: colW + gap === vw strictly on every page!
            """
            html {
                width: 100vw !important;
                height: 100vh !important;
                margin: 0 !important;
                padding: 0 !important;
                border: 0 !important;
                overflow: hidden !important;
                background-color: $bg !important;
            }
            body {
                margin: 0 !important;
                padding: ${padV}px ${padH}px !important;
                border: 0 !important;
                box-sizing: border-box !important;
                width: 100vw !important;
                height: 100vh !important;
                column-fill: auto !important;
                column-rule: none !important;
                background-color: $bg !important;
            }
            """.trimIndent()
        }

        return """
            $fontFaceRule
            *, *::before, *::after {
                box-sizing: border-box !important;
            }
            $baseLayoutRule
            body > div, body > section, body > article, body > main {
                margin-left: 0 !important;
                margin-right: 0 !important;
                padding-left: 0 !important;
                padding-right: 0 !important;
                max-width: 100% !important;
            }
            p {
                margin-left: 0 !important;
                margin-right: 0 !important;
                margin-top: 0 !important;
                margin-bottom: ${pMarginBottom}em !important;
                padding-left: 0 !important;
                padding-right: 0 !important;
                text-indent: $pTextIndent !important;
            }
            body.sakana-cover-page p, figure p, figcaption {
                text-indent: 0 !important;
            }
            body, p, div, span, li, blockquote, dd, dt, section, article {
                color: $fg !important;
                font-family: $fontFamilyCss !important;
                font-size: ${settings.fontSizeSp}px !important;
                font-weight: $weight !important;
                line-height: ${settings.lineHeight} !important;
                letter-spacing: ${settings.letterSpacingEm}em !important;
                word-spacing: ${settings.wordSpacingEm}em !important;
                text-align: $align !important;
                -webkit-hyphens: auto;
                word-break: break-word;
                $cjkBreakCss
            }
            h1, h2, h3, h4, h5, h6 {
                color: $fg !important;
                font-family: $fontFamilyCss !important;
                line-height: 1.35 !important;
                break-after: avoid;
                page-break-after: avoid;
                text-align: left !important;
                margin-top: 0.8em;
                margin-bottom: 0.6em;
            }
            a {
                color: #0A84FF !important;
                text-decoration: none;
                padding: 3px 2px;
                margin: -3px -2px;
                -webkit-tap-highlight-color: rgba(10, 132, 255, 0.22);
            }
            @keyframes sakanaAnchorPulse {
                0% { background-color: rgba(10, 132, 255, 0.34); }
                70% { background-color: rgba(10, 132, 255, 0.22); }
                100% { background-color: transparent; }
            }
            .sakana-anchor-flash {
                border-radius: 5px;
                animation: sakanaAnchorPulse 1.5s ease-out forwards;
            }
            small, figcaption {
                color: $sec !important;
            }
            img, svg, figure {
                max-width: 100% !important;
                max-height: calc(100vh - ${padV * 2 + 16}px) !important;
                height: auto !important;
                object-fit: contain !important;
                break-inside: avoid;
                display: block;
                margin-left: auto;
                margin-right: auto;
            }
            /* Cover / full-bleed single image chapter styling */
            html.sakana-cover-page, body.sakana-cover-page {
                width: 100vw !important;
                height: 100vh !important;
                margin: 0 !important;
                padding: 12px !important;
                overflow: hidden !important;
                column-width: auto !important;
                column-count: 1 !important;
                -webkit-column-width: auto !important;
                display: flex !important;
                flex-direction: column !important;
                align-items: center !important;
                justify-content: center !important;
            }
            body.sakana-cover-page > * {
                width: 100% !important;
                height: 100% !important;
                margin: 0 !important;
                padding: 0 !important;
                display: flex !important;
                align-items: center !important;
                justify-content: center !important;
            }
            body.sakana-cover-page img,
            body.sakana-cover-page svg {
                width: 100% !important;
                height: 100% !important;
                max-width: 100% !important;
                max-height: 100% !important;
                object-fit: contain !important;
                margin: 0 auto !important;
            }
            hr {
                border: none;
                border-top: 1px solid ${if (isDark) "rgba(255,255,255,0.16)" else "rgba(0,0,0,0.12)"};
                margin: 18px 0;
            }
            .sakana-vert-nav {
                display: flex !important;
                justify-content: center !important;
                padding: 22px 0 36px 0 !important;
                margin: 12px 0 0 0 !important;
            }
            .sakana-vert-nav-btn {
                display: inline-block !important;
                padding: 10px 24px !important;
                border-radius: 999px !important;
                font-size: 14px !important;
                font-weight: 600 !important;
                color: $fg !important;
                background: ${if (isDark) "rgba(255,255,255,0.10)" else "rgba(0,0,0,0.06)"} !important;
                border: 1px solid ${if (isDark) "rgba(255,255,255,0.14)" else "rgba(0,0,0,0.08)"} !important;
                user-select: none !important;
                -webkit-tap-highlight-color: transparent !important;
            }
            mark.sakana-hl {
                color: inherit !important;
                border-radius: 3px;
                padding: 1px 0;
            }
            mark.sakana-search-hit {
                background-color: rgba(255, 159, 10, 0.55) !important;
                color: inherit !important;
                border-radius: 3px;
            }
            ::selection {
                background: rgba(10, 132, 255, 0.30);
            }
        """.trimIndent()
    }

    fun buildBootstrapScript(
        css: String,
        isVertical: Boolean,
        isFixedLayout: Boolean,
        twoColumnLandscape: Boolean,
        isLandscape: Boolean,
        marginHorizontalPx: Int,
        marginVerticalPx: Int,
        hasPrevChapter: Boolean,
        hasNextChapter: Boolean,
        annotations: List<AnnotationEntity>,
        customHighlightColors: List<CustomHighlightColor> = emptyList(),
        initialPage: Int,
        initialScrollFraction: Float,
        initialAnchorId: String? = null,
        initialHighlightId: String? = null,
        searchHighlightTerm: String? = null,
        searchOccurrence: Int = 0,
        chapterLoadToken: Int = 0,
        cjkAutoSpacing: Boolean = true,
        cjkPunctuationCompression: Boolean = true,
        chineseScriptMode: Int = 0,
    ): String {
        val escapedCss = JSONObject.quote(css)
        val annJson = JSONArray().apply {
            annotations.forEach { a ->
                val hc = resolveHighlightStyle(a.colorName, customHighlightColors)
                put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("text", a.selectedText)
                        put("rgba", hc.cssRgba)
                        put("underline", hc.isUnderline)
                        put("note", a.noteText)
                        put("locator", a.locatorData)
                    }
                )
            }
        }.toString()
        val escapedSearch = JSONObject.quote(searchHighlightTerm ?: "")
        val escapedAnchor = JSONObject.quote(initialAnchorId ?: "")
        val escapedHighlightId = JSONObject.quote(initialHighlightId ?: "")
        val useTwoCol = twoColumnLandscape && isLandscape && !isVertical
        val (cjkSimpStr, cjkTradStr) = ChineseScriptConverter.buildJsMappingJson()
        val escapedCjkSimp = JSONObject.quote(cjkSimpStr)
        val escapedCjkTrad = JSONObject.quote(cjkTradStr)
        val safeScriptMode = chineseScriptMode.coerceIn(0, 2)

        return """
        (function() {
            // 1. Ensure standard mobile viewport meta so EPUB never shrinks to 980px desktop layout
            try {
                var head = document.head || document.getElementsByTagName('head')[0] || document.documentElement;
                var vp = document.querySelector('meta[name="viewport"]');
                if (!vp) {
                    vp = document.createElement('meta');
                    vp.setAttribute('name', 'viewport');
                    head.insertBefore(vp, head.firstChild);
                }
                vp.setAttribute('content', $isFixedLayout
                    ? 'width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes'
                    : 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no');
            } catch (e) {}

            // 2. Inject typography stylesheet
            var styleId = 'sakana-reader-style';
            var st = document.getElementById(styleId);
            if (!st) {
                st = document.createElement('style');
                st.id = styleId;
                (document.head || document.documentElement).appendChild(st);
            }
            st.innerHTML = $escapedCss;

            window.__sakanaVertical = $isVertical;
            window.__sakanaFixed = $isFixedLayout;
            window.__sakanaTwoCol = $useTwoCol;
            window.__sakanaPadH = $marginHorizontalPx;
            window.__sakanaPadV = $marginVerticalPx;
            window.__sakanaPage = 0;
            window.__sakanaTotalPages = 1;

            // 3. Detect pure cover / full-image chapter so it fills & centers cleanly
            var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').trim();
            var mediaCount = document.querySelectorAll('img, svg').length;
            var isCoverPage = !$isFixedLayout && mediaCount > 0 && bodyText.length < 36;
            window.__sakanaIsCover = isCoverPage;
            if (isCoverPage) {
                document.documentElement.classList.add('sakana-cover-page');
                if (document.body) document.body.classList.add('sakana-cover-page');
                // Fix SVG aspect ratio so cover SVGs scale cleanly instead of pinning top-left
                document.querySelectorAll('svg').forEach(function(svg) {
                    if (!svg.getAttribute('preserveAspectRatio')) {
                        svg.setAttribute('preserveAspectRatio', 'xMidYMid meet');
                    }
                    svg.removeAttribute('width');
                    svg.removeAttribute('height');
                });
            } else {
                document.documentElement.classList.remove('sakana-cover-page');
                if (document.body) document.body.classList.remove('sakana-cover-page');
            }

            // 4. Configure pixel-exact symmetric columns & translate3d pagination so even the
            //    FINAL page of every chapter has 100% identical left and right margins (never clamped by maxScrollX!)
            window.__sakanaApplyPageOffset = function(pageIdx) {
                if (!document.body) return;
                if (window.__sakanaFixed || window.__sakanaIsCover || window.__sakanaVertical) {
                    document.body.style.removeProperty('transform');
                    return;
                }
                var stride = Math.max(1, window.__sakanaPageStride || window.innerWidth);
                window.scrollTo(0, 0);
                document.body.style.setProperty('transform', 'translate3d(' + (-pageIdx * stride) + 'px, 0, 0)', 'important');
            };

            window.__sakanaLayoutColumns = function() {
                if (!document.body) return;
                document.querySelectorAll('.sakana-vert-nav').forEach(function(el) { el.remove(); });
                if (window.__sakanaFixed || window.__sakanaIsCover || window.__sakanaVertical) {
                    // Clean up ALL previously set inline multi-column styles so switching into Vertical Scroll works immediately!
                    document.documentElement.style.removeProperty('width');
                    document.documentElement.style.removeProperty('height');
                    document.body.style.removeProperty('transform');
                    document.body.style.removeProperty('width');
                    document.body.style.removeProperty('height');
                    document.body.style.removeProperty('padding-left');
                    document.body.style.removeProperty('padding-right');
                    document.body.style.removeProperty('padding-top');
                    document.body.style.removeProperty('padding-bottom');
                    document.body.style.removeProperty('margin');
                    document.body.style.removeProperty('column-width');
                    document.body.style.removeProperty('-webkit-column-width');
                    document.body.style.removeProperty('column-gap');
                    document.body.style.removeProperty('-webkit-column-gap');

                    if (window.__sakanaVertical && !window.__sakanaFixed && !window.__sakanaIsCover) {
                        if ($hasPrevChapter) {
                            var topNav = document.createElement('div');
                            topNav.className = 'sakana-vert-nav';
                            topNav.style.paddingTop = '4px';
                            topNav.style.paddingBottom = '18px';
                            var prevBtn = document.createElement('span');
                            prevBtn.className = 'sakana-vert-nav-btn';
                            prevBtn.textContent = '‹ 上一章';
                            prevBtn.addEventListener('click', function(ev) {
                                ev.stopPropagation();
                                if (window.SakanaBridge) SakanaBridge.onVerticalChapterNav(-1);
                            });
                            topNav.appendChild(prevBtn);
                            document.body.insertBefore(topNav, document.body.firstChild);
                        }
                        if ($hasNextChapter) {
                            var botNav = document.createElement('div');
                            botNav.className = 'sakana-vert-nav';
                            var nextBtn = document.createElement('span');
                            nextBtn.className = 'sakana-vert-nav-btn';
                            nextBtn.textContent = '下一章 ›';
                            nextBtn.addEventListener('click', function(ev) {
                                ev.stopPropagation();
                                if (window.SakanaBridge) SakanaBridge.onVerticalChapterNav(1);
                            });
                            botNav.appendChild(nextBtn);
                            document.body.appendChild(botNav);
                        }
                    }
                    return;
                }
                var vw = Math.round(window.innerWidth || document.documentElement.clientWidth || 360);
                var vh = Math.round(window.innerHeight || document.documentElement.clientHeight || 640);
                var padH = Math.round(window.__sakanaPadH || 22);
                var padV = Math.round(typeof window.__sakanaPadV === 'number' ? window.__sakanaPadV : 18);
                var gap = padH * 2;
                var colW = window.__sakanaTwoCol
                    ? Math.max(120, Math.floor((vw - padH * 2 - gap) / 2))
                    : Math.max(180, vw - padH * 2);
                window.__sakanaPageStride = window.__sakanaTwoCol ? (colW * 2 + gap * 2) : (colW + gap);
                document.documentElement.style.setProperty('width', vw + 'px', 'important');
                document.documentElement.style.setProperty('height', vh + 'px', 'important');
                document.body.style.setProperty('width', vw + 'px', 'important');
                document.body.style.setProperty('height', vh + 'px', 'important');
                document.body.style.setProperty('padding-left', padH + 'px', 'important');
                document.body.style.setProperty('padding-right', padH + 'px', 'important');
                document.body.style.setProperty('padding-top', padV + 'px', 'important');
                document.body.style.setProperty('padding-bottom', padV + 'px', 'important');
                document.body.style.setProperty('margin', '0px', 'important');
                document.body.style.setProperty('column-width', colW + 'px', 'important');
                document.body.style.setProperty('-webkit-column-width', colW + 'px', 'important');
                document.body.style.setProperty('column-gap', gap + 'px', 'important');
                document.body.style.setProperty('-webkit-column-gap', gap + 'px', 'important');
            };

            window.__sakanaComputePagination = function() {
                window.__sakanaLayoutColumns();
                if (window.__sakanaFixed || window.__sakanaIsCover) {
                    window.__sakanaTotalPages = 1;
                    window.__sakanaPage = 0;
                    window.scrollTo(0, 0);
                    if (document.body) document.body.style.removeProperty('transform');
                    if (window.SakanaBridge) SakanaBridge.onMetrics(1, 0, 0);
                    return;
                }
                if (window.__sakanaVertical) {
                    var vh = Math.max(1, window.innerHeight);
                    var docH = Math.max(document.documentElement.scrollHeight, document.body.scrollHeight, vh);
                    var pages = Math.max(1, Math.ceil(docH / vh));
                    var maxScroll = Math.max(1, docH - vh);
                    var frac = Math.min(1, Math.max(0, window.scrollY / maxScroll));
                    window.__sakanaTotalPages = pages;
                    window.__sakanaPage = Math.min(pages - 1, Math.floor(frac * pages));
                    if (window.SakanaBridge) SakanaBridge.onMetrics(pages, window.__sakanaPage, frac);
                } else {
                    var stride = Math.max(1, window.__sakanaPageStride || window.innerWidth);
                    // Temporarily reset transform to measure exact true multi-column content width
                    document.body.style.setProperty('transform', 'translate3d(0px, 0, 0)', 'important');
                    window.scrollTo(0, 0);
                    var totalW = Math.max(stride, document.body.scrollWidth, document.documentElement.scrollWidth);
                    try {
                        var range = document.createRange();
                        range.selectNodeContents(document.body);
                        var rects = range.getClientRects();
                        var maxRight = 0;
                        for (var ri = 0; ri < rects.length; ri++) {
                            if (rects[ri].width > 0 && rects[ri].height > 0 && rects[ri].right > maxRight) {
                                maxRight = rects[ri].right;
                            }
                        }
                        if (maxRight > 0) {
                            totalW = Math.max(stride, maxRight);
                        }
                    } catch (e) {}
                    var pages = Math.max(1, Math.ceil((totalW - 6) / stride));
                    window.__sakanaTotalPages = pages;
                    window.__sakanaPage = Math.min(pages - 1, Math.max(0, window.__sakanaPage));
                    window.__sakanaApplyPageOffset(window.__sakanaPage);
                    var frac = pages <= 1 ? 0 : (window.__sakanaPage / (pages - 1));
                    if (window.SakanaBridge) SakanaBridge.onMetrics(pages, window.__sakanaPage, frac);
                }
            };

            window.__sakanaGoToPage = function(pageIdx, silent) {
                if (window.__sakanaFixed || window.__sakanaIsCover) return;
                if (window.__sakanaVertical) {
                    var docH = Math.max(document.documentElement.scrollHeight, document.body.scrollHeight);
                    var maxScroll = Math.max(1, docH - window.innerHeight);
                    var targetY = Math.min(maxScroll, Math.max(0, pageIdx * window.innerHeight));
                    window.scrollTo(0, targetY);
                    window.__sakanaComputePagination();
                } else {
                    var clamped = Math.min(Math.max(0, pageIdx), Math.max(0, window.__sakanaTotalPages - 1));
                    window.__sakanaPage = clamped;
                    window.__sakanaApplyPageOffset(clamped);
                    if (!silent && window.SakanaBridge) {
                        var frac = window.__sakanaTotalPages <= 1 ? 0 : (clamped / (window.__sakanaTotalPages - 1));
                        SakanaBridge.onMetrics(window.__sakanaTotalPages, clamped, frac);
                    }
                }
            };

            window.__sakanaGoToFraction = function(frac) {
                if (window.__sakanaFixed || window.__sakanaIsCover) return;
                var f = Math.min(1, Math.max(0, frac));
                if (window.__sakanaVertical) {
                    var docH = Math.max(document.documentElement.scrollHeight, document.body.scrollHeight);
                    var maxScroll = Math.max(0, docH - window.innerHeight);
                    window.scrollTo(0, f * maxScroll);
                    window.__sakanaComputePagination();
                } else {
                    var target = Math.round(f * Math.max(0, window.__sakanaTotalPages - 1));
                    window.__sakanaGoToPage(target);
                }
            };

            window.__sakanaGetCurrentSnippet = function() {
                try {
                    var vw = window.innerWidth, vh = window.innerHeight;
                    var el = document.elementFromPoint(vw * 0.5, vh * 0.28) || document.body;
                    var txt = (el && el.innerText ? el.innerText : document.body.innerText || '').trim().replace(/\s+/g, ' ');
                    return txt.substring(0, 72);
                } catch (e) { return ''; }
            };

            window.__sakanaCollectTextNodes = function() {
                var nodes = [];
                var parts = [];
                var offset = 0;
                if (!document.body) return { nodes: nodes, fullText: '' };
                var hiddenCache = (typeof WeakMap !== 'undefined') ? new WeakMap() : null;
                var isIgnoredElement = function(el) {
                    if (!el || el === document.body || el === document.documentElement) return false;
                    if (hiddenCache && hiddenCache.has(el)) return hiddenCache.get(el);
                    var tag = (el.tagName || '').toUpperCase();
                    var ignored = (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') ||
                        (el.classList && el.classList.contains('sakana-vert-nav'));
                    if (!ignored && el.nodeType === 1) {
                        try {
                            var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                            if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) ignored = true;
                        } catch (e) {}
                    }
                    if (!ignored && el.parentElement) {
                        ignored = isIgnoredElement(el.parentElement);
                    }
                    if (hiddenCache) hiddenCache.set(el, ignored);
                    return ignored;
                };
                var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
                var tn;
                while ((tn = walker.nextNode())) {
                    var val = tn.nodeValue || '';
                    if (!val.length) continue;
                    if (isIgnoredElement(tn.parentElement)) continue;
                    nodes.push({ node: tn, start: offset, end: offset + val.length });
                    parts.push(val);
                    offset += val.length;
                }
                return { nodes: nodes, fullText: parts.join('') };
            };

            window.__sakanaNormWs = function(s) {
                return String(s || '').replace(/\s+/g, '').toLowerCase();
            };

            window.__sakanaMeasureSelection = function() {
                try {
                    var sel = window.getSelection();
                    if (!sel || sel.rangeCount === 0 || sel.isCollapsed) return null;
                    var range = sel.getRangeAt(0);
                    if (!range || range.collapsed) return null;
                    var rawText = sel.toString();
                    var trimmed = rawText ? rawText.trim() : '';
                    if (!trimmed.length) return null;

                    var col = window.__sakanaCollectTextNodes();
                    var nodes = col.nodes;
                    var fullText = col.fullText;
                    var minStart = -1;
                    var maxEnd = -1;

                    for (var i = 0; i < nodes.length; i++) {
                        var entry = nodes[i];
                        var tn = entry.node;
                        var len = entry.end - entry.start;
                        var segStart = -1;
                        var segEnd = -1;

                        if (tn === range.startContainer && tn === range.endContainer) {
                            segStart = range.startOffset;
                            segEnd = range.endOffset;
                        } else if (tn === range.startContainer) {
                            segStart = range.startOffset;
                            segEnd = len;
                        } else if (tn === range.endContainer) {
                            segStart = 0;
                            segEnd = range.endOffset;
                        } else {
                            try {
                                if (range.comparePoint(tn, 0) === 0 && range.comparePoint(tn, len) === 0) {
                                    segStart = 0;
                                    segEnd = len;
                                }
                            } catch (ce) {}
                        }

                        if (segStart >= 0 && segEnd > segStart) {
                            var gStart = entry.start + segStart;
                            var gEnd = entry.start + segEnd;
                            if (minStart < 0 || gStart < minStart) minStart = gStart;
                            if (gEnd > maxEnd) maxEnd = gEnd;
                        }
                    }

                    if (minStart < 0 || maxEnd <= minStart) {
                        return { text: trimmed, locator: '' };
                    }
                    while (minStart < maxEnd && /\s/.test(fullText.charAt(minStart))) minStart++;
                    while (maxEnd > minStart && /\s/.test(fullText.charAt(maxEnd - 1))) maxEnd--;
                    if (maxEnd <= minStart) {
                        return { text: trimmed, locator: '' };
                    }

                    var prefix = fullText.slice(Math.max(0, minStart - 24), minStart);
                    var suffix = fullText.slice(maxEnd, Math.min(fullText.length, maxEnd + 24));
                    var locJson = JSON.stringify({
                        v: 1,
                        start: minStart,
                        end: maxEnd,
                        prefix: prefix,
                        suffix: suffix
                    });
                    return { text: trimmed, locator: locJson };
                } catch (e) {
                    return null;
                }
            };

            window.__sakanaConsumeSelection = function() {
                var live = window.__sakanaMeasureSelection();
                var result = live || window.__sakanaLastSelection || null;
                window.__sakanaLastSelection = null;
                try {
                    var sel = window.getSelection();
                    if (sel) sel.removeAllRanges();
                } catch (e) {}
                return result;
            };

            window.__sakanaResolveHighlightRange = function(fullText, normCache, item) {
                var targetText = String(item.text || '').trim();
                var targetNorm = window.__sakanaNormWs(targetText);
                if (!targetNorm.length) return null;

                var loc = null;
                if (item.locator && typeof item.locator === 'string' && item.locator.charAt(0) === '{') {
                    try { loc = JSON.parse(item.locator); } catch (e) { loc = null; }
                }

                // 1. Exact character-offset locator verification (100% accurate even for repeated words & multi-paragraph!)
                if (loc && typeof loc.start === 'number' && typeof loc.end === 'number' &&
                    loc.start >= 0 && loc.end > loc.start && loc.end <= fullText.length) {
                    var directSlice = fullText.slice(loc.start, loc.end);
                    if (window.__sakanaNormWs(directSlice) === targetNorm) {
                        return { start: loc.start, end: loc.end };
                    }
                }

                // 2. Context-aware or cross-node whitespace-normalized search across full chapter text
                if (!normCache.ready) {
                    var normChars = [];
                    var origIdx = [];
                    for (var k = 0; k < fullText.length; k++) {
                        var ch = fullText.charAt(k);
                        if (!/\s/.test(ch)) {
                            normChars.push(ch);
                            origIdx.push(k);
                        }
                    }
                    normCache.str = normChars.join('');
                    normCache.origIdx = origIdx;
                    normCache.ready = true;
                }

                var normStr = normCache.str;
                var origIdxMap = normCache.origIdx;
                var prefNorm = loc && loc.prefix ? window.__sakanaNormWs(loc.prefix) : '';
                var suffNorm = loc && loc.suffix ? window.__sakanaNormWs(loc.suffix) : '';
                var hintStart = (loc && typeof loc.start === 'number') ? loc.start : -1;

                var best = null;
                var bestScore = -1e9;
                var searchPos = 0;
                while (searchPos <= normStr.length - targetNorm.length) {
                    var hit = normStr.indexOf(targetNorm, searchPos);
                    if (hit < 0) break;
                    var rawStart = origIdxMap[hit];
                    var rawEnd = origIdxMap[hit + targetNorm.length - 1] + 1;

                    if (hintStart < 0 && !prefNorm.length && !suffNorm.length) {
                        // Legacy highlight without locator: take first cross-node match
                        return { start: rawStart, end: rawEnd };
                    }

                    var score = 0;
                    if (prefNorm.length > 0) {
                        var actualPref = normStr.slice(Math.max(0, hit - prefNorm.length), hit);
                        var pMatch = 0;
                        var pMax = Math.min(actualPref.length, prefNorm.length);
                        for (var pi = 1; pi <= pMax; pi++) {
                            if (actualPref.charAt(actualPref.length - pi) === prefNorm.charAt(prefNorm.length - pi)) pMatch++;
                            else break;
                        }
                        score += pMatch * 10;
                    }
                    if (suffNorm.length > 0) {
                        var afterPos = hit + targetNorm.length;
                        var actualSuff = normStr.slice(afterPos, Math.min(normStr.length, afterPos + suffNorm.length));
                        var sMatch = 0;
                        var sMax = Math.min(actualSuff.length, suffNorm.length);
                        for (var si = 0; si < sMax; si++) {
                            if (actualSuff.charAt(si) === suffNorm.charAt(si)) sMatch++;
                            else break;
                        }
                        score += sMatch * 10;
                    }
                    if (hintStart >= 0) {
                        score -= Math.abs(rawStart - hintStart) * 0.01;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = { start: rawStart, end: rawEnd };
                    }
                    searchPos = hit + 1;
                }
                return best;
            };

            window.__sakanaApplyHighlights = function(list) {
                document.querySelectorAll('mark.sakana-hl').forEach(function(m) {
                    var parent = m.parentNode;
                    if (!parent) return;
                    while (m.firstChild) parent.insertBefore(m.firstChild, m);
                    parent.removeChild(m);
                    parent.normalize();
                });
                if (!list || !list.length || !document.body) return;

                var baseCol = window.__sakanaCollectTextNodes();
                var fullText = baseCol.fullText;
                if (!fullText.length) return;
                var normCache = { ready: false, str: '', origIdx: [] };

                list.forEach(function(item) {
                    if (!item || !item.text || item.text.length < 1) return;
                    var resolved = window.__sakanaResolveHighlightRange(fullText, normCache, item);
                    if (!resolved || resolved.end <= resolved.start) return;

                    // Re-collect canonical text nodes so overlapping highlights never conflict
                    // (global character offsets remain 100% invariant when wrapping text slices in <mark>!)
                    var curNodes = window.__sakanaCollectTextNodes().nodes;
                    var slices = [];
                    for (var i = 0; i < curNodes.length; i++) {
                        var entry = curNodes[i];
                        if (entry.end <= resolved.start) continue;
                        if (entry.start >= resolved.end) break;
                        var localStart = Math.max(0, resolved.start - entry.start);
                        var localEnd = Math.min(entry.end - entry.start, resolved.end - entry.start);
                        if (localEnd > localStart) {
                            var segTxt = (entry.node.nodeValue || '').slice(localStart, localEnd);
                            // Never wrap pure inter-paragraph whitespace nodes in <mark>
                            if (segTxt.trim().length > 0) {
                                slices.push({ node: entry.node, start: localStart, end: localEnd });
                            }
                        }
                    }

                    for (var s = 0; s < slices.length; s++) {
                        try {
                            var sl = slices[s];
                            var targetNode = sl.node;
                            if (!targetNode.parentNode) continue;
                            if (sl.end < targetNode.nodeValue.length) {
                                targetNode.splitText(sl.end);
                            }
                            if (sl.start > 0) {
                                targetNode = targetNode.splitText(sl.start);
                            }
                            var mark = document.createElement('mark');
                            mark.className = 'sakana-hl';
                            mark.dataset.annId = item.id;
                            if (item.underline) {
                                mark.style.backgroundColor = 'transparent';
                                mark.style.borderBottom = '2.5px solid ' + item.rgba;
                            } else {
                                mark.style.backgroundColor = item.rgba;
                            }
                            targetNode.parentNode.insertBefore(mark, targetNode);
                            mark.appendChild(targetNode);
                            mark.addEventListener('click', function(ev) {
                                ev.stopPropagation();
                                if (window.SakanaBridge) SakanaBridge.onHighlightTapped(item.id);
                            });
                        } catch (err) {}
                    }
                });
            };

            window.__sakanaJumpToAnnotation = function(annId) {
                if (!annId || !document.body) return false;
                try {
                    var esc = String(annId).replace(/\\/g, '\\\\').replace(/"/g, '\\"');
                    var mark = document.querySelector('mark.sakana-hl[data-ann-id="' + esc + '"]');
                    if (!mark) return false;
                    var rects = mark.getClientRects();
                    var rect = (rects && rects.length > 0) ? rects[0] : mark.getBoundingClientRect();
                    if (window.__sakanaVertical) {
                        window.scrollTo(0, Math.max(0, window.scrollY + rect.top - window.innerHeight * 0.35));
                        window.__sakanaComputePagination();
                    } else {
                        var stride = Math.max(1, window.__sakanaPageStride || window.innerWidth);
                        var bodyRect = document.body.getBoundingClientRect();
                        var absLeft = Math.max(0, (rect.left - bodyRect.left) + Math.min(rect.width * 0.2, 6));
                        var targetPage = Math.floor(absLeft / stride);
                        window.__sakanaGoToPage(targetPage);
                    }
                    return true;
                } catch (e) {
                    return false;
                }
            };

            window.__sakanaJumpToSearch = function(term, occ) {
                document.querySelectorAll('mark.sakana-search-hit').forEach(function(m) {
                    var p = m.parentNode;
                    if (!p) return;
                    while (m.firstChild) p.insertBefore(m.firstChild, m);
                    p.removeChild(m);
                    p.normalize();
                });
                if (!term || !document.body) return;
                var lowerTerm = term.toLowerCase();
                var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
                var node, seen = 0;
                while ((node = walker.nextNode())) {
                    var val = node.nodeValue || '';
                    var low = val.toLowerCase();
                    var pos = 0;
                    while (pos < low.length) {
                        var idx = low.indexOf(lowerTerm, pos);
                        if (idx < 0) break;
                        if (seen === occ) {
                            try {
                                var range = document.createRange();
                                range.setStart(node, idx);
                                range.setEnd(node, idx + term.length);
                                var mark = document.createElement('mark');
                                mark.className = 'sakana-search-hit';
                                range.surroundContents(mark);
                                var rect = mark.getBoundingClientRect();
                                if (window.__sakanaVertical) {
                                    window.scrollTo(0, Math.max(0, window.scrollY + rect.top - window.innerHeight * 0.35));
                                    window.__sakanaComputePagination();
                                } else {
                                    var stride = Math.max(1, window.__sakanaPageStride || window.innerWidth);
                                    var absLeft = window.__sakanaPage * stride + rect.left;
                                    var targetPage = Math.floor(absLeft / stride);
                                    window.__sakanaGoToPage(targetPage);
                                }
                            } catch (e) {}
                            return;
                        }
                        seen++;
                        pos = idx + term.length;
                    }
                }
            };

            window.__sakanaFindAnchorElement = function(rawId) {
                if (!rawId) return null;
                var clean = String(rawId).replace(/^#/, '').trim();
                if (!clean) return null;
                var decoded = clean;
                try { decoded = decodeURIComponent(clean); } catch (e) {}
                var el = document.getElementById(decoded) || document.getElementById(clean);
                if (el) return el;
                try {
                    var esc = decoded.replace(/\\/g, '\\\\').replace(/"/g, '\\"');
                    el = document.querySelector('[name="' + esc + '"]') || document.querySelector('[id="' + esc + '"]');
                    if (el) return el;
                } catch (e) {}
                var low = decoded.toLowerCase();
                var all = document.querySelectorAll('[id], [name]');
                for (var i = 0; i < all.length; i++) {
                    var cid = (all[i].getAttribute('id') || '').toLowerCase();
                    var cname = (all[i].getAttribute('name') || '').toLowerCase();
                    if (cid === low || cname === low) return all[i];
                }
                return null;
            };

            window.__sakanaElementIsHidden = function(el) {
                var cur = el;
                while (cur && cur.nodeType === 1 && cur !== document.documentElement) {
                    var cs = window.getComputedStyle ? window.getComputedStyle(cur) : null;
                    if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) return true;
                    cur = cur.parentElement;
                }
                return false;
            };

            window.__sakanaJumpToAnchor = function(rawId, recordBackJump) {
                var target = window.__sakanaFindAnchorElement(rawId);
                if (!target) return false;

                // If the footnote is a hidden <aside epub:type="footnote"> (EPUB3 / Duokan style), show glass popup!
                if (window.__sakanaElementIsHidden(target)) {
                    var hiddenTxt = (target.textContent || '').replace(/\s+/g, ' ').trim();
                    if (hiddenTxt.length < 3) {
                        var pCont = target.closest ? target.closest('aside, li, p, dd, div') : null;
                        if (pCont) hiddenTxt = (pCont.textContent || '').replace(/\s+/g, ' ').trim();
                    }
                    if (hiddenTxt.length > 0 && window.SakanaBridge && SakanaBridge.onFootnotePopup) {
                        SakanaBridge.onFootnotePopup(hiddenTxt.substring(0, 1200));
                        return true;
                    }
                    return false;
                }

                if (recordBackJump && window.SakanaBridge) {
                    SakanaBridge.onInternalJumpBefore();
                }

                // Resolve a non-zero visual rect even for empty <a id="fn1"></a> anchors
                var measureEl = target;
                var rect = target.getBoundingClientRect();
                if ((!rect || (rect.width === 0 && rect.height === 0)) && target.nextElementSibling) {
                    var nextR = target.nextElementSibling.getBoundingClientRect();
                    if (nextR && (nextR.width > 0 || nextR.height > 0)) {
                        measureEl = target.nextElementSibling;
                        rect = nextR;
                    }
                }
                if (!rect || (rect.width === 0 && rect.height === 0)) {
                    var parentBlock = target.closest ? target.closest('aside, li, p, dd, dt, h1, h2, h3, h4, h5, h6, div, section') : null;
                    if (parentBlock) {
                        measureEl = parentBlock;
                        var rects = parentBlock.getClientRects();
                        rect = (rects && rects.length > 0) ? rects[0] : parentBlock.getBoundingClientRect();
                    }
                }

                if (window.__sakanaVertical) {
                    var targetY = Math.max(0, window.scrollY + (rect ? rect.top : 0) - 64);
                    window.scrollTo(0, targetY);
                    window.__sakanaComputePagination();
                } else {
                    var stride = Math.max(1, window.__sakanaPageStride || window.innerWidth);
                    var bodyRect = document.body.getBoundingClientRect();
                    var absLeft = Math.max(0, ((rect ? rect.left : 0) - bodyRect.left) + Math.min((rect ? rect.width : 0) * 0.2, 6));
                    var targetPage = Math.floor(absLeft / stride);
                    window.__sakanaGoToPage(targetPage);
                }

                // Gentle highlight flash so user immediately spots the footnote or heading
                try {
                    var flashEl = (measureEl && measureEl.closest)
                        ? (measureEl.closest('aside, li, p, dd, h1, h2, h3, h4') || measureEl)
                        : measureEl;
                    if (flashEl && flashEl.classList) {
                        flashEl.classList.remove('sakana-anchor-flash');
                        void flashEl.offsetWidth;
                        flashEl.classList.add('sakana-anchor-flash');
                        setTimeout(function() {
                            if (flashEl && flashEl.classList) flashEl.classList.remove('sakana-anchor-flash');
                        }, 1600);
                    }
                } catch (e) {}
                return true;
            };

            if (!window.__sakanaListenersBound) {
                window.__sakanaListenersBound = true;
                var scrollTimer = null;
                window.addEventListener('scroll', function() {
                    if (!window.__sakanaVertical) return;
                    if (scrollTimer) clearTimeout(scrollTimer);
                    scrollTimer = setTimeout(function() { window.__sakanaComputePagination(); }, 140);
                }, { passive: true });

                window.addEventListener('resize', function() {
                    setTimeout(function() { window.__sakanaComputePagination(); }, 100);
                });

                var selTimer = null;
                document.addEventListener('selectionchange', function() {
                    // Snapshot exact DOM offsets synchronously on every change (zero debounce staleness!)
                    var immediate = window.__sakanaMeasureSelection ? window.__sakanaMeasureSelection() : null;
                    if (immediate && immediate.text.length > 0) {
                        window.__sakanaLastSelection = immediate;
                    }
                    if (selTimer) clearTimeout(selTimer);
                    selTimer = setTimeout(function() {
                        var measured = window.__sakanaMeasureSelection ? window.__sakanaMeasureSelection() : null;
                        if (measured && measured.text.length > 0 && window.SakanaBridge) {
                            window.__sakanaLastSelection = measured;
                            SakanaBridge.onTextSelected(measured.text.replace(/[\u2006\u200B]/g, ''), measured.locator || '');
                        } else if (window.SakanaBridge) {
                            window.__sakanaLastSelection = null;
                            SakanaBridge.onTextSelectionCleared();
                        }
                    }, 65);
                });

                document.addEventListener('click', function(ev) {
                    var rawTarget = ev.target;
                    var elemTarget = (rawTarget && rawTarget.nodeType === 1) ? rawTarget : (rawTarget ? rawTarget.parentElement : null);
                    var a = elemTarget && elemTarget.closest ? elemTarget.closest('a[href], a[xlink\\:href]') : null;
                    // Forgiving hit-target for tiny superscript footnote numbers like <sup><a>[1]</a></sup>
                    if (!a && elemTarget && elemTarget.closest) {
                        var sup = elemTarget.closest('sup, sub');
                        if (sup) a = sup.querySelector('a[href], a[xlink\\:href]');
                    }
                    if (a) {
                        var href = (a.getAttribute('href') || a.getAttribute('xlink:href') || '').trim();
                        if (href) {
                            ev.preventDefault();
                            ev.stopPropagation();
                            if (/^(https?:|mailto:|tel:)/i.test(href)) {
                                return;
                            }
                            if (href.startsWith('#')) {
                                var jumped = window.__sakanaJumpToAnchor(href, true);
                                if (!jumped && window.SakanaBridge) {
                                    SakanaBridge.onChapterLinkClicked(href);
                                }
                            } else {
                                if (window.SakanaBridge) {
                                    SakanaBridge.onChapterLinkClicked(href);
                                }
                            }
                            return;
                        }
                    }
                    var vertNav = elemTarget && elemTarget.closest ? elemTarget.closest('.sakana-vert-nav') : null;
                    if (vertNav) {
                        return;
                    }
                    var mark = elemTarget && elemTarget.closest ? elemTarget.closest('mark.sakana-hl') : null;
                    if (mark) {
                        return;
                    }
                    var sel = window.getSelection();
                    if (sel && sel.toString().trim().length > 0) {
                        return;
                    }
                    var vw = Math.max(1, window.innerWidth);
                    var vh = Math.max(1, window.innerHeight);
                    var rx = (ev.clientX || 0) / vw;
                    var ry = (ev.clientY || 0) / vh;
                    if (window.SakanaBridge) {
                        SakanaBridge.onContentTapped(rx, ry);
                    }
                }, false);
            }

            window.__sakanaMeasureChapterWords = function() {
                try {
                    var col = window.__sakanaCollectTextNodes();
                    var txt = col && col.fullText ? col.fullText : '';
                    if (!txt.length) return 0;
                    var cjk = txt.match(/[\u3400-\u9FFF\uF900-\uFAFF]/g);
                    var latin = txt.match(/[A-Za-z0-9]+(?:'[A-Za-z0-9]+)?/g);
                    return (cjk ? cjk.length : 0) + (latin ? latin.length : 0);
                } catch (e) {
                    return 0;
                }
            };

            // Apply CJK auto-spacing, punctuation compression, and script conversion BEFORE highlights & pagination
            // so initial layout has zero flicker and highlights match cleanly in every script mode.
            (function() {
                try {
                    if (!document.body || window.__sakanaFixed || window.__sakanaIsCover) return;
                    var mode = $safeScriptMode;
                    var autoSpace = $cjkAutoSpacing;
                    var compressPunct = $cjkPunctuationCompression;
                    var cfgKey = mode + ':' + (autoSpace ? 1 : 0) + ':' + (compressPunct ? 1 : 0);
                    if (window.__sakanaCjkCfg === cfgKey) return;
                    window.__sakanaCjkCfg = cfgKey;

                    if (!window.__sakanaS2T && (mode === 1 || mode === 2)) {
                        var sStr = $escapedCjkSimp;
                        var tStr = $escapedCjkTrad;
                        var s2t = {};
                        var t2s = {};
                        for (var ci = 0; ci < sStr.length && ci < tStr.length; ci++) {
                            s2t[sStr.charAt(ci)] = tStr.charAt(ci);
                            t2s[tStr.charAt(ci)] = sStr.charAt(ci);
                        }
                        window.__sakanaS2T = s2t;
                        window.__sakanaT2S = t2s;
                    }

                    // Unwrap existing highlights first so TreeWalker sees intact original text nodes
                    document.querySelectorAll('mark.sakana-hl').forEach(function(m) {
                        var par = m.parentNode;
                        if (!par) return;
                        while (m.firstChild) par.insertBefore(m.firstChild, m);
                        par.removeChild(m);
                        par.normalize();
                    });

                    var skipTags = { SCRIPT: 1, STYLE: 1, CODE: 1, PRE: 1, TEXTAREA: 1, INPUT: 1, NOSCRIPT: 1 };
                    var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
                    var nodes = [];
                    var nd;
                    while ((nd = walker.nextNode())) {
                        var pr = nd.parentNode;
                        if (!pr || skipTags[pr.tagName]) continue;
                        if (!nd.nodeValue || nd.nodeValue.length === 0) continue;
                        nodes.push(nd);
                    }

                    var cjkRe = /[\u4e00-\u9fff\u3040-\u30ff]/;
                    var latRe = /[A-Za-z0-9]/;

                    for (var k = 0; k < nodes.length; k++) {
                        var node = nodes[k];
                        if (typeof node.__sakanaOrig !== 'string') {
                            node.__sakanaOrig = node.nodeValue;
                        }
                        var txt = node.__sakanaOrig;

                        if (mode === 1 || mode === 2) {
                            var map = mode === 2 ? window.__sakanaS2T : window.__sakanaT2S;
                            if (map) {
                                var out = '';
                                for (var j = 0; j < txt.length; j++) {
                                    var ch = txt.charAt(j);
                                    out += (map[ch] || ch);
                                }
                                txt = out;
                            }
                        }

                        if (autoSpace) {
                            var sp = '';
                            for (var mi = 0; mi < txt.length; mi++) {
                                var cur = txt.charAt(mi);
                                sp += cur;
                                if (mi + 1 < txt.length) {
                                    var nxt = txt.charAt(mi + 1);
                                    if ((cjkRe.test(cur) && latRe.test(nxt)) || (latRe.test(cur) && cjkRe.test(nxt))) {
                                        sp += '\u2006';
                                    }
                                }
                            }
                            txt = sp;
                        }

                        if (compressPunct) {
                            txt = txt
                                .replace(/([，。、；：！？）》】」』”’])(?=[（《【「『“‘])/g, '$1\u200B')
                                .replace(/([（《【「『“‘])([（《【「『“‘])/g, '$1\u200B$2');
                        }

                        if (node.nodeValue !== txt) {
                            node.nodeValue = txt;
                        }
                    }
                } catch (e) {}
            })();

            window.__sakanaApplyHighlights($annJson);
            if (window.SakanaBridge && SakanaBridge.onChapterWordCount) {
                try {
                    SakanaBridge.onChapterWordCount(window.__sakanaMeasureChapterWords());
                } catch (e) {}
            }
            requestAnimationFrame(function() {
                window.__sakanaComputePagination();
                var searchT = $escapedSearch;
                var anchorId = $escapedAnchor;
                var hlId = $escapedHighlightId;
                if (hlId && hlId.length > 0 && window.__sakanaJumpToAnnotation && window.__sakanaJumpToAnnotation(hlId)) {
                    // Jumped straight to exact highlighted annotation
                } else if (searchT && searchT.length > 0) {
                    window.__sakanaJumpToSearch(searchT, $searchOccurrence);
                } else if (anchorId && anchorId.length > 0) {
                    window.__sakanaJumpToAnchor(anchorId, false);
                } else if ($initialPage > 0) {
                    window.__sakanaGoToPage($initialPage);
                } else if ($initialScrollFraction > 0.01) {
                    window.__sakanaGoToFraction($initialScrollFraction);
                }
                requestAnimationFrame(function() {
                    if (window.SakanaBridge && SakanaBridge.onChapterReady) {
                        try {
                            SakanaBridge.onChapterReady($chapterLoadToken);
                        } catch (e) {}
                    }
                });
                // Recalculate exact pagination once bundled/custom WOFF2 font finishes async decode!
                if (document.fonts && document.fonts.ready) {
                    var expectedFontCss = document.getElementById('sakana-reader-style') ? document.getElementById('sakana-reader-style').innerHTML.length : 0;
                    document.fonts.ready.then(function() {
                        setTimeout(function() {
                            var curSt = document.getElementById('sakana-reader-style');
                            if (!curSt || curSt.innerHTML.length !== expectedFontCss) return;
                            var prevTotal = Math.max(1, window.__sakanaTotalPages || 1);
                            var prevPage = window.__sakanaPage || 0;
                            var prevFrac = prevTotal <= 1 ? 0 : (prevPage / (prevTotal - 1));
                            window.__sakanaComputePagination();
                            if (!window.__sakanaVertical && window.__sakanaTotalPages > 1 && prevPage > 0) {
                                var mapped = Math.round(prevFrac * (window.__sakanaTotalPages - 1));
                                window.__sakanaGoToPage(Math.min(mapped, window.__sakanaTotalPages - 1));
                            }
                        }, 35);
                    });
                }
            });
        })();
        """.trimIndent()
    }

}
