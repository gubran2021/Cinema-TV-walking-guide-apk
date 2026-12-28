package com.example.player

import com.example.ui.components.InternalEmbedServer
import com.example.ui.components.InternalServerKind
import org.json.JSONArray
import org.json.JSONObject

object InternalEmbedServerScanner {

    val SCAN_INTERNAL_SERVERS_JS: String = """
        (function() {
            var results = [];
            var seen = {};
            var counter = 0;

            var BAD_LABEL_RE = /^(play|pause|mute|unmute|volume|audio|sound|sub|subs|subtitle|subtitles|caption|captions|cc|quality|resolution|speed|fullscreen|full|pip|cast|chromecast|share|download|settings|setting|gear|close|exit|back|next|prev|previous|forward|rewind|skip|intro|outro|like|dislike|report|trailer|episode|episodes|season|seasons|auto|default|off|on|english|arabic|french|spanish|german|italian|portuguese|russian|japanese|korean|chinese|hindi|turkish|\d{1,2}:\d{2}|\d+p|4k|2k|hd|sd|fhd|uhd|[\d.]+x)$/i;
            var SERVER_WORD_RE = /(server|source|mirror|provider|host|embed|vid|cloud|stream|autoembed|multi|super|prime|turbo|alpha|beta|fast|pro|vip|cine|link|zee|rock|queen|flix|nova|mega|vortex|moon|apollo|backup|main|primary|secondary|سيرفر|مصدر|مشغل)/i;
            var AD_IFRAME_RE = /(doubleclick|googlesyndication|googleadservices|adservice|popads|popcash|adsterra|propellerads|yandex|recaptcha|hcaptcha|cloudflare|challenges|about:blank|javascript:)/i;
            var CONTAINER_SEL = '[class*="server" i], [id*="server" i], [class*="source" i], [id*="source" i], [class*="mirror" i], [id*="mirror" i], [class*="provider" i], [id*="provider" i], [data-servers], [data-sources]';

            function cleanText(raw) {
                if (!raw) return '';
                return String(raw).replace(/\s+/g, ' ').trim();
            }

            function isValidLabel(label, strict) {
                if (!label || label.length < 2 || label.length > 38) return false;
                if (BAD_LABEL_RE.test(label)) return false;
                if (strict && !SERVER_WORD_RE.test(label)) return false;
                return true;
            }

            function elementIsActive(el) {
                if (!el) return false;
                var cls = (el.className && typeof el.className === 'string') ? el.className.toLowerCase() : '';
                if (cls.indexOf('active') !== -1 || cls.indexOf('selected') !== -1 || cls.indexOf('current') !== -1) return true;
                if (el.getAttribute && (
                    el.getAttribute('aria-selected') === 'true' ||
                    el.getAttribute('aria-pressed') === 'true' ||
                    el.getAttribute('data-active') === 'true' ||
                    el.getAttribute('data-selected') === 'true'
                )) return true;
                return false;
            }

            function addUnique(item) {
                var key = item.kind + '::' + (item.actionKey || item.name).toLowerCase();
                if (seen[key]) return;
                seen[key] = true;
                results.push(item);
            }

            function scanDoc(doc, framePrefix) {
                if (!doc) return;
                try {
                    // 1. Scan explicit server/source containers
                    var containers = doc.querySelectorAll(CONTAINER_SEL);
                    for (var c = 0; c < containers.length; c++) {
                        var box = containers[c];
                        var items = box.querySelectorAll('button, [role="button"], [role="tab"], [role="option"], li, a, div[data-server], div[data-source], div[data-src], div[data-url]');
                        if (items.length === 0 || items.length > 40) continue;
                        for (var i = 0; i < items.length; i++) {
                            var el = items[i];
                            if (el.tagName === 'LI' && el.querySelector('button, a')) continue;
                            var label = cleanText(el.getAttribute('data-name') || el.getAttribute('data-server-name') || el.getAttribute('data-title') || el.innerText || el.textContent || el.getAttribute('aria-label'));
                            if (!isValidLabel(label, false)) continue;
                            var sid = framePrefix + 'btn_' + (counter++);
                            el.setAttribute('data-cinema-srv-id', sid);
                            var dataUrl = el.getAttribute('data-url') || el.getAttribute('data-embed') || el.getAttribute('data-src') || '';
                            addUnique({
                                id: sid,
                                name: label,
                                kind: 'DOM_BUTTON',
                                actionKey: sid,
                                detail: (dataUrl && dataUrl.indexOf('http') === 0) ? dataUrl : 'زر سيرفر داخلي داخل المشغل',
                                isActive: elementIsActive(el)
                            });
                        }
                    }

                    // 2. Scan standalone buttons/tabs with server/source data attributes
                    var attrItems = doc.querySelectorAll('[data-server], [data-source], [data-embed], [data-mirror], [data-provider]');
                    for (var a = 0; a < attrItems.length; a++) {
                        var ael = attrItems[a];
                        if (ael.getAttribute('data-cinema-srv-id')) continue;
                        var alabel = cleanText(ael.getAttribute('data-name') || ael.getAttribute('data-server-name') || ael.innerText || ael.textContent || ael.getAttribute('data-server') || ael.getAttribute('data-source') || ael.getAttribute('aria-label'));
                        if (!isValidLabel(alabel, true)) continue;
                        var asid = framePrefix + 'attr_' + (counter++);
                        ael.setAttribute('data-cinema-srv-id', asid);
                        addUnique({
                            id: asid,
                            name: alabel,
                            kind: 'DOM_BUTTON',
                            actionKey: asid,
                            detail: 'مصدر فيديو داخلي',
                            isActive: elementIsActive(ael)
                        });
                    }

                    // 3. Scan <select> dropdowns for server/source selection
                    var selects = doc.querySelectorAll('select');
                    for (var s = 0; s < selects.length; s++) {
                        var sel = selects[s];
                        var hint = (sel.id || '') + ' ' + (sel.name || '') + ' ' + (sel.className || '') + ' ' + (sel.getAttribute('aria-label') || '');
                        if (!/(server|source|mirror|provider|host|سيرفر|مصدر)/i.test(hint)) continue;
                        var selId = framePrefix + 'sel_' + s;
                        sel.setAttribute('data-cinema-sel-id', selId);
                        for (var o = 0; o < sel.options.length; o++) {
                            var opt = sel.options[o];
                            var olabel = cleanText(opt.text || opt.label);
                            if (!isValidLabel(olabel, false)) continue;
                            var oid = selId + ':' + o;
                            addUnique({
                                id: oid,
                                name: olabel,
                                kind: 'SELECT_OPTION',
                                actionKey: oid,
                                detail: 'قائمة سيرفرات داخلية',
                                isActive: !!opt.selected
                            });
                        }
                    }

                    // 4. Scan alternative embedded <iframe> mirrors
                    var frames = doc.querySelectorAll('iframe');
                    var currentHref = (doc.location && doc.location.href) ? doc.location.href.split('#')[0] : '';
                    for (var f = 0; f < frames.length; f++) {
                        var fr = frames[f];
                        var src = cleanText(fr.getAttribute('src') || fr.getAttribute('data-src') || '');
                        if (src && src.indexOf('http') === 0 && !AD_IFRAME_RE.test(src) && src.split('#')[0] !== currentHref) {
                            var host = src;
                            try { host = new URL(src).hostname.replace(/^www\./i, ''); } catch (_) {}
                            var ftitle = cleanText(fr.getAttribute('title') || fr.getAttribute('name') || '');
                            var flabel = (ftitle && ftitle.length >= 2 && ftitle.length <= 32) ? ftitle : ('إطار داخلي: ' + host);
                            addUnique({
                                id: framePrefix + 'ifr_' + f,
                                name: flabel,
                                kind: 'IFRAME_MIRROR',
                                actionKey: src,
                                detail: src,
                                isActive: f === 0
                            });
                        }
                        try {
                            if (fr.contentDocument) {
                                scanDoc(fr.contentDocument, framePrefix + 'f' + f + '_');
                            }
                        } catch (_) {}
                    }
                } catch (_) {}
            }

            scanDoc(document, '');

            // Deduplicate identical DOM button names while keeping active one
            var finalResults = [];
            var seenNames = {};
            for (var r = 0; r < results.length; r++) {
                var item = results[r];
                var nkey = item.kind + ':' + item.name.toLowerCase();
                if (item.kind === 'IFRAME_MIRROR') {
                    finalResults.push(item);
                    continue;
                }
                if (seenNames[nkey] === undefined) {
                    seenNames[nkey] = finalResults.length;
                    finalResults.push(item);
                } else if (item.isActive) {
                    finalResults[seenNames[nkey]] = item;
                }
            }

            try {
                if (window.AndroidPlayerBridge && typeof window.AndroidPlayerBridge.reportInternalServers === 'function') {
                    window.AndroidPlayerBridge.reportInternalServers(JSON.stringify(finalResults.slice(0, 24)));
                }
            } catch (_) {}
            return finalResults.length;
        })();
    """.trimIndent()

