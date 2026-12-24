package com.niuma.workstation.util

import org.json.JSONObject

/**
 * 生成在 WebView 当前页面填充账号/密码的 JS。
 * 只在用户主动点击某个已保存凭据时执行，不自动读取页面密码。
 *
 * 兼容两类站点：
 * 1. 用户名 + 密码；
 * 2. 只有访问密码，没有用户名输入框。
 */
object WebAutofill {

    fun fillScript(username: String, password: String): String {
        // 空用户名不能序列化成 ""，否则可能误填到搜索框或验证码框。
        val userLiteral = if (username.isBlank()) "null" else JSONObject.quote(username)
        val passJson = JSONObject.quote(password)

        return """
            (function() {
                function setNativeValue(el, value) {
                    if (!el) return false;
                    el.focus();
                    var proto = el.tagName === 'TEXTAREA'
                        ? window.HTMLTextAreaElement.prototype
                        : window.HTMLInputElement.prototype;
                    var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (setter && setter.set) {
                        setter.set.call(el, value);
                    } else {
                        el.value = value;
                    }
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    el.dispatchEvent(new Event('blur', { bubbles: true }));
                    return true;
                }

                function visible(el) {
                    return el && el.offsetParent !== null && !el.disabled && !el.readOnly;
                }

                function findPassword(root) {
                    var nodes = (root || document).querySelectorAll('input[type="password"]');
                    for (var i = 0; i < nodes.length; i++) {
                        if (visible(nodes[i])) return nodes[i];
                    }
                    return nodes[0] || null;
                }

                function isSpecialField(el) {
                    var text = [el.name, el.id, el.autocomplete, el.placeholder]
                        .filter(Boolean).join(' ').toLowerCase();
                    return /search|query|keyword|captcha|verify|otp|code|sms|短信|验证码|搜索/.test(text);
                }

                function findUsername(password) {
                    var form = password ? password.closest('form') : null;
                    var root = form || document;
                    var selectors = [
                        'input[autocomplete="username"]',
                        'input[name*="user" i]',
                        'input[name*="account" i]',
                        'input[name*="login" i]',
                        'input[name*="username" i]',
                        'input[id*="user" i]',
                        'input[id*="account" i]',
                        'input[type="email"]',
                        'input[type="tel"]'
                    ];

                    for (var s = 0; s < selectors.length; s++) {
                        var nodes = root.querySelectorAll(selectors[s]);
                        for (var i = 0; i < nodes.length; i++) {
                            if (visible(nodes[i]) && !isSpecialField(nodes[i])) return nodes[i];
                        }
                    }

                    // 兜底只选择密码框之前的普通文本框，避免把搜索/验证码当成账号。
                    if (password) {
                        var candidates = root.querySelectorAll(
                            'input[type="text"], input:not([type])'
                        );
                        for (var j = 0; j < candidates.length; j++) {
                            var el = candidates[j];
                            if (!visible(el) || isSpecialField(el)) continue;
                            if (password.compareDocumentPosition(el) & Node.DOCUMENT_POSITION_PRECEDING) {
                                return el;
                            }
                        }
                    }
                    return null;
                }

                var password = findPassword(document);
                if (!password) return false;

                if ($userLiteral !== null) {
                    var usernameEl = findUsername(password);
                    if (usernameEl) setNativeValue(usernameEl, $userLiteral);
                }

                // 密码是必填项；没有用户名时，只要密码填充成功即可。
                return setNativeValue(password, $passJson);
            })();
        """.trimIndent()
    }

