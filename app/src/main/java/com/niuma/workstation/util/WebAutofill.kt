package com.niuma.workstation.util

import org.json.JSONObject

/**
 * 生成在 WebView 当前页面填充账号密码的 JS。
 * 只在用户主动点击某个已保存账号时执行，不自动读取页面密码。
 */
object WebAutofill {

    fun fillScript(username: String, password: String): String {
        val userJson = JSONObject.quote(username)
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

                var password = document.querySelector('input[type="password"]');
                var userSelectors = [
                    'input[autocomplete="username"]',
                    'input[name*="user" i]',
                    'input[name*="account" i]',
                    'input[name*="login" i]',
                    'input[id*="user" i]',
                    'input[id*="account" i]',
                    'input[type="email"]',
                    'input[type="tel"]',
                    'input:not([type="password"])'
                ];
                var username = null;
                for (var i = 0; i < userSelectors.length && !username; i++) {
                    var nodes = document.querySelectorAll(userSelectors[i]);
                    for (var j = 0; j < nodes.length; j++) {
                        var node = nodes[j];
                        if (node.offsetParent !== null && !node.disabled && !node.readOnly) {
                            username = node;
                            break;
                        }
                    }
                }

                var okUser = setNativeValue(username, $userJson);
                var okPass = setNativeValue(password, $passJson);
                return okUser && okPass;
            })();
        """.trimIndent()
    }

    /** 读取当前页面可见登录框中的账号密码，供用户主动点击“保存密码”时使用。 */
    fun extractScript(): String = """
        (function() {
            function visible(el) {
                return el && el.offsetParent !== null && !el.disabled && !el.readOnly;
            }
            var password = document.querySelector('input[type="password"]');
            if (!visible(password)) return { username: '', password: '' };

            var selectors = [
                'input[autocomplete="username"]',
                'input[name*="user" i]',
                'input[name*="account" i]',
                'input[name*="login" i]',
                'input[id*="user" i]',
                'input[id*="account" i]',
                'input[type="email"]',
                'input[type="tel"]',
                'input:not([type="password"])'
            ];
            var username = null;
            for (var i = 0; i < selectors.length && !username; i++) {
                var nodes = document.querySelectorAll(selectors[i]);
                for (var j = 0; j < nodes.length; j++) {
                    if (visible(nodes[j])) { username = nodes[j]; break; }
                }
            }
            return {
                username: username ? username.value : '',
                password: password ? password.value : ''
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

            function findUsername(password) {
                var form = password ? password.closest('form') : null;
                var root = form || document;
                var selectors = [
                    'input[autocomplete="username"]',
                    'input[name*="user" i]',
                    'input[name*="account" i]',
                    'input[name*="login" i]',
                    'input[type="email"]',
                    'input[type="tel"]',
                    'input:not([type="password"])'
                ];
                for (var s = 0; s < selectors.length; s++) {
                    var nodes = root.querySelectorAll(selectors[s]);
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        if (el !== password && el.type !== 'hidden' && el.value) return el;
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