    fun buildClickInternalServerJs(server: InternalEmbedServer): String {
        return when (server.kind) {
            InternalServerKind.SELECT_OPTION -> {
                val selId = server.actionKey.substringBeforeLast(':')
                val optIndex = server.actionKey.substringAfterLast(':').toIntOrNull() ?: 0
                val quotedSelId = JSONObject.quote(selId)
                """
                (function() {
                    function trySelect(doc) {
                        if (!doc) return false;
                        try {
                            var sel = doc.querySelector('[data-cinema-sel-id=' + $quotedSelId + ']');
                            if (sel) {
                                sel.selectedIndex = $optIndex;
                                sel.dispatchEvent(new Event('input', { bubbles: true }));
                                sel.dispatchEvent(new Event('change', { bubbles: true }));
                                return true;
                            }
                            var frames = doc.querySelectorAll('iframe');
                            for (var i = 0; i < frames.length; i++) {
                                try {
                                    if (frames[i].contentDocument && trySelect(frames[i].contentDocument)) return true;
                                } catch (_) {}
                            }
                        } catch (_) {}
                        return false;
                    }
                    var ok = trySelect(document);
                    if (window.__cinemaForceAutoPlay) {
                        setTimeout(window.__cinemaForceAutoPlay, 700);
                        setTimeout(window.__cinemaForceAutoPlay, 2000);
                    }
                    return ok;
                })();
                """.trimIndent()
            }

            InternalServerKind.DOM_BUTTON -> {
                val quotedActionId = JSONObject.quote(server.actionKey)
                val quotedLabel = JSONObject.quote(server.name.trim())
                """
                (function() {
                    function triggerClick(el) {
                        try { el.scrollIntoView({ block: 'center' }); } catch (_) {}
                        try { el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true })); } catch (_) {}
                        try { el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true })); } catch (_) {}
                        try { el.click(); } catch (_) {}
                    }
                    function tryDoc(doc) {
                        if (!doc) return false;
                        try {
                            var el = doc.querySelector('[data-cinema-srv-id=' + $quotedActionId + ']');
                            if (el) {
                                triggerClick(el);
                                return true;
                            }
                            // Fallback: match exact text inside visible clickable elements
                            var target = $quotedLabel.toLowerCase();
                            var candidates = doc.querySelectorAll('button, [role="button"], [role="tab"], li, a, div[data-server], div[data-source]');
                            for (var i = 0; i < candidates.length; i++) {
                                var txt = (candidates[i].innerText || candidates[i].textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                                if (txt === target) {
                                    triggerClick(candidates[i]);
                                    return true;
                                }
                            }
                            var frames = doc.querySelectorAll('iframe');
                            for (var f = 0; f < frames.length; f++) {
                                try {
                                    if (frames[f].contentDocument && tryDoc(frames[f].contentDocument)) return true;
                                } catch (_) {}
                            }
                        } catch (_) {}
                        return false;
                    }
                    var ok = tryDoc(document);
                    if (window.__cinemaForceAutoPlay) {
                        setTimeout(window.__cinemaForceAutoPlay, 700);
                        setTimeout(window.__cinemaForceAutoPlay, 2200);
                    }
                    return ok;
                })();
                """.trimIndent()
            }

            InternalServerKind.IFRAME_MIRROR -> ""
        }
    }

    fun parseInternalServersJson(rawJson: String): List<InternalEmbedServer> {
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val actionKey = obj.optString("actionKey").trim()
                    if (id.isBlank() || name.isBlank() || actionKey.isBlank()) continue
                    val kind = when (obj.optString("kind").uppercase()) {
                        "SELECT_OPTION" -> InternalServerKind.SELECT_OPTION
                        "IFRAME_MIRROR" -> InternalServerKind.IFRAME_MIRROR
                        else -> InternalServerKind.DOM_BUTTON
                    }
                    val detail = obj.optString("detail").trim()
                    val isActive = obj.optBoolean("isActive", false)
                    add(
                        InternalEmbedServer(
                            id = id,
                            name = name,
                            kind = kind,
                            actionKey = actionKey,
                            detail = detail,
                            isActive = isActive
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