    /** 读取当前页面可见登录框中的账号密码，供用户主动点击“保存密码”时使用。 */
    fun extractScript(): String = """
        (function() {
            function visible(el) {
                return el && el.offsetParent !== null && !el.disabled && !el.readOnly;
            }

            function isSpecialField(el) {
                var text = [el.name, el.id, el.autocomplete, el.placeholder]
                    .filter(Boolean).join(' ').toLowerCase();
                return /search|query|keyword|captcha|verify|otp|code|sms|短信|验证码|搜索/.test(text);
            }

            function findPassword() {
                var nodes = document.querySelectorAll('input[type="password"]');
                for (var i = 0; i < nodes.length; i++) {
                    if (visible(nodes[i])) return nodes[i];
                }
                return null;
            }

            function findUsername(password) {
                var form = password ? password.closest('form') : null;
                var root = form || document;
                var selectors = [
                    'input[autocomplete="username"]',
                    'input[name*="user" i]',
                    'input[name*="account" i]',
                    'input[name*="login" i]',
                    'input[name*="username" i]',
                    'input[id*="user" i]',
                    'input[id*="account" i]',
                    'input[type="email"]',
                    'input[type="tel"]'
                ];

                for (var s = 0; s < selectors.length; s++) {
                    var nodes = root.querySelectorAll(selectors[s]);
                    for (var i = 0; i < nodes.length; i++) {
                        if (visible(nodes[i]) && !isSpecialField(nodes[i])) return nodes[i];
                    }
                }

                if (password) {
                    var candidates = root.querySelectorAll('input[type="text"], input:not([type])');
                    for (var j = 0; j < candidates.length; j++) {
                        var el = candidates[j];
                        if (!visible(el) || isSpecialField(el)) continue;
                        if (password.compareDocumentPosition(el) & Node.DOCUMENT_POSITION_PRECEDING) {
                            return el;
                        }
                    }
                }
                return null;
            }

            var password = findPassword();
            if (!password) return { username: '', password: '' };
            var username = findUsername(password);
            return {
                username: username ? username.value : '',
                password: password.value
            };
        })();
    """.trimIndent()

    /**
     * 监听登录提交。只有页面存在密码框且用户主动提交时，才把本次输入交给原生保存确认弹窗。
     * 不监听普通输入变化，也不在后台自动上传。
     */
    fun captureInstallScript(): String = """
        (function() {
            if (window.__niumaLoginCaptureInstalled) return;
            window.__niumaLoginCaptureInstalled = true;

            function findPassword() {
                var nodes = document.querySelectorAll('input[type="password"]');
                for (var i = 0; i < nodes.length; i++) {
                    if (nodes[i].offsetParent !== null) return nodes[i];
                }
                return nodes[0] || null;
            }

            function isSpecialField(el) {
                var text = [el.name, el.id, el.autocomplete, el.placeholder]
                    .filter(Boolean).join(' ').toLowerCase();
                return /search|query|keyword|captcha|verify|otp|code|sms|短信|验证码|搜索/.test(text);
            }

            function findUsername(password) {
                var form = password ? password.closest('form') : null;
                var root = form || document;
                var selectors = [
                    'input[autocomplete="username"]',
                    'input[name*="user" i]',
                    'input[name*="account" i]',
                    'input[name*="login" i]',
                    'input[name*="username" i]',
                    'input[id*="user" i]',
                    'input[id*="account" i]',
                    'input[type="email"]',
                    'input[type="tel"]'
                ];
                for (var s = 0; s < selectors.length; s++) {
                    var nodes = root.querySelectorAll(selectors[s]);
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        if (el !== password && el.type !== 'hidden' && !isSpecialField(el) && el.value) return el;
                    }
                }

                if (password) {
                    var candidates = root.querySelectorAll('input[type="text"], input:not([type])');
                    for (var j = 0; j < candidates.length; j++) {
                        var candidate = candidates[j];
                        if (candidate === password || !candidate.value || isSpecialField(candidate)) continue;
                        if (password.compareDocumentPosition(candidate) & Node.DOCUMENT_POSITION_PRECEDING) {
                            return candidate;
                        }
                    }
                }
                return null;
            }

            function report() {
                try {
                    var password = findPassword();
                    if (!password || !password.value || !window.NiumaLoginCapture) return;
                    var username = findUsername(password);
                    window.NiumaLoginCapture.onLoginCaptured(
                        username ? username.value : '',
                        password.value
                    );
                } catch (e) {}
            }

            document.addEventListener('submit', function() { setTimeout(report, 0); }, true);
            document.addEventListener('click', function(event) {
                var target = event.target;
                if (!target || !target.closest) return;
                var button = target.closest('button[type="submit"], input[type="submit"], button');
                if (button) setTimeout(report, 100);
            }, true);
        })();
    """.trimIndent()
}
