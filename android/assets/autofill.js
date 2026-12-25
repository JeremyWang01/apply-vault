(function () {
  'use strict';

  if (window.__applyVaultFill) return;

  function findOne(selector) {
    if (!selector) return null;
    try {
      var list = document.querySelectorAll(selector);
      return list.length ? list[0] : null;
    } catch (e) {
      return null;
    }
  }

  function isVisible(el) {
    if (!el) return false;
    if (el.disabled || el.readOnly) return false;
    try {
      var style = window.getComputedStyle(el);
      if (style.display === 'none' || style.visibility === 'hidden') return false;
      var rect = el.getBoundingClientRect();
      return rect.width > 0 && rect.height > 0;
    } catch (e) {
      return false;
    }
  }

  function setValue(el, value) {
    if (!el || value === undefined || value === null || value === '') return false;
    try {
      var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
      if (desc && desc.set) desc.set.call(el, value); else el.value = value;
    } catch (e) {
      try { el.value = value; } catch (e2) { return false; }
    }
    try { el.focus(); } catch (e) {}
    try { el.dispatchEvent(new Event('input', {bubbles: true})); } catch (e) {}
    try { el.dispatchEvent(new Event('change', {bubbles: true})); } catch (e) {}
    try { el.dispatchEvent(new KeyboardEvent('keyup', {bubbles: true})); } catch (e) {}
    return el.value === value;
  }

  // 只对这三所做过页面核对的学校做精确适配（2026-12 检查）。
  // 其他学校的"打开登录"仍可浏览，但不会自动填。
  var SPEC = {
    ucapp: {
      user: '#loginForm #email, #loginForm input[name="email"], #email',
      pass: '#loginForm #password, #loginForm input[name="password"], #sign-in-modal #password',
      open: '.sign-in-switch'
    },
    commonapp: {
      user: '#loginEmailControl',
      pass: '#loginPasswordControl, input[name="password"][type="password"]',
      open: ''
    },
    kcl: {
      user: '#login-form #Email, #Email',
      pass: '#login-form #Password, #Password',
      open: ''
    }
  };

  window.__applyVaultFill = function (payloadJson) {
    var payload;
    try {
      payload = typeof payloadJson === 'string' ? JSON.parse(payloadJson) : payloadJson;
    } catch (e) { return; }
    if (!payload) return;
    var spec = SPEC[payload.schoolId];
    if (!spec) return;

    if (window.__avFillTimer) {
      clearInterval(window.__avFillTimer);
      window.__avFillTimer = null;
    }

    var tries = 0;
    var openTries = 0;
    var finished = false;

    function finish(state, detail) {
      if (finished) return;
      finished = true;
      if (window.__avFillTimer) clearInterval(window.__avFillTimer);
      window.__avFillTimer = null;
      try {
        if (window.AndroidBrowser && window.AndroidBrowser.reportFill) {
          window.AndroidBrowser.reportFill(state, detail || '');
        }
      } catch (e) {}
    }

    function attempt() {
      tries++;
      var userEl = findOne(spec.user);
      var passEl = findOne(spec.pass);

      // UC 的登录表单默认藏在“Sign in”弹层里；需要先点出弹层。
      if (spec.open && openTries < 10 && (!userEl || !isVisible(userEl) || !passEl || !isVisible(passEl))) {
        var opener = findOne(spec.open);
        if (opener) {
          try { opener.click(); openTries++; } catch (e) {}
        }
      }

      var userVal = payload.email || payload.username || '';
      var uok = userEl && isVisible(userEl) ? setValue(userEl, userVal) : false;
      var pok = passEl && isVisible(passEl) ? setValue(passEl, payload.password || '') : false;

      if (uok && pok) {
        finish('ok', '邮箱和密码');
        return;
      }
      if (tries >= 40) {
        if (uok && !pok) finish('partial', '已填邮箱，但没有找到密码框');
        else if (pok && !uok) finish('partial', '已填密码，但没有找到邮箱框');
        else finish('notfound', '');
      }
    }

    window.__avFillTimer = setInterval(attempt, 500);
    attempt();
  };
})();
