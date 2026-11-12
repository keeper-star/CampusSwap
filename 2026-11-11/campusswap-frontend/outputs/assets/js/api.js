/* ============================================================
   CampusSwap — API 访问层
   契约来源：Apifox 导出（openapi 3.0.3）
   - 统一返回体 { code, message, data }，code === 0 视为成功
   - 鉴权：Authorization: Bearer <accessToken>
   - 后端不可用时自动降级到 mock（可在个人中心关闭）
   ============================================================ */
(function () {
  'use strict';

  var cfg = Object.assign(
    { apiBase: '/api/v1', autoMock: true },
    window.CAMPUSSWAP_CONFIG || {}
  );

  var TOKEN_KEY = 'cs_token';
  var USER_KEY = 'cs_user';
  var MOCK_KEY = 'cs_mock_mode';

  function ApiError(code, message, status) {
    this.name = 'ApiError';
    this.code = code;
    this.message = message || '请求失败';
    this.status = status || 0;
  }
  ApiError.prototype = Object.create(Error.prototype);

  /* ---------------- 会话 ---------------- */
  var session = {
    get token() { return localStorage.getItem(TOKEN_KEY) || ''; },
    get user() {
      try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null'); }
      catch (e) { return null; }
    },
    isLoggedIn: function () { return !!this.token; },
    set: function (auth) {
      // auth = { accessToken, tokenType, expiresIn, user }
      localStorage.setItem(TOKEN_KEY, auth.accessToken);
      localStorage.setItem(USER_KEY, JSON.stringify(auth.user || null));
      return auth.user;
    },
    setUser: function (user) {
      localStorage.setItem(USER_KEY, JSON.stringify(user || null));
    },
    clear: function () {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    }
  };

  /* ---------------- mock 模式 ---------------- */
  var listeners = [];

  function isMock() {
    return localStorage.getItem(MOCK_KEY) === '1';
  }

  function setMock(on, reason) {
    var changed = isMock() !== !!on;
    localStorage.setItem(MOCK_KEY, on ? '1' : '0');
    if (changed) {
      listeners.forEach(function (fn) {
        try { fn(!!on, reason || ''); } catch (e) { /* ignore */ }
      });
    }
  }

  function onMockChange(fn) { listeners.push(fn); }

  function buildUrl(path, query) {
    var url = cfg.apiBase.replace(/\/$/, '') + path;
    if (query) {
      var usp = new URLSearchParams();
      Object.keys(query).forEach(function (k) {
        var v = query[k];
        if (v !== undefined && v !== null && v !== '') usp.append(k, v);
      });
      var qs = usp.toString();
      if (qs) url += (url.indexOf('?') >= 0 ? '&' : '?') + qs;
    }
    return url;
  }

  /* ---------------- 真实请求 ---------------- */
  function rawRequest(method, path, opts) {
    opts = opts || {};
    var headers = {};
    var body;
    var token = session.token;

    if (token) headers['Authorization'] = 'Bearer ' + token;

    if (opts.form) {
      body = opts.form; // FormData，浏览器自动带 boundary
    } else if (opts.body !== undefined) {
      headers['Content-Type'] = 'application/json; charset=utf-8';
      body = JSON.stringify(opts.body);
    }

    var controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
    var timer = controller ? setTimeout(function () { controller.abort(); }, 8000) : null;

    return fetch(buildUrl(path, opts.query), {
      method: method,
      headers: headers,
      body: body,
      signal: controller ? controller.signal : undefined
    }).then(function (res) {
      if (timer) clearTimeout(timer);
      var ctype = res.headers.get('content-type') || '';
      if (ctype.indexOf('application/json') === -1) {
        // 典型场景：nginx 502/504 返回 HTML，说明后端没起来
        var netErr = new Error('NETWORK');
        netErr.network = true;
        throw netErr;
      }
      return res.json().then(function (json) {
        if (!json || typeof json.code === 'undefined') {
          var bad = new Error('响应格式不正确');
          bad.network = true;
          throw bad;
        }
        if (json.code !== 0) {
          throw new ApiError(json.code, json.message, res.status);
        }
        return json.data;
      });
    }, function (err) {
      if (timer) clearTimeout(timer);
      var e = new Error('NETWORK');
      e.network = true;
      throw e;
    });
  }

  /* ---------------- 对外统一入口 ---------------- */
  function api(method, path, opts) {
    opts = opts || {};
    if (isMock()) {
      return Promise.resolve(window.CampusMock.handle(method, path, opts));
    }
    return rawRequest(method, path, opts).catch(function (err) {
      if (err instanceof ApiError) throw err;
      if (cfg.autoMock && (err.network || err.name === 'AbortError')) {
        setMock(true, '后端不可用，已切换到演示数据');
        return window.CampusMock.handle(method, path, opts);
      }
      throw err;
    });
  }

  /* 登录态失效统一处理 */
  function handleAuthError(err, redirect) {
    if (err && err.code === 40101) {
      session.clear();
      if (redirect !== false) {
        var back = encodeURIComponent(location.hash || '#/home');
        location.hash = '#/login?redirect=' + back;
      }
      return true;
    }
    return false;
  }

  window.CS = {
    cfg: cfg,
    api: api,
    ApiError: ApiError,
    session: session,
    isMock: isMock,
    setMock: setMock,
    onMockChange: onMockChange,
    handleAuthError: handleAuthError
  };
})();
