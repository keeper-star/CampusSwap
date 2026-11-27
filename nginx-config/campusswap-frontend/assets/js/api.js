/* ============================================================
   CampusSwap — API 访问层
   契约来源：后端 Utils/Result.java
   - 统一返回体 { success, errorMsg, data, total }，success === true 视为成功
   - 分页接口 data 是数组，total 在顶层
   - 鉴权：Authorization: Bearer <token>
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

  /* 后端字段 -> 页面通用字段（avatarUrl -> avatar, studentNo -> username） */
  function normalizeUser(user) {
    if (!user) return null;
    var u = {};
    Object.keys(user).forEach(function (k) {
      if (k !== 'token') u[k] = user[k];
    });
    u.avatar = user.avatar || user.avatarUrl || '';
    u.username = user.username || user.studentNo || '';
    return u;
  }

  /* ---------------- 会话 ---------------- */
  var session = {
    get token() { return localStorage.getItem(TOKEN_KEY) || ''; },
    get user() {
      try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null'); }
      catch (e) { return null; }
    },
    isLoggedIn: function () { return !!this.token; },
    set: function (auth) {
      // auth = 后端 data：{ token, id, studentNo, nickname, avatarUrl, ... }
      localStorage.setItem(TOKEN_KEY, auth.token || auth.accessToken || '');
      var user = normalizeUser(auth.user || auth);
      auth.user = user; // 兼容调用方读取 auth.user
      localStorage.setItem(USER_KEY, JSON.stringify(user));
      return user;
    },
    setUser: function (user) {
      var normalized = normalizeUser(user);
      localStorage.setItem(USER_KEY, JSON.stringify(normalized));
      return normalized;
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
        // 后端未登录时返回 HTTP 200 + 空体 + 无 Content-Type
        if (res.status === 200 && !ctype && session.token) {
          throw new ApiError(401, '登录已过期，请重新登录', 401);
        }
        // 典型场景：nginx 502/504 返回 HTML，说明后端没起来
        var netErr = new Error('NETWORK');
        netErr.network = true;
        throw netErr;
      }
      return res.json().then(function (json) {
        if (!json || typeof json.success === 'undefined') {
          // Spring Boot 默认错误体 {timestamp,status,error,path}（404/405 等），不是 Result
          if (json && json.status) {
            throw new ApiError(json.status, '接口异常（HTTP ' + json.status + '）：' + (json.error || json.path || ''), json.status);
          }
          throw new ApiError(res.status, '接口响应格式不正确', res.status);
        }
        if (!json.success) {
          throw new ApiError(null, json.errorMsg || '操作失败', res.status);
        }
        var data = json.data;
        if (Array.isArray(data)) {
          // 列表接口：data 是数组、total 在顶层；补齐页面读取的 records/total
          var listQuery = opts.query || {};
          var listSize = Number(listQuery.size) || data.length || 1;
          data.records = data;
          data.total = json.total == null ? data.length : json.total;
          data.current = Number(listQuery.page) || 1;
          data.size = listSize;
          data.pages = Math.max(1, Math.ceil(data.total / listSize));
        }
        return data;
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
    // mock.js 缺失时不要停留在演示模式，否则会抛 "Cannot read properties of undefined"
    if (isMock() && !window.CampusMock) setMock(false, '');
    if (isMock()) {
      return Promise.resolve(window.CampusMock.handle(method, path, opts));
    }
    return rawRequest(method, path, opts).catch(function (err) {
      if (err instanceof ApiError) throw err;
      if (cfg.autoMock && window.CampusMock && (err.network || err.name === 'AbortError')) {
        setMock(true, '后端不可用，已切换到演示数据');
        return window.CampusMock.handle(method, path, opts);
      }
      throw err;
    });
  }

  /* 登录态失效统一处理 */
  function handleAuthError(err, redirect) {
    if (err && (err.code === 401 || err.status === 401)) {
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
