package com.campusconnect.network.authentication

import com.campusconnect.domain.models.PortalConfiguration
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PortalScriptGenerator @Inject constructor() {

    /**
     * Generates a self-contained JavaScript snippet to locate login inputs, populate
     * credentials (including React/Vue controlled inputs), and submit the form.
     * Never logs or exposes credentials outside the validated portal DOM.
     */
    fun buildFillAndSubmitScript(
        config: PortalConfiguration,
        username: String,
        password: String
    ): String {
        val userSelectorJson = Json.encodeToString(config.usernameFieldIdentifier)
        val passSelectorJson = Json.encodeToString(config.passwordFieldIdentifier)
        val submitSelectorJson = Json.encodeToString(config.submitButtonIdentifier ?: "")
        val usernameJson = Json.encodeToString(username)
        val passwordJson = Json.encodeToString(password)
        val hiddenFieldsJson = Json.encodeToString(config.hiddenFields + config.additionalParameters)

        return """
            (function() {
                function findField(selectorOrName, fallbacks) {
                    var el = null;
                    if (selectorOrName && selectorOrName.length > 0) {
                        try { el = document.querySelector(selectorOrName); } catch (e) {}
                        if (!el) el = document.getElementById(selectorOrName);
                        if (!el) el = document.getElementsByName(selectorOrName)[0];
                    }
                    if (!el && fallbacks) {
                        for (var i = 0; i < fallbacks.length; i++) {
                            try { el = document.querySelector(fallbacks[i]); } catch (e) {}
                            if (el) break;
                        }
                    }
                    return el;
                }

                function setNativeValue(element, value) {
                    var valueSetter = Object.getOwnPropertyDescriptor(element, 'value');
                    var prototype = Object.getPrototypeOf(element);
                    var protoSetter = Object.getOwnPropertyDescriptor(prototype, 'value');
                    if (protoSetter && protoSetter.set && valueSetter !== protoSetter) {
                        protoSetter.set.call(element, value);
                    } else {
                        element.value = value;
                    }
                    element.dispatchEvent(new Event('input', { bubbles: true }));
                    element.dispatchEvent(new Event('change', { bubbles: true }));
                }

                var userEl = findField($userSelectorJson, [
                    'input[name="username"]',
                    'input[name="user"]',
                    'input[name="userid"]',
                    'input[name="email"]',
                    'input[type="email"]',
                    'input[type="text"]'
                ]);
                var passEl = findField($passSelectorJson, [
                    'input[type="password"]',
                    'input[name="password"]',
                    'input[name="passwd"]'
                ]);

                if (!userEl || !passEl) {
                    return JSON.stringify({ status: 'FORM_NOT_FOUND' });
                }

                setNativeValue(userEl, $usernameJson);
                setNativeValue(passEl, $passwordJson);

                var extra = $hiddenFieldsJson;
                for (var key in extra) {
                    if (extra.hasOwnProperty(key)) {
                        var hEl = document.getElementsByName(key)[0] || document.getElementById(key);
                        if (hEl) setNativeValue(hEl, extra[key]);
                    }
                }

                var submitEl = findField($submitSelectorJson, [
                    'button[type="submit"]',
                    'input[type="submit"]',
                    '#loginbutton',
                    'button[name="Submit"]',
                    'button'
                ]);

                if (submitEl) {
                    submitEl.click();
                    return JSON.stringify({ status: 'SUBMITTED_BUTTON' });
                }

                if (passEl.form) {
                    passEl.form.submit();
                    return JSON.stringify({ status: 'SUBMITTED_FORM' });
                }

                return JSON.stringify({ status: 'SUBMIT_CONTROL_NOT_FOUND' });
            })();
        """.trimIndent()
    }

    /**
     * Evaluates the current page text and URL against configured portal detection rules.
     */
    fun buildInspectOutcomeScript(config: PortalConfiguration): String {
        val successUrls = Json.encodeToString(config.successUrlPatterns)
        val successTexts = Json.encodeToString(config.successTextPatterns)
        val invalidCreds = Json.encodeToString(config.invalidCredentialsPatterns)
        val sessionActive = Json.encodeToString(config.sessionActivePatterns)
        val failureTexts = Json.encodeToString(config.failureTextPatterns)

        return """
            (function() {
                var url = (window.location.href || '').toLowerCase();
                var text = ((document.body && document.body.innerText) || '').toLowerCase();
                var hasPasswordInput = !!document.querySelector('input[type="password"]');

                function matchesAny(haystack, patterns) {
                    for (var i = 0; i < patterns.length; i++) {
                        var p = (patterns[i] || '').toLowerCase();
                        if (p.length > 0 && haystack.indexOf(p) !== -1) return patterns[i];
                    }
                    return null;
                }

                var invalidMatch = matchesAny(text, $invalidCreds);
                if (invalidMatch) {
                    return JSON.stringify({ outcome: 'INVALID_CREDENTIALS', match: invalidMatch });
                }

                var sessionMatch = matchesAny(text, $sessionActive);
                if (sessionMatch) {
                    return JSON.stringify({ outcome: 'SESSION_ACTIVE', match: sessionMatch });
                }

                var failureMatch = matchesAny(text, $failureTexts);
                if (failureMatch) {
                    return JSON.stringify({ outcome: 'FAILURE_TEXT', match: failureMatch });
                }

                var successUrlMatch = matchesAny(url, $successUrls);
                var successTextMatch = matchesAny(text, $successTexts);
                if (successUrlMatch || successTextMatch) {
                    return JSON.stringify({ outcome: 'LIKELY_SUCCESS', match: successUrlMatch || successTextMatch });
                }

                return JSON.stringify({ outcome: hasPasswordInput ? 'LOGIN_PAGE_PRESENT' : 'UNKNOWN', match: '' });
            })();
        """.trimIndent()
    }
}
