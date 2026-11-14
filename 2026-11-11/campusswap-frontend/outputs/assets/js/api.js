/* ============================================================
   CampusSwap — API 访问层（对接实际后端）
   统一响应体：{ success: Boolean, errorMsg: String, data: Object, total: Long }
   - success === true 视为成功，data 为业务数据
   - success === false 时用 errorMsg 作为错误文案
   - 分页接口 data 是列表、total 是总数（apiPage 统一封装）
   - 鉴权：Authorization: Bearer <token>
   ============================================================ */
(function () {
  'use strict';

  var cfg = Object.assign({ apiBase: '/api/v1' }, window.CAMPUSSWAP_CONFIG || {});

  var TOKEN_KEY = 'cs_token';
  var USER_KEY = 'cs_user';

  function ApiError(code, message, status) {
    this.name = 'ApiError';
    this.code = code || 0;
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
      // auth = 后端 data：{ token, id, studentNo, nickname, ... }
      localStorage.setItem(TOKEN_KEY, auth.token || '');
      var user = normalizeUser(auth);
      localStorage.setItem(USER_KEY, JSON.stringify(user));
      return user;
    },
    setUser: function (user) {
      localStorage.setItem(USER_KEY, JSON.stringify(normalizeUser(user)));
      return normalizeUser(user);
    },
    clear: function () {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    }
  };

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

  /* ---------------- 真实请求：返回完整响应体 ---------------- */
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
        // 后端对无效/过期 token 的处理是 HTTP 200 + 空响应体（无 Content-Type）。
        // 本地有 token 却拿到这种响应，说明会话已失效，清缓存并回登录页。
        if (res.status === 200 && !ctype && session.token) {
          throw new ApiError(401, '登录已过期，请重新登录', 401);
        }
        // 典型场景：nginx 502/504 返回 HTML，说明后端没起来
        throw new ApiError(res.status, '接口未就绪（HTTP ' + res.status + '），请确认后端服务已启动', res.status);
      }
      return res.json().then(function (json) {
        if (!json || typeof json.success === 'undefined') {
          throw new ApiError(res.status, '接口响应格式不正确', res.status);
        }
        if (res.status < 200 || res.status >= 300) {
          throw new ApiError(res.status, json.errorMsg || ('接口异常（HTTP ' + res.status + '）'), res.status);
        }
        if (!json.success) {
          throw new ApiError(res.status, json.errorMsg || '操作失败', res.status);
        }
        return json;
      });
    }).catch(function (err) {
      if (timer) clearTimeout(timer);
      if (err instanceof ApiError) throw err;
      if (err && err.name === 'AbortError') {
        throw new ApiError(0, '请求超时，请稍后重试', 0);
      }
      throw new ApiError(0, '接口未就绪，无法连接后端服务', 0);
    });
  }

  /* 返回 data */
  function api(method, path, opts) {
    return rawRequest(method, path, opts).then(function (body) {
      return body.data;
    });
  }

  /* 分页接口：data 是列表、total 是总数 */
  function apiPage(method, path, opts) {
    var size = (opts && opts.query && Number(opts.query.size)) || 20;
    var current = (opts && opts.query && Number(opts.query.page)) || 1;
    return rawRequest(method, path, opts).then(function (body) {
      var records = Array.isArray(body.data) ? body.data : [];
      var total = Number(body.total || 0);
      return {
        records: records,
        total: total,
        current: current,
        size: size,
        pages: Math.max(1, Math.ceil(total / size))
      };
    });
  }

  /* 登录态失效统一处理（后端无业务码，按 HTTP 401 或文案判断） */
  function handleAuthError(err, redirect) {
    if (!err) return false;
    var isAuth = err.status === 401 ||
      /未登录|登录已过期|token/i.test(err.message || '');
    if (!isAuth) return false;
    session.clear();
    if (redirect !== false) {
      var back = encodeURIComponent(location.hash || '#/home');
      location.hash = '#/login?redirect=' + back;
    }
    return true;
  }

  window.CS = {
    cfg: cfg,
    api: api,
    apiPage: apiPage,
    ApiError: ApiError,
    session: session,
    normalizeUser: normalizeUser,
    handleAuthError: handleAuthError
  };
})();
