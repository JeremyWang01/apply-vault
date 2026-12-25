/* Apply Vault's in-page login form finder.
 *
 * This is deliberately a heuristic field finder, not a selector list.  The
 * approach follows the parts of Chromium's password form parser, Firefox's
 * LoginManagerChild/LoginHelperDOM heuristics and Bitwarden/KeePassXC that
 * work without a cloud service:
 *   - explicit autocomplete tokens and visible labels are the strongest clues;
 *   - type=password is evidence, not proof (show-password toggles change it);
 *   - look for the identifier immediately before a password field;
 *   - username-only steps are only filled when the page also looks like a
 *     login form, because an isolated text field is ambiguous (KeePassXC
 *     makes this an explicit opt-in for the same reason).
 * No values are sent anywhere.  Values only go into same-document inputs.
 */
(function () {
  'use strict';

  if (window.__applyVaultFill) return;

  var MAX_RUN_MS = 10 * 60 * 1000;
  var SUCCESS_TAIL_MS = 1800;
  var MAX_AUTO_OPENS = 3;
  var AUTO_OPEN_WINDOW_MS = 120000;

  function norm(s) { return String(s || '').replace(/\s+/g, ' ').trim(); }
  function lower(s) { return norm(s).toLowerCase(); }

  function isVisible(el) {
    if (!el || el.disabled || el.readOnly || el.hidden) return false;
    try {
      if (el.getAttribute('aria-hidden') === 'true') return false;
      var n = el, i = 0;
      while (n && i++ < 30) {
        if (n.nodeType === 1 && (n.hasAttribute('inert') || n.hidden)) return false;
        n = n.parentElement || (n.getRootNode && n.getRootNode().host) || null;
      }
      var st = window.getComputedStyle(el);
      if (st.display === 'none' || st.visibility === 'hidden' || st.visibility === 'collapse') return false;
      var r = el.getBoundingClientRect();
      if (r.width < 1 || r.height < 1) return false;
      if (el.getClientRects && el.getClientRects().length === 0) return false;
      return true;
    } catch (e) { return false; }
  }

  function getById(root, id) {
    try {
      if (root && root.getElementById) return root.getElementById(id);
      if (root && root.querySelector) return root.querySelector('#' + String(id).replace(/([^\w-])/g, '\\$1'));
    } catch (e) {}
    return null;
  }

  function labelText(el) {
    var parts = [];
    try {
      if (el.labels) for (var i = 0; i < el.labels.length; i++) parts.push(el.labels[i].innerText || el.labels[i].textContent || '');
    } catch (e) {}
    try { if (el.getAttribute('aria-label')) parts.push(el.getAttribute('aria-label')); } catch (e) {}

    try {
      var lb = el.getAttribute('aria-labelledby');
      var root = el.getRootNode && el.getRootNode();
      if (lb) lb.split(/\s+/).forEach(function (id) {
        var t = getById(root, id);
        if (t) parts.push(t.innerText || t.textContent || '');
      });
    } catch (e) {}

    // aria-describedby is often an instruction such as "Must be at least 8
    // characters", but sometimes sites put the actual label there.  Keep it
    // at lower confidence by appending it last.
    try {
      var db = el.getAttribute('aria-describedby');
      var ro = el.getRootNode && el.getRootNode();
      if (db) db.split(/\s+/).forEach(function (id) {
        var t = getById(ro, id);
        if (t) parts.push(t.innerText || t.textContent || '');
      });
    } catch (e) {}

    try {
      var lab = el.closest && el.closest('label');
      if (lab) parts.push(lab.innerText || lab.textContent || '');
    } catch (e) {}
    return norm(parts.join(' '));
  }

  function fieldInfo(el) {
    var tag = (el.tagName || '').toLowerCase();
    var type = (el.getAttribute('type') || (tag === 'textarea' ? 'textarea' : 'text')).toLowerCase();
    var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
    var tokens = ac.split(/\s+/);
    var hasAc = function (name) { return tokens.indexOf(name) >= 0; };
    var id = el.id || '', name = el.name || '', className = typeof el.className === 'string' ? el.className : '';
    var label = labelText(el);
    var placeholder = norm(el.getAttribute('placeholder') || '');
    var title = norm(el.getAttribute('title') || '');
    var visibleHint = lower(label + ' ' + placeholder + ' ' + title);
    var techHint = lower(id + ' ' + name + ' ' + className);
    var hint = lower(visibleHint + ' ' + techHint + ' ' + ac.replace(/-/g, ' '));
    var s = {password: 0, newpassword: 0, otp: 0, email: 0, username: 0, appid: 0, answer: 0, other: 0};

    if (hasAc('current-password')) s.password += 110;
    // autocomplete="new-password" is usually a signup field, but some login
    // pages use it on their ordinary password box (UC Application does).
    // If the visible label simply says Password (without new/confirm/create),
    // treat the token as weak evidence for the *current* password instead of
    // vetoing the whole sign-in form.  The page's Sign in heading/button and
    // the other field labels still decide.
    if (hasAc('new-password')) {
      if (/(new|confirm|repeat|re-?enter|re-?type|create|choose|verify|更新|重新|確認|确认)/i.test(visibleHint)) s.newpassword += 120;
      else if (/(password|passwd|pwd|密码|密碼)/i.test(visibleHint)) s.password += 30;
      else s.newpassword += 80;
    }
    if (hasAc('one-time-code')) s.otp += 140;
    if (hasAc('username')) s.username += 55;
    if (hasAc('email')) s.email += 55;

    // Visible words are stronger than machine-generated name/id values.
    if (/(new\s*password|create\s*(a\s*)?password|choose\s*(a\s*)?password|confirm\s*(your\s*)?password|re-?enter|re-?type|repeat\s*(your\s*)?password|verify\s*password|新密码|新密碼|确认密码|確認密碼|重复密码|再次输入)/i.test(visibleHint)) s.newpassword += 140;
    if (/(one[- ]?time|verification\s*code|verify\s*code|security\s*code|confirmation\s*code|sms\s*code|email\s*code|two[- ]?factor|2fa|authenticator|验证码|驗證碼|一次性|动态码)/i.test(visibleHint)) s.otp += 120;
    if (/(e-?mail|邮箱|郵箱|電郵|电子邮件)/i.test(visibleHint)) s.email += 100;
    if (/(user\s*name|username|user\s*id|userid|login\s*(id|name|identifier)|account\s*(id|name)|net\s*id|onyen|campuswide\s*id|ucid|screen\s*name|用户名|用戶名|帳號|账号)/i.test(visibleHint)) s.username += 95;
    if (/(application\s*(id|number|no\.?)|applicant\s*(id|number)|app\s*(id|number)|student\s*(id|number|no\.?)|university\s*id|ucas\s*(personal\s*)?id|personal\s*(id|number|identifier)|candidate\s*(id|number)|customer\s*(id|number)|reference\s*(id|number)|portal\s*(id|number)|学号|學號|申请号|申请编号|申請編號|候选人编号|考生号)/i.test(visibleHint)) s.appid += 125;
    if (/(date\s*of\s*birth|birth\s*(date|city)|city\s*of\s*birth|place\s*of\s*birth|\bdob\b|\bhkid\b|passport\s*(number|no)|security\s*answer|mother.*maiden|出生|出生地|出生日期|身分證|身份证|护照)/i.test(visibleHint)) s.answer += 110;
    if (/(password|passwd|passcode|pwd|密码|密碼|passwort|contraseñ?a|contrasena|parola)/i.test(visibleHint)) s.password += 80;

    if (/(e-?mail|邮箱)/i.test(techHint)) s.email += 28;
    if (/(username|userid|user_id|login.?id|login.?name|account.?name)/i.test(techHint)) s.username += 28;
    if (/(application.?id|application.?number|application.?no|applicant.?id|student.?id|student.?number|university.?id|ucas.?id|candidate.?number|personal.?id)/i.test(techHint)) s.appid += 28;
    if (/(password|passwd|pwd)/i.test(techHint)) s.password += 22;
    if (/(captcha|otp|one.?time|sms.?code|verification.?code)/i.test(techHint)) s.otp += 90;
    // "company" is intentionally not in this list: an email input's example
    // placeholder is commonly "name@company.com" (UCL's B2C page does this).
    if (/(search|newsletter|subscribe|coupon|promo|first.?name|last.?name|family.?name|given.?name|phone|mobile|postal|zip|country|organi[sz]ation|job.?title|message|comment|subject|quantity)/i.test(visibleHint)) s.other += 220;

    if (type === 'password') s.password += 18;
    if (type === 'email') s.email += 35;
    if (type === 'search') s.other += 45;

    var kind = 'text', best = 24;
    var order = ['newpassword', 'otp', 'appid', 'answer', 'email', 'username', 'password', 'other'];
    for (var i = 0; i < order.length; i++) {
      var k = order[i];
      if (s[k] > best) { best = s[k]; kind = k; }
    }
    // A bare text box is only a weak username candidate.  It is useful as
    // Chromium's "text input immediately before the password" fallback when
    // there is no label, but must not trigger username-only filling alone.
    if (kind === 'text') best = s.username;
    return {el: el, tag: tag, type: type, ac: ac, id: id, name: name, label: label,
      placeholder: placeholder, title: title, hint: hint, kind: kind, score: best};
  }

  function answerKey(s) {
    return lower(s).replace(/[\s_\-:：*（）()\[\]【】.?,，。\\/]+/g, '');
  }

  function answerValue(info, payload) {
    var list = payload && payload.answers;
    if (!Array.isArray(list)) return '';
    var key = answerKey([info.label, info.placeholder, info.title].join(' '));
    var key2 = answerKey([info.label, info.placeholder].join(' '));
    for (var i = 0; i < list.length; i++) {
      var a = list[i] || {};
      var lk = answerKey(a.label || '');
      if (lk.length < 2) continue;
      if (lk === key || lk === key2 || (key.indexOf(lk) >= 0 && lk.length >= 3) ||
          (key2.indexOf(lk) >= 0 && lk.length >= 3)) {
        return String(a.value == null ? '' : a.value);
      }
    }
    return '';
  }

  function collectRoots() {
    var docs = [], seenDocs = [], roots = [], seenRoots = [];
    function addDoc(d) {
      if (!d || seenDocs.indexOf(d) >= 0) return;
      seenDocs.push(d); docs.push(d);
      try {
        var frames = d.querySelectorAll('iframe, frame');
        for (var i = 0; i < frames.length; i++) {
          var fd = null;
          try { fd = frames[i].contentDocument; } catch (e) {}
          if (fd) addDoc(fd);
        }
      } catch (e) {}
    }
    addDoc(document);
    for (var di = 0; di < docs.length; di++) {
      var root = docs[di];
      if (seenRoots.indexOf(root) < 0) { seenRoots.push(root); roots.push(root); }
      try {
        var all = root.querySelectorAll('*');
        for (var i = 0; i < all.length; i++) {
          var sr = all[i].shadowRoot;
          if (sr && seenRoots.indexOf(sr) < 0) { seenRoots.push(sr); roots.push(sr); }
        }
      } catch (e) {}
    }
    return roots;
  }

  function isCandidateType(type) {
    return type === 'text' || type === 'email' || type === 'tel' || type === 'number' ||
      type === 'password' || type === 'search' || type === '';
  }

  function scanFields(payload) {
    var roots = collectRoots(), out = [], seen = [];
    for (var ri = 0; ri < roots.length; ri++) {
      var list;
      try { list = roots[ri].querySelectorAll('input'); } catch (e) { continue; }
      for (var i = 0; i < list.length; i++) {
        var el = list[i];
        if (seen.indexOf(el) >= 0) continue;
        seen.push(el);
        var type = (el.getAttribute('type') || 'text').toLowerCase();
        if (!isCandidateType(type) || !isVisible(el)) continue;
        var info = fieldInfo(el);
        if (info.kind !== 'password' && info.kind !== 'newpassword' && info.kind !== 'otp') {
          var av = answerValue(info, payload);
          if (av && info.kind !== 'email' && info.kind !== 'username' && info.kind !== 'appid') {
            info.kind = 'answer';
            info.score = Math.max(info.score, 120);
          }
        }
        out.push(info);
      }
    }
    return out;
  }

  function commonAncestor(a, b) {
    var n = a;
    for (var i = 0; i < 12 && n; i++, n = n.parentElement || (n.getRootNode && n.getRootNode().host)) {
      try { if (n.contains(b)) return n; } catch (e) {}
    }
    return null;
  }

  function regionFor(el) {
    try { if (el.form) return el.form; } catch (e) {}
    var n = el.parentElement, i = 0;
    while (n && i++ < 8) {
      try {
        if (n.querySelector && n.querySelector('button, input[type="submit"], input[type="image"], [role="button"]')) return n;
      } catch (e) {}
      n = n.parentElement;
    }
    try { return el.ownerDocument.body; } catch (e) { return null; }
  }

  function contextOf(scope) {
    var out = {login: 0, negative: 0, text: '', buttons: ''};
    if (!scope) return out;
    try { out.text = lower(scope.innerText || scope.textContent || '').slice(0, 12000); } catch (e) {}
    var b = [];
    try {
      var bs = scope.querySelectorAll('button, input[type="submit"], input[type="image"], [role="button"]');
      for (var i = 0; i < bs.length; i++) {
        var be = bs[i];
        if (!isVisible(be)) continue;
        b.push(norm(be.innerText || be.value || be.getAttribute('aria-label') || ''));
      }
    } catch (e) {}
    out.buttons = lower(b.join(' | '));
    var t = out.text, bt = out.buttons;
    if (/(sign\s*in|sign-in|signin|log\s*in|login|log\s*on|登入|登錄|登录|進入帳戶|进入账户)/i.test(bt)) out.login += 45;
    if (/(sign\s*in|sign-in|signin|log\s*in|login|log\s*on|登入|登錄|登录)/i.test(t)) out.login += 15;
    if (/(forgot|reset\s*(your\s*)?password|trouble\s*signing\s*in|無法登入|忘记密码|忘記密碼)/i.test(t)) out.login += 8;
    if (/(next|continue|contrinue|繼續|继续|下一步)/i.test(bt)) out.login += 16;
    if (/(sign\s*up|signup|register|create\s*(an?\s*)?account|建立帳戶|注册|註冊)/i.test(bt)) out.negative += 140;
    if (/(newsletter|subscribe|订阅|訂閱|search)/i.test(bt)) out.negative += 120;
    if (/<(h1|h2|h3|legend)\b[^>]*>[^<]*(create\s*(an?\s*)?account|sign\s*up|register)/i.test(scope.innerHTML || '')) out.negative += 60;
    if (/(reset\s*(your\s*)?password|forgot\s*password|change\s*(your\s*)?password|update\s*(your\s*)?password|set\s*(a\s*)?new\s*password|new\s*password)/i.test(t)) out.negative += 35;
    return out;
  }

  function addContext(pair, scope) {
    var c = contextOf(scope);
    pair.score += c.login - c.negative;
    return pair;
  }

  function hasNewPasswordInScope(fields, scope) {
    for (var i = 0; i < fields.length; i++) {
      if (fields[i].kind !== 'newpassword') continue;
      if (scope && scope.contains && scope.contains(fields[i].el)) return true;
    }
    return false;
  }

  function roleLabel(info) {
    if (info.kind === 'email') return '邮箱';
    if (info.kind === 'username') return '用户名';
    if (info.kind === 'appid') return '申请号/学号';
    if (info.kind === 'answer') return info.answerLabel || answerLabel(info);
    if (info.kind === 'password') return '密码';
    return '账号';
  }

  function answerLabel(info) {
    var l = norm(info.label || info.placeholder || info.title || '').replace(/[：:\s]+$/, '');
    return l.length > 36 ? l.slice(0, 36) : (l || '补充信息');
  }

  function valueFor(info, payload) {
    var u = String(payload.username || ''), e = String(payload.email || ''), x = String(payload.extra || '');
    if (info.kind === 'email') return e || u || '';
    if (info.kind === 'username') return u || e || '';
    if (info.kind === 'appid') return x; // never put an email into an application/student ID box
    if (info.kind === 'answer') return answerValue(info, payload);
    if (info.kind === 'text') return u || e || '';
    return '';
  }

  function sameValue(a, b) {
    return String(a == null ? '' : a).trim().toLowerCase() === String(b == null ? '' : b).trim().toLowerCase();
  }

  function canFill(el, value) {
    if (!el || value === '') return false;
    if (el.value === '') return true;
    return sameValue(el.value, value);
  }

  function setValue(el, value) {
    if (!el || value === '') return false;
    if (sameValue(el.value, value)) return true;
    try {
      var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
      if (desc && desc.set) desc.set.call(el, value); else el.value = value;
    } catch (e) {
      try { el.value = value; } catch (e2) { return false; }
    }
    try { el.dispatchEvent(new Event('input', {bubbles: true})); } catch (e) {}
    try { el.dispatchEvent(new Event('change', {bubbles: true})); } catch (e) {}
    // Do not dispatch blur.  A few portals (HKU is one) uppercase the username
    // in a blur handler; firing a synthetic blur made the previous version
    // think its own successful write had failed.
    return el.value !== '';
  }

  function pairScore(u, p, scope, fields) {
    if (u.el === p.el) return -9999;
    if (u.el.ownerDocument !== p.el.ownerDocument) return -9999;
    var uf = null, pf = null;
    try { uf = u.el.form; pf = p.el.form; } catch (e) {}
    if (uf && pf && uf !== pf) return -9999;
    if (scope && hasNewPasswordInScope(fields, scope)) return -9999;
    var s = 0;
    if (u.kind === 'email') s += 38;
    else if (u.kind === 'username') s += 42;
    else if (u.kind === 'appid') s += 38;
    else if (u.kind === 'answer') s += 25;
    else if (u.kind === 'text') s += 2;
    else s -= 100;
    if (u.ac.indexOf('username') >= 0 || u.ac.indexOf('email') >= 0) s += 20;
    if (p.ac.indexOf('current-password') >= 0) s += 35;
    if (u.el.form && p.el.form && u.el.form === p.el.form) s += 55;
    else if (scope && scope.contains(u.el) && scope.contains(p.el)) s += 8;
    try {
      if ((u.el.compareDocumentPosition(p.el) & Node.DOCUMENT_POSITION_FOLLOWING) !== 0) s += 18;
      else s -= 25;
    } catch (e) {}
    if (u.kind === 'text' && !/(email|user|login|account|id)/i.test(u.hint)) s -= 25;
    return addContext({score: s}, scope).score;
  }

  function uniqueTop(pairs) {
    if (!pairs.length) return null;
    pairs.sort(function (a, b) { return b.score - a.score; });
    var top = pairs[0];
    for (var i = 1; i < pairs.length; i++) {
      if (pairs[i].p.el === top.p.el && pairs[i].u.el === top.u.el) continue;
      if (pairs[i].score >= top.score - 8) return null; // two plausible forms: don't guess
      break;
    }
    return top;
  }

  function fillPair(top, payload) {
    var uv = valueFor(top.u, payload);
    var pv = String(payload.password || '');
    if (!uv) return {state: 'partial', detail: '缺少' + roleLabel(top.u) + '，请先在保险箱里补充'};
    if (!pv) return {state: 'partial', detail: '缺少密码，请先在保险箱里补充'};
    if (!canFill(top.u.el, uv) || !canFill(top.p.el, pv)) {
      return {state: 'blocked', detail: '登录框已有其他内容，为避免覆盖没有填写'};
    }
    var okU = setValue(top.u.el, uv), okP = setValue(top.p.el, pv);
    if (okU && okP) {
      return {state: 'ok', detail: roleLabel(top.u) + '和密码',
        filled: [{el: top.u.el, value: uv}, {el: top.p.el, value: pv}]};
    }
    if (okU || okP) return {state: 'partial', detail: '已填入部分内容，请手动补全另一个输入框'};
    return {state: 'partial', detail: '输入框没有接受自动填入'};
  }

  function fillExtras(fields, payload, scope) {
    var extras = [];
    for (var i = 0; i < fields.length; i++) {
      if (fields[i].kind !== 'appid' && fields[i].kind !== 'answer') continue;
      extras.push(fields[i]);
    }
    if (!extras.length) return null;
    if (hasNewPasswordInScope(fields, scope)) return null;
    var c = contextOf(scope);
    if (c.negative > 0 && c.login < c.negative) return null;
    if (c.login < 10) return null;
    // Only extras (application/student ID or explicitly stored answer) are
    // present.  That is the shape of UCLA's Application ID + City of Birth
    // login, not a normal password form.
    var filled = [], missing = [], existed = [];
    for (var j = 0; j < extras.length; j++) {
      var f = extras[j], v = valueFor(f, payload);
      if (!v) { missing.push(roleLabel(f)); continue; }
      if (!canFill(f.el, v)) { existed.push(roleLabel(f)); continue; }
      if (setValue(f.el, v)) filled.push({el: f.el, value: v});
    }
    if (missing.length) return {state: 'partial', detail: '缺少' + missing.join('、') + '，请先在保险箱里补充'};
    if (existed.length) return {state: 'blocked', detail: '登录框已有其他内容，为避免覆盖没有填写'};
    if (filled.length) {
      return {state: 'ok', detail: filled.map(function (x) {
        var f = extras.filter(function (y) { return y.el === x.el; })[0];
        return roleLabel(f);
      }).join('、'), filled: filled};
    }
    return null;
  }

  function fillIdentityStep(fields, payload) {
    var choices = [], pws = [];
    for (var i = 0; i < fields.length; i++) {
      var f = fields[i];
      if (f.kind === 'password') { pws.push(f); continue; }
      if (f.kind === 'newpassword' || f.kind === 'otp' || f.kind === 'other') continue;
      if (f.type === 'search') continue;
      var scope = regionFor(f.el);
      if (hasNewPasswordInScope(fields, scope)) continue;
      var c = contextOf(scope);
      var v = valueFor(f, payload);
      if (!v) continue;
      var q = 0;
      if (f.kind === 'email') q += 48;
      else if (f.kind === 'username') q += 45;
      else if (f.kind === 'appid') q += 40;
      else if (f.kind === 'answer') q += 34;
      else if (f.kind === 'text') q += 12;
      else continue;
      if (f.ac.indexOf('username') >= 0 || f.ac.indexOf('email') >= 0) q += 20;
      if (f.type === 'email') q += 10;
      q += c.login - c.negative;
      if (f.kind === 'text' && !c.login) q -= 30;
      choices.push({score: q, f: f, c: c, scope: scope});
    }
    choices.sort(function (a, b) { return b.score - a.score; });
    if (!choices.length || choices[0].score < 52) return null;
    if (choices.length > 1 && choices[1].score >= choices[0].score - 8 &&
        choices[1].f.el !== choices[0].f.el) return {state: 'blocked', detail: '识别到多个可能的账号输入框，请手动选择'};
    if (pws.length) return null;
    var top = choices[0], v = valueFor(top.f, payload);
    if (!canFill(top.f.el, v)) return {state: 'blocked', detail: '登录框已有其他内容，为避免覆盖没有填写'};
    if (!setValue(top.f.el, v)) return {state: 'partial', detail: '账号输入框没有接受自动填入'};
    return {state: 'step', detail: roleLabel(top.f), filled: [{el: top.f.el, value: v}]};
  }

  function fillPasswordOnly(fields, payload) {
    var pws = [];
    for (var i = 0; i < fields.length; i++) {
      var f = fields[i];
      if (f.kind === 'password') {
        if (f.type === 'password' || f.ac.indexOf('current-password') >= 0) pws.push(f);
      }
    }
    if (!pws.length) return null;
    if (fields.some(function (x) { return x.kind === 'newpassword'; })) return null;
    var one = pws.length === 1 ? pws[0] : null;
    if (!one) return {state: 'blocked', detail: '有多个密码框，无法确定该填哪一个'};
    var scope = regionFor(one.el);
    var c = contextOf(scope);
    if (hasNewPasswordInScope(fields, scope)) return null;
    if (c.login < 25 || c.negative >= c.login) return null;
    var v = String(payload.password || '');
    if (!v) return {state: 'partial', detail: '缺少密码，请先在保险箱里补充'};
    if (!canFill(one.el, v)) return {state: 'blocked', detail: '登录框已有其他内容，为避免覆盖没有填写'};
    if (!setValue(one.el, v)) return {state: 'partial', detail: '密码框没有接受自动填入'};
    return {state: 'ok', detail: '密码', filled: [{el: one.el, value: v}]};
  }

  function scanOutcome(fields, payload) {
    if (!fields.length) return {state: 'none'};
    // Never fill an OTP / email-code / authenticator step.  The code itself is
    // not a credential we store, and filling an email box on such a page would
    // look like we tried to automate a second factor.
    if (fields.some(function (f) { return f.kind === 'otp'; })) {
      return {state: 'blocked', detail: '这是验证码/两步验证步骤，自动填不会代替你输入验证码'};
    }
    var pws = fields.filter(function (f) { return f.kind === 'password'; });
    var ids = fields.filter(function (f) {
      return f.kind === 'email' || f.kind === 'username' || f.kind === 'appid' ||
        f.kind === 'answer' || f.kind === 'text';
    });

    // Build candidate pairs.  We deliberately only look at identifiers before
    // a password, mirroring Firefox's search-backwards and Chromium's
    // "preceding text input" base heuristic.
    var pairs = [];
    for (var pi = 0; pi < pws.length; pi++) {
      var p = pws[pi];
      if (p.el.readOnly || p.el.disabled) continue;
      for (var ui = 0; ui < ids.length; ui++) {
        var u = ids[ui];
        var f1 = null, f2 = null;
        try { f1 = u.el.form; f2 = p.el.form; } catch (e) {}
        if (f1 && f2 && f1 !== f2) continue;
        var scope = (f1 && f2 && f1 === f2) ? f1 : commonAncestor(u.el, p.el);
        if (!scope) continue;
        var sc = pairScore(u, p, scope, fields);
        if (sc <= -9000) continue;
        pairs.push({score: sc, u: u, p: p, scope: scope});
      }
    }
    pairs = pairs.filter(function (x) { return x.score > 10; });
    var top = uniqueTop(pairs);
    if (top && top.score >= 65) {
      var res = fillPair(top, payload);
      if (res && res.state) return res;
    }
    if (pairs.length && !top) return {state: 'blocked', detail: '有多个同样可信的登录表单，无法确定该填哪一个'};

    var hasPrimaryIdentity = fields.some(function (f) {
      return f.kind === 'email' || f.kind === 'username' || f.kind === 'text';
    });
    if (!pws.length && !hasPrimaryIdentity) {
      var extra = fillExtras(fields, payload, regionFor((fields.filter(function (f) {
        return f.kind === 'appid' || f.kind === 'answer';
      })[0] || fields[0]).el));
      if (extra) return extra;
    }

    var step = fillIdentityStep(fields, payload);
    if (step) return step;

    var ponly = fillPasswordOnly(fields, payload);
    if (ponly) return ponly;

    return {state: 'none'};
  }

  function accessibleName(el) {
    var t = '';
    // Use what the user actually sees before aria-label. Some sites have stale
    // or wrong aria-labels: UF's VISIT & EVENTS link is labelled "Check Status
    // Link". Trusting aria-label first sent the browser to the wrong page.
    try { t = el.innerText || el.textContent || ''; } catch (e) {}
    if (!norm(t)) { try { t = el.value || ''; } catch (e) {} }
    if (!norm(t)) { try { t = el.getAttribute('aria-label') || el.getAttribute('title') || ''; } catch (e) {} }
    return norm(t);
  }

  function hostAllowed(host, list) {
    host = String(host || '').toLowerCase();
    for (var i = 0; i < (list || []).length; i++) {
      var d = String(list[i] || '').toLowerCase();
      if (d && (host === d || host.slice(-(d.length + 1)) === '.' + d)) return true;
    }
    return false;
  }

  function findLoginEntries(payload) {
    var roots = collectRoots(), out = [], seen = [];
    var strong = /(sign\s*in|sign-in|signin|log\s*in|login|log\s*on|applicant\s*(portal|login)|application\s*portal\s*login|my\s*(application\s*)?status|check\s*(your\s*)?(application\s*)?status|my\s*application|申请状态|申請狀態|申请门户|申請門戶|登录|登入|登錄)/i;
    var negative = /(sign\s*up|signup|register|create\s*(an?\s*)?account|forgot|reset|new\s*account|apply\s*now|start\s*(an?\s*)?application|new\s*application|request\s*information|subscribe|newsletter|contact|privacy|help|support|faq|about|set\s*up|learn\s*more|more\s*info|如何|帮助|關於|关于|注册|註冊|创建账号|建立帳戶|忘记密码)/i;
    for (var ri = 0; ri < roots.length; ri++) {
      var list;
      try { list = roots[ri].querySelectorAll('a[href], button, [role="button"], [role="link"], [role="tab"], input[type="button"], input[type="submit"]'); }
      catch (e) { continue; }
      for (var i = 0; i < list.length; i++) {
        var el = list[i];
        if (seen.indexOf(el) >= 0) continue;
        seen.push(el);
        var visible = isVisible(el);
        if (el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
        var name = accessibleName(el);
        if (!name || name.length > 80) continue;
        if (!strong.test(name) || negative.test(name)) continue;
        var tag = (el.tagName || '').toLowerCase();
        var tp = (el.getAttribute('type') || '').toLowerCase();
        var form = el.form || (el.closest && el.closest('form'));
        if (tag === 'input' && (tp === 'submit' || tp === 'image')) continue;
        if (tag === 'button' && form && (!tp || tp === 'submit')) continue;
        if (form) {
          try {
            var formFields = form.querySelectorAll('input[type="password"], input[type="email"]');
            var visibleCredentialField = false;
            for (var fi = 0; fi < formFields.length; fi++) {
              if (isVisible(formFields[fi])) { visibleCredentialField = true; break; }
            }
            if (visibleCredentialField) continue;
          } catch (e) {}
        }
        var href = '';
        var inMain = false, inChrome = false;
        try {
          inMain = !!(el.closest && el.closest('main, [role="main"], article, [role="article"]'));
          inChrome = !!(el.closest && el.closest('header, nav, [role="navigation"], footer'));
        } catch (e) {}
        if (tag === 'a') {
          href = el.getAttribute('href') || '';
          if (!href || href.charAt(0) === '#') continue;
          try {
            var u = new URL(href, location.href);
            if (u.protocol !== 'https:' && u.protocol !== 'http:') continue;
            if (!hostAllowed(u.hostname, payload.domains)) continue;
            // A nav tab pointing at this same page is not an entry; clicking
            // it just reloads. UCI has an "Applicant Portal" self-link next to
            // the real "Log into Your Applicant Portal" link.
            if (u.origin === location.origin && u.pathname === location.pathname &&
                u.search === location.search) continue;
            href = u.href;
          } catch (e) { continue; }
        } else if (!visible) {
          // A hidden button could be a modal opener we cannot resolve safely.
          // Hidden anchors are different: their destination is in the DOM and
          // can be followed without guessing. Coalition's Member Portal Login
          // lives inside its closed mobile menu.
          continue;
        }
        out.push({el: el, name: name, href: href, tag: tag, hidden: !visible, inMain: inMain, inChrome: inChrome});
      }
    }
    out.forEach(function (e) {
      var n = lower(e.name), r = null;
      var score = e.hidden ? -100 : 0;
      if (/^(sign\s*in|signin|sign-in|log\s*in|login|log\s*on|登入|登錄|登录)$/i.test(e.name)) score += 25;
      if (/(application|applicant|member)\s*(portal|login)|portal\s*login|my\s*(application\s*)?status|check\s*(application\s*)?status/i.test(n)) score += 20;
      // The page's content CTA is a safer target than a header/nav link; the
      // latter is often a legacy path that redirects back to the same page.
      if (e.inMain) score += 15;
      if (e.inChrome) score -= 25;
      if (e.tag === 'button' || e.tag === 'input' || /button|primary|cta/.test(e.el.className || '')) score += 6;
      if (!e.hidden) {
        try {
          r = e.el.getBoundingClientRect();
          // The main login button is normally much larger than a header link.
          // This picks APPLICATION PORTAL LOGIN over the smaller legacy
          // Applicant Login link on UCLA, which redirects back to itself.
          score += Math.min(40, Math.log10(1 + r.width * r.height) * 5);
        } catch (err) {}
      }
      e.rank = score;
    });
    out.sort(function (a, b) { return b.rank - a.rank; });
    return out;
  }

  function autoOpenAttempts() {
    var a = [];
    try {
      a = JSON.parse(sessionStorage.getItem('__av_autoopen_v1') || '[]');
      var now = Date.now();
      a = a.filter(function (x) { return x && now - x.t < AUTO_OPEN_WINDOW_MS; });
    } catch (e) {}
    return a;
  }

  function recordAutoOpen(e) {
    try {
      var a = autoOpenAttempts();
      a.push({t: Date.now(), href: location.href, name: e.name, tag: e.tag});
      sessionStorage.setItem('__av_autoopen_v1', JSON.stringify(a));
    } catch (err) {}
  }

  function maybeOpenEntry(rt) {
    if (rt.userInteracted) return false;
    if (rt.autoOpened && Date.now() - rt.autoOpenAt < 2600) return false;
    var entries = findLoginEntries(rt.payload);
    if (!entries.length) return false;
    var attempts = autoOpenAttempts();
    if (attempts.length >= MAX_AUTO_OPENS) return false;
    // A "Choose your login method" screen is a question for the user, not a
    // form to guess. UCL has three visually identical buttons for staff,
    // UCAS/DfE applicants, and postgraduate applicants. Stop there; after the
    // user picks one, the normal login-field finder resumes automatically.
    var mainKeys = [];
    entries.forEach(function (e) {
      if (e.hidden || !e.inMain) return;
      // "Sign In" and "Login to MyEd" are the same destination on Edinburgh;
      // one href means one choice, not an applicant-type menu.
      var k = e.href ? 'href|' + e.href : e.tag + '|' + e.name;
      if (mainKeys.indexOf(k) < 0) mainKeys.push(k);
    });
    if (mainKeys.length >= 2) {
      rt.entryBlocked = true;
      report(rt, 'blocked', '页面有多个登录入口，请先点选正确的登录方式');
      return false;
    }
    var here = location.href;
    entries.forEach(function (e) {
      e.tries = attempts.filter(function (a) {
        return a.href === here && a.name === e.name && (a.tag || '') === e.tag;
      }).length;
    });
    // Prefer a candidate this page has not tried, then the strongest CTA. If
    // the first link loops back to the same page (UCLA's old Applicant Login
    // does), the next pass chooses APPLICATION PORTAL LOGIN instead.
    entries.sort(function (a, b) {
      return (a.tries - b.tries) || (b.rank - a.rank);
    });
    var e = entries[0];
    if (e.tries >= 2) return false;
    rt.autoOpened = true;
    rt.autoOpenAt = Date.now();
    rt.autoOpenCount = (rt.autoOpenCount || 0) + 1;
    recordAutoOpen(e);
    report(rt, 'opening', e.name);
    try {
      // Some admission sites put target="_blank" on their Login link. Android
      // WebView is configured without multi-window support, so a synthetic
      // click can be swallowed instead of navigating this browser. Follow a
      // known same-origin HTTPS href directly; only JS-button menus need click.
      if (e.tag === 'a' && e.href) location.href = e.href;
      else e.el.click();
    } catch (err) {}
    return true;
  }

  function report(rt, state, detail, force) {
    var d = detail || '';
    if (!force && rt.lastReport === state + '\n' + d) return;
    rt.lastReport = state + '\n' + d;
    window.__avFillState = {state: state, detail: d, at: Date.now(), token: rt.token || ''};
    try {
      if (window.AndroidBrowser && window.AndroidBrowser.reportFill) {
        window.AndroidBrowser.reportFill(state, d, String(rt.token || ''));
      }
    } catch (e) {}
  }

  function finishStability(rt) {
    if (!rt.success || !rt.filled) return null;
    for (var i = 0; i < rt.filled.length; i++) {
      var f = rt.filled[i];
      if (!f.el || !f.el.isConnected || !f.el.value) return false;
    }
    return true;
  }

  function drive(rt) {
    if (rt.stopped) return;
    var now = Date.now();
    var loading = document.readyState === 'loading';
    if (now - rt.started > MAX_RUN_MS) { stopRun(rt); report(rt, 'notfound', ''); return; }
    // Some portals (PolyU, CityU) keep the HTML parser in "loading" because
    // an image/stream never ends even though the visible page is usable. Use
    // the normal readiness signal, then a fallback after 3.5 seconds.
    if (!rt.readyAt && (document.readyState !== 'loading' || now - rt.started > 3500)) rt.readyAt = now;
    // readyAt (with its 3.5s fallback) is only permission to try an entry link.
    // "The page has settled" must use the real readyState, otherwise a slow
    // portal gets a premature "not found" while its HTML is still loading.
    if (!loading && !rt.settledAt) rt.settledAt = now;

    if (rt.success) {
      var stable = finishStability(rt);
      if (stable === false) {
        // A framework replaced or cleared its inputs shortly after the fill.
        // Retry only while this document is still the same one.
        rt.success = false; rt.filled = null; rt.stableAt = 0;
      } else {
        if (!rt.stableAt) rt.stableAt = now;
        if (now - rt.stableAt >= SUCCESS_TAIL_MS) { stopRun(rt); return; }
        return;
      }
    }

    var fields = scanFields(rt.payload);
    var outcome = scanOutcome(fields, rt.payload);
    if (outcome.state === 'ok') {
      rt.success = true; rt.filled = outcome.filled || []; rt.stableAt = 0;
      report(rt, 'ok', outcome.detail, true);
      return;
    }
    if (outcome.state === 'step' || outcome.state === 'partial' || outcome.state === 'blocked') {
      report(rt, outcome.state, outcome.detail, outcome.state === 'step');
      rt.emptySince = now;
      return;
    }
    if (fields.length === 0 || outcome.state === 'none') {
      if (!rt.emptySince) rt.emptySince = rt.started;
      // Only attempt an entry CTA after the page has settled and has had no
      // visible credential fields for a moment. A clear sign-in link is not
      // a submit button; the sessionStorage attempt ledger prevents loops.
      var blockingFields = fields.some(function (f) {
        return f.kind === 'password' || f.kind === 'newpassword' || f.kind === 'otp';
      });
      if (!blockingFields && rt.readyAt && now - rt.readyAt > 350 &&
          now - rt.emptySince > 900) maybeOpenEntry(rt);
      var recentOpen = rt.autoOpenAt && now - rt.autoOpenAt < 8000;
      if (loading) {
        if (now - rt.started > 6000 && !rt.loadingReported) {
          rt.loadingReported = true;
          report(rt, 'loading', '');
        }
      } else if (now - rt.started > 18000 && rt.settledAt &&
                 now - rt.settledAt > 8000 && !rt.notfoundReported &&
                 !rt.entryBlocked && !recentOpen) {
        rt.notfoundReported = true;
        report(rt, 'notfound', '');
      }
    } else {
      rt.emptySince = now;
    }
  }

  function stopRun(rt) {
    rt.stopped = true;
    try { if (rt.timer) clearInterval(rt.timer); } catch (e) {}
    try { if (rt.wake) clearTimeout(rt.wake); } catch (e) {}
    try { if (rt.observe) rt.observe.disconnect(); } catch (e) {}
    rt.timer = rt.wake = rt.observe = null;
    if (window.__avRuntime === rt) window.__avRuntime = null;
  }

  window.__applyVaultFill = function (payloadJson) {
    var payload;
    try { payload = typeof payloadJson === 'string' ? JSON.parse(payloadJson) : payloadJson; }
    catch (e) { return; }
    if (!payload) return;
    if (window.__avRuntime) stopRun(window.__avRuntime);

    var rt = {payload: payload, token: payload.token || '', started: Date.now(), lastReport: '',
      success: false, filled: null, stableAt: 0, autoOpened: false, emptySince: 0,
      autoOpenAt: 0, autoOpenCount: 0, readyAt: document.readyState === 'loading' ? 0 : Date.now(),
      settledAt: document.readyState === 'loading' ? 0 : Date.now(),
      loadingReported: false, notfoundReported: false,
      userInteracted: !!window.__avUserInteracted, stopped: false};
    window.__avRuntime = rt;
    window.__avFillState = {state: 'searching', detail: '', at: Date.now(), token: rt.token};
    // Use a plain timer wrapper rather than a named function to keep the
    // closure small and avoid relying on Promise/microtask timing.
    rt.wake = setTimeout(function () { rt.wake = null; drive(rt); }, 200);
    rt.timer = setInterval(function () { drive(rt); }, 600);

    rt.schedule = function () {
      if (rt.stopped) return;
      if (rt.wake) return;
      rt.wake = setTimeout(function () { rt.wake = null; drive(rt); }, 140);
    };
    try {
      rt.observe = new MutationObserver(function () { rt.schedule(); });
      rt.observe.observe(document.documentElement || document, {
        subtree: true, childList: true,
        attributes: true,
        attributeFilter: ['type', 'autocomplete', 'aria-label', 'aria-labelledby', 'placeholder', 'hidden', 'style', 'class', 'disabled', 'readonly', 'name', 'id']
      });
    } catch (e) {}

    if (!window.__avWindowHooks) {
      window.__avWindowHooks = true;
      try {
        window.addEventListener('pageshow', function () { if (window.__avRuntime) window.__avRuntime.schedule(); });
        window.addEventListener('hashchange', function () { if (window.__avRuntime) window.__avRuntime.schedule(); });
        window.addEventListener('popstate', function () { if (window.__avRuntime) window.__avRuntime.schedule(); });
        // Genuine user interaction cancels an automatic navigation click.
        ['pointerdown', 'keydown', 'touchstart'].forEach(function (ev) {
          window.addEventListener(ev, function (e) {
            if (e && e.isTrusted) {
              window.__avUserInteracted = true;
              if (window.__avRuntime) window.__avRuntime.userInteracted = true;
            }
          }, true);
        });
      } catch (e) {}
    }
    drive(rt);
  };

  window.__applyVaultStop = function () {
    if (window.__avRuntime) stopRun(window.__avRuntime);
    window.__avFillState = {state: 'stopped', detail: '', at: Date.now()};
  };

  // Harmless diagnostics for the repository's headless browser fixtures. It
  // exposes field semantics (never values or the payload).
  window.__avInspect = function (payload) {
    return scanFields(payload || {}).map(function (f) {
      return {kind: f.kind, score: f.score, type: f.type, label: f.label,
        placeholder: f.placeholder, ac: f.ac, hint: f.hint.slice(0, 240)};
    });
  };
})();
