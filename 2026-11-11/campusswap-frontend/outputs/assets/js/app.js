/* ============================================================
   CampusSwap — 单页应用（原生 JS，无需构建）
   路由：hash 路由，入口 #/home
   ============================================================ */
(function () {
  'use strict';

  var CS = window.CS;
  var app = document.getElementById('app');
  var toastRoot = document.getElementById('toastRoot');
  var modalRoot = document.getElementById('modalRoot');

  var state = {
    categories: [],
    homeFilters: null,
    homePage: null,
    loadingCats: false
  };

  /* ---------------- 通用工具 ---------------- */
  function esc(s) {
    return String(s == null ? '' : s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function $(sel, root) { return (root || document).querySelector(sel); }
  function $$(sel, root) { return Array.prototype.slice.call((root || document).querySelectorAll(sel)); }

  function money(n) {
    if (n === null || n === undefined || n === '') return '—';
    var num = Number(n);
    var s = num.toFixed(2);
    if (s.slice(-3) === '.00') s = s.slice(0, -3);
    return s.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  }

  function timeAgo(iso) {
    if (!iso) return '';
    var t = new Date(iso).getTime();
    if (isNaN(t)) return '';
    var diff = Date.now() - t;
    if (diff < 60000) return '刚刚';
    if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
    if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前';
    if (diff < 7 * 86400000) return Math.floor(diff / 86400000) + ' 天前';
    var d = new Date(iso);
    return (d.getMonth() + 1) + '月' + d.getDate() + '日';
  }

  function dateTime(iso) {
    if (!iso) return '—';
    var d = new Date(iso);
    if (isNaN(d.getTime())) return '—';
    return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) + ' ' +
      pad(d.getHours()) + ':' + pad(d.getMinutes());
  }

  function pad(n) { return n < 10 ? '0' + n : '' + n; }

  function remainMinutes(iso) {
    var t = new Date(iso).getTime();
    if (isNaN(t)) return 0;
    return Math.max(0, Math.round((t - Date.now()) / 60000));
  }

  var CONDITION = {
    BRAND_NEW: '全新未拆',
    LIKE_NEW: '九成新',
    GOOD: '七成新',
    FAIR: '五成新'
  };
  var CONDITION_DESC = {
    BRAND_NEW: '未使用 / 未拆封',
    LIKE_NEW: '几乎无使用痕迹',
    GOOD: '正常使用痕迹',
    FAIR: '明显使用痕迹'
  };
  var TRADE = { MEETUP: '面交', DELIVERY: '校内送达' };
  var ITEM_STATUS = { ON_SALE: '在售', OFF_SHELF: '已下架', SOLD: '已售出' };
  var ORDER_STATUS = {
    PENDING_PAYMENT: '待支付',
    PAID: '待收货',
    COMPLETED: '已完成',
    CANCELLED: '已取消'
  };
  var ORDER_PILL = {
    PENDING_PAYMENT: 'pill-pending',
    PAID: 'pill-paid',
    COMPLETED: 'pill-done',
    CANCELLED: 'pill-cancel'
  };
  var CAT_ICON = {
    '数码电子': '📱', '图书教材': '📚', '运动户外': '🏸',
    '宿舍家居': '🛋️', '服饰鞋包': '👕', '其他闲置': '✨'
  };

  function catIcon(name) { return CAT_ICON[name] || '◈'; }

  function avatarHTML(user, size) {
    var cls = 'avatar' + (size ? ' avatar-' + size : '');
    if (user && user.avatar) {
      return '<span class="' + cls + '"><img src="' + esc(user.avatar) + '" alt=""></span>';
    }
    var name = (user && (user.nickname || user.username)) || '游';
    return '<span class="' + cls + '">' + esc(name.slice(0, 1)) + '</span>';
  }

  function coverHTML(src) {
    if (!src) return '<div class="card-media no-img"></div>';
    return '<img src="' + esc(src) + '" alt="" loading="lazy" ' +
      'onerror="this.onerror=null;this.parentNode.classList.add(\'no-img\');this.remove()">';
  }

  function toast(msg, type) {
    var el = document.createElement('div');
    el.className = 'toast' + (type ? ' ' + type : '');
    el.textContent = msg;
    toastRoot.appendChild(el);
    setTimeout(function () {
      el.style.opacity = '0';
      el.style.transition = 'opacity .2s';
      setTimeout(function () { el.remove(); }, 220);
    }, 2400);
  }

  function openModal(html) {
    modalRoot.innerHTML = '<div class="modal-mask" data-action="close-modal"></div>' +
      '<div class="modal" role="dialog" aria-modal="true">' + html + '</div>';
    modalRoot.classList.add('open');
  }

  function closeModal() {
    modalRoot.classList.remove('open');
    modalRoot.innerHTML = '';
  }

  function errorText(err) {
    if (!err) return '操作失败';
    if (err.message) return err.message;
    return '网络异常，请稍后再试';
  }

  /* ---------------- 会话与顶栏 ---------------- */
  function currentUser() { return CS.session.user; }

  function requireLogin() {
    if (CS.session.isLoggedIn()) return true;
    var back = encodeURIComponent(location.hash || '#/home');
    location.hash = '#/login?redirect=' + back;
    return false;
  }

  function updateChrome(activeKey) {
    $$('#nav a, #tabbar a').forEach(function (a) {
      a.classList.toggle('active', a.getAttribute('data-nav') === activeKey);
    });
    var user = currentUser();
    var avatar = $('#navAvatar');
    var nameEl = $('#navUserName');
    if (avatar) {
      avatar.outerHTML = avatarHTML(user, 'sm').replace('class="avatar avatar-sm"', 'class="avatar avatar-sm" id="navAvatar"');
    }
    if (nameEl) nameEl.textContent = user ? (user.nickname || user.username) : '登录';
    var chip = $('#navUser');
    if (chip) chip.setAttribute('href', user ? '#/me' : '#/login');
    var logoutBtn = $('#navLogout');
    if (logoutBtn) logoutBtn.hidden = !user;
  }

  /* ---------------- 路由 ---------------- */
  var ROUTES = [
    { re: /^\/home\/?$/, view: viewHome, nav: 'home' },
    { re: /^\/item\/([^/]+)\/?$/, view: viewItem, nav: 'home' },
    { re: /^\/publish\/?$/, view: viewPublish, nav: 'publish', auth: true },
    { re: /^\/my-items\/?$/, view: viewMyItems, nav: 'my-items', auth: true },
    { re: /^\/orders\/?$/, view: viewOrders, nav: 'orders', auth: true },
    { re: /^\/messages(\/[^/]+)?\/?$/, view: viewMessages, nav: 'messages', auth: true },
    { re: /^\/me\/?$/, view: viewMe, nav: 'me', auth: true },
    { re: /^\/favorites\/?$/, view: viewFavorites, nav: 'me', auth: true },
    { re: /^\/login\/?$/, view: viewLogin, nav: '' },
    { re: /^\/admin\/?$/, view: viewAdmin, nav: '' }
  ];

  function parseHash() {
    var raw = (location.hash || '#/home').replace(/^#/, '');
    var qi = raw.indexOf('?');
    var path = qi >= 0 ? raw.slice(0, qi) : raw;
    var queryStr = qi >= 0 ? raw.slice(qi + 1) : '';
    var query = {};
    new URLSearchParams(queryStr).forEach(function (v, k) { query[k] = v; });
    if (!path) path = '/home';
    return { path: path, query: query };
  }

  function navigate(hash) {
    if (location.hash === hash) render();
    else location.hash = hash;
  }

  function render() {
    var p = parseHash();
    var matched = null;
    var params = null;
    for (var i = 0; i < ROUTES.length; i++) {
      var m = p.path.match(ROUTES[i].re);
      if (m) { matched = ROUTES[i]; params = m; break; }
    }

    if (!matched) {
      app.innerHTML = emptyHTML('🧭', '页面不存在', '这个地址没有对应的页面，回首页逛逛吧。', '#/home', '回到首页');
      updateChrome('');
      return;
    }

    if (matched.auth && !CS.session.isLoggedIn()) {
      location.hash = '#/login?redirect=' + encodeURIComponent(location.hash || '#/home');
      return;
    }

    updateChrome(matched.nav);
    app.innerHTML = '';
    try {
      matched.view(app, { query: p.query, path: p.path, params: params });
    } catch (e) {
      app.innerHTML = emptyHTML('⚠️', '页面渲染失败', errorText(e), '#/home', '回到首页');
    }
    window.scrollTo({ top: 0, behavior: 'auto' });
  }

  /* ---------------- 公共片段 ---------------- */
  function emptyHTML(emoji, title, desc, href, btn) {
    return '<div class="empty">' +
      '<span class="emoji">' + emoji + '</span>' +
      '<h3>' + esc(title) + '</h3>' +
      '<p class="small">' + esc(desc || '') + '</p>' +
      (href ? '<div style="margin-top:16px"><a class="btn btn-soft btn-sm" href="' + href + '">' + esc(btn || '去看看') + '</a></div>' : '') +
      '</div>';
  }

  function skeletonHTML(n) {
    var out = '<div class="skeleton-grid">';
    for (var i = 0; i < (n || 8); i++) out += '<div class="skeleton"></div>';
    return out + '</div>';
  }

  function itemCardHTML(it) {
    var statusBadge = it.status !== 'ON_SALE'
      ? '<span class="badge ' + (it.status === 'SOLD' ? 'badge-sold' : 'badge-off') + '">' + ITEM_STATUS[it.status] + '</span>'
      : '<span class="badge badge-cond">' + CONDITION[it.condition] + '</span>';
    return '<article class="card">' +
      '<a class="card-media" href="#/item/' + esc(it.id) + '">' + coverHTML(it.cover) + statusBadge + '</a>' +
      '<div class="card-body">' +
        '<h3 class="card-title"><a href="#/item/' + esc(it.id) + '">' + esc(it.title) + '</a></h3>' +
        '<div class="card-price"><span class="price"><small>¥</small>' + money(it.price) + '</span>' +
          (it.originalPrice ? '<span class="price-origin">¥' + money(it.originalPrice) + '</span>' : '') +
        '</div>' +
        '<div class="card-meta"><span>' + esc(it.campus || '校内') + '</span><span class="dot-sep">·</span>' +
          '<span>' + (TRADE[it.tradeType] || '面交') + '</span><span class="dot-sep">·</span>' +
          '<span>' + timeAgo(it.createdAt) + '</span></div>' +
        '<div class="card-seller">' + avatarHTML({ nickname: it.sellerNickname, avatar: it.sellerAvatar }, 'sm') +
          '<span>' + esc(it.sellerNickname) + '</span>' +
          '<span style="margin-left:auto">♡ ' + (it.favoriteCount || 0) + '</span></div>' +
      '</div>' +
    '</article>';
  }

  function paginationHTML(pg) {
    if (!pg || pg.pages <= 1) return '';
    var cur = pg.current;
    var pages = pg.pages;
    var out = '<div class="pagination">';
    out += '<button data-page="' + (cur - 1) + '" ' + (cur <= 1 ? 'disabled' : '') + '>上一页</button>';
    var start = Math.max(1, cur - 2);
    var end = Math.min(pages, start + 4);
    start = Math.max(1, end - 4);
    if (start > 1) out += '<button data-page="1">1</button>' + (start > 2 ? '<span class="muted small">…</span>' : '');
    for (var i = start; i <= end; i++) {
      out += '<button data-page="' + i + '" class="' + (i === cur ? 'active' : '') + '">' + i + '</button>';
    }
    if (end < pages) out += (end < pages - 1 ? '<span class="muted small">…</span>' : '') + '<button data-page="' + pages + '">' + pages + '</button>';
    out += '<button data-page="' + (cur + 1) + '" ' + (cur >= pages ? 'disabled' : '') + '>下一页</button>';
    out += '</div>';
    return out;
  }

  /* ---------------- 首页 ---------------- */
  function readFilters(q) {
    return {
      keyword: q.keyword || '',
      categoryId: q.categoryId || '',
      minPrice: q.minPrice || '',
      maxPrice: q.maxPrice || '',
      condition: q.condition || '',
      tradeType: q.tradeType || '',
      sort: q.sort || 'latest',
      page: parseInt(q.page, 10) || 1
    };
  }

  function homeHash(patch) {
    var f = Object.assign({}, state.homeFilters || {}, patch || {});
    var usp = new URLSearchParams();
    Object.keys(f).forEach(function (k) {
      var v = f[k];
      if (v === '' || v === null || v === undefined) return;
      if (k === 'page' && Number(v) === 1) return;
      if (k === 'sort' && v === 'latest') return;
      usp.append(k, v);
    });
    var qs = usp.toString();
    return '#/home' + (qs ? '?' + qs : '');
  }

  function viewHome(root, ctx) {
    var f = readFilters(ctx.query);
    state.homeFilters = f;
    var catChips = '<a class="chip ' + (!f.categoryId ? 'active' : '') + '" href="' + homeHash({ categoryId: '', page: 1 }) + '">全部</a>';
    state.categories.forEach(function (c) {
      catChips += '<a class="chip ' + (String(f.categoryId) === String(c.id) ? 'active' : '') + '" href="' +
        homeHash({ categoryId: c.id, page: 1 }) + '"><span class="ico">' + catIcon(c.name) + '</span>' + esc(c.name) + '</a>';
    });

    var conditionOpts = Object.keys(CONDITION).map(function (k) {
      return '<option value="' + k + '" ' + (f.condition === k ? 'selected' : '') + '>' + CONDITION[k] + '</option>';
    }).join('');
    var tradeOpts = Object.keys(TRADE).map(function (k) {
      return '<option value="' + k + '" ' + (f.tradeType === k ? 'selected' : '') + '>' + TRADE[k] + '</option>';
    }).join('');
    var sortOpts = [['latest', '最新发布'], ['price_asc', '价格从低到高'], ['price_desc', '价格从高到低'], ['hot', '最多浏览']]
      .map(function (x) {
        return '<option value="' + x[0] + '" ' + (f.sort === x[0] ? 'selected' : '') + '>' + x[1] + '</option>';
      }).join('');

    root.innerHTML =
      '<section class="hero">' +
        '<div class="hero-copy">' +
          '<p class="eyebrow">单校 · 实名 · 当面交付</p>' +
          '<h1>让闲置在校园里<br><em>继续流动</em></h1>' +
          '<p class="hero-sub">课本、耳机、自行车、宿舍小家电——把用不上的交给需要的同学，价格透明，状态可查。</p>' +
          '<form class="searchbar" id="homeSearch">' +
            '<input id="homeKeyword" type="search" placeholder="搜一搜：自行车 / 考研书 / 显示器" value="' + esc(f.keyword) + '" />' +
            '<button class="btn btn-primary" type="submit">搜索</button>' +
          '</form>' +
          '<div class="quick-tags">' +
            '<a href="' + homeHash({ keyword: '自行车', page: 1 }) + '">自行车</a>' +
            '<a href="' + homeHash({ keyword: '考研', page: 1 }) + '">考研资料</a>' +
            '<a href="' + homeHash({ keyword: '耳机', page: 1 }) + '">耳机</a>' +
            '<a href="' + homeHash({ keyword: '显示器', page: 1 }) + '">显示器</a>' +
          '</div>' +
        '</div>' +
        '<aside class="hero-board">' +
          '<h3>今日校园闲置</h3>' +
          '<div class="hero-stats">' +
            '<div class="hero-stat"><strong id="statOnSale">—</strong><span>在售商品</span></div>' +
            '<div class="hero-stat"><strong>' + state.categories.length + '</strong><span>闲置分类</span></div>' +
            '<div class="hero-stat"><strong>1</strong><span>本校区</span></div>' +
          '</div>' +
          '<div class="hero-points">' +
            '<div class="hero-point"><i>✓</i>学生实名发布，交易更放心</div>' +
            '<div class="hero-point"><i>✓</i>线下面交，先验货再付款</div>' +
            '<div class="hero-point"><i>✓</i>订单一锁定，避免一物多卖</div>' +
            '<div class="hero-point"><i>✓</i>模拟支付流程，30 分钟内可取消</div>' +
          '</div>' +
        '</aside>' +
      '</section>' +

      '<section class="section">' +
        '<div class="category-strip">' + catChips + '</div>' +
        '<div class="filter-bar">' +
          '<select data-filter="condition" aria-label="成色"><option value="">全部成色</option>' + conditionOpts + '</select>' +
          '<select data-filter="tradeType" aria-label="交易方式"><option value="">全部交易方式</option>' + tradeOpts + '</select>' +
          '<div class="price-range">' +
            '<input data-filter="minPrice" type="number" min="0" placeholder="最低价" value="' + esc(f.minPrice) + '" />' +
            '<span class="muted small">—</span>' +
            '<input data-filter="maxPrice" type="number" min="0" placeholder="最高价" value="' + esc(f.maxPrice) + '" />' +
          '</div>' +
          '<span class="spacer"></span>' +
          '<select data-filter="sort" aria-label="排序">' + sortOpts + '</select>' +
          '<button class="btn btn-ghost btn-sm" id="resetFilters" type="button">重置</button>' +
        '</div>' +
        '<div class="result-meta">' +
          '<div><strong>' + (f.keyword ? '“' + esc(f.keyword) + '” 的搜索结果' : '最新闲置') + '</strong>' +
            '<span class="count" id="resultCount"></span></div>' +
          '<a class="small muted" href="#/publish">我要出售 →</a>' +
        '</div>' +
        '<div id="homeResults">' + skeletonHTML(8) + '</div>' +
      '</section>';

    /* 搜索 */
    $('#homeSearch').addEventListener('submit', function (e) {
      e.preventDefault();
      var kw = $('#homeKeyword').value.trim();
      navigate(homeHash({ keyword: kw, page: 1 }));
    });

    $('#resetFilters').addEventListener('click', function () {
      navigate('#/home');
    });

    /* 价格输入回车即筛选 */
    $$('[data-filter="minPrice"], [data-filter="maxPrice"]', root).forEach(function (inp) {
      inp.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') {
          e.preventDefault();
          var patch = { minPrice: $('[data-filter="minPrice"]').value, maxPrice: $('[data-filter="maxPrice"]').value, page: 1 };
          navigate(homeHash(patch));
        }
      });
    });

    loadHomeList(f);
  }

  function loadHomeList(f) {
    var wrap = $('#homeResults');
    if (!wrap) return;
    var query = {
      keyword: f.keyword,
      categoryId: f.categoryId,
      minPrice: f.minPrice,
      maxPrice: f.maxPrice,
      condition: f.condition,
      tradeType: f.tradeType,
      sort: f.sort,
      page: f.page,
      size: 12
    };
    CS.apiPage('GET', '/commodities', { query: query }).then(function (pg) {
      state.homePage = pg;
      var el = $('#homeResults');
      if (!el) return;
      var count = $('#resultCount');
      if (count) count.textContent = '共 ' + pg.total + ' 件';
      var stat = $('#statOnSale');
      if (stat) stat.textContent = pg.total;

      if (!pg.records || !pg.records.length) {
        el.innerHTML = emptyHTML('🍃', '这里还没有匹配的闲置', '换个关键词，或者把你的闲置发出来。', '#/publish', '去发布');
        return;
      }
      el.innerHTML = '<div class="grid">' + pg.records.map(itemCardHTML).join('') + '</div>' + paginationHTML(pg);
      $$('.pagination button[data-page]', el).forEach(function (b) {
        b.addEventListener('click', function () {
          navigate(homeHash({ page: b.getAttribute('data-page') }));
        });
      });
    }).catch(function (err) {
      var el = $('#homeResults');
      if (el) el.innerHTML = emptyHTML('🔌', '加载失败', errorText(err), '#/home', '重试');
    });
  }

  /* 筛选下拉：事件委托 */
  document.addEventListener('change', function (e) {
    var el = e.target.closest && e.target.closest('[data-filter]');
    if (!el || el.tagName === 'INPUT') return;
    var patch = { page: 1 };
    patch[el.getAttribute('data-filter')] = el.value;
    if (state.homeFilters) navigate(homeHash(patch));
  });

  /* ---------------- 商品详情 ---------------- */
  function viewItem(root, ctx) {
    var id = ctx.params[1];
    root.innerHTML = '<div class="detail"><div class="skeleton" style="aspect-ratio:4/3;height:auto"></div>' +
      '<div class="skeleton" style="height:420px"></div></div>';

    CS.api('GET', '/commodities/' + encodeURIComponent(id)).then(function (it) {
      renderDetail(it);
    }).catch(function (err) {
      if (err && err.status === 401) { CS.handleAuthError(err); return; }
      root.innerHTML = emptyHTML('📦', '没有找到这件闲置', err && err.status === 404 ? '它可能已经被删除或下架了。' : errorText(err), '#/home', '回首页看看');
    });
  }

  function renderDetail(it) {
    var me = currentUser();
    var isOwner = me && it.sellerId === me.id;
    var images = it.images && it.images.length ? it.images : [it.cover].filter(Boolean);
    var thumbs = images.map(function (src, i) {
      return '<button class="' + (i === 0 ? 'active' : '') + '" data-thumb="' + esc(src) + '"><img src="' + esc(src) + '" alt="" ' +
        'onerror="this.onerror=null;this.parentNode.style.display=\'none\'"></button>';
    }).join('');

    var statusNote = '';
    if (it.status === 'SOLD') {
      statusNote = '<div class="status-note danger">这件闲置已经售出，看看同类商品吧。</div>';
    } else if (it.status === 'OFF_SHELF') {
      statusNote = '<div class="status-note">卖家已下架这件商品，暂时无法下单。</div>';
    } else if (it.activeOrderId && !isOwner) {
      statusNote = '<div class="status-note">已有同学下单锁定，等待支付中；如订单取消可再次购买。</div>';
    } else if (it.activeOrderId && isOwner) {
      statusNote = '<div class="status-note ok">有买家已下单，等待对方支付。</div>';
    }

    var actions = '';
    if (isOwner) {
      actions = '<div class="detail-actions">' +
        '<a class="btn btn-soft" href="#/publish?id=' + esc(it.id) + '">编辑商品</a>' +
        (it.status === 'ON_SALE'
          ? '<button class="btn btn-ghost" data-action="toggle-item" data-id="' + esc(it.id) + '" data-status="OFF_SHELF">下架</button>'
          : it.status === 'OFF_SHELF'
            ? '<button class="btn btn-ghost" data-action="toggle-item" data-id="' + esc(it.id) + '" data-status="ON_SALE">重新上架</button>'
            : '') +
        '<button class="btn btn-danger" data-action="delete-item" data-id="' + esc(it.id) + '">删除</button>' +
      '</div>';
    } else {
      var favCls = it.favorited ? ' active' : '';
      var buyDisabled = it.status !== 'ON_SALE' || !!it.activeOrderId;
      actions = '<div class="detail-actions">' +
        '<button class="btn btn-ghost fav-btn' + favCls + '" data-action="favorite" data-id="' + esc(it.id) + '" data-fav="' + (it.favorited ? '1' : '0') + '">' +
          (it.favorited ? '♥ 已收藏' : '♡ 收藏') + '（' + (it.favoriteCount || 0) + '）</button>' +
        '<button class="btn btn-primary" data-action="create-order" data-id="' + esc(it.id) + '" ' + (buyDisabled ? 'disabled' : '') + '>' +
          (it.status === 'SOLD' ? '已售出' : it.status === 'OFF_SHELF' ? '已下架' : it.activeOrderId ? '已被预订' : '我想要，下单') +
        '</button>' +
      '</div>';
    }

    app.innerHTML =
      '<div class="crumbs"><a href="#/home">逛闲置</a><span>/</span>' +
        '<a href="' + homeHash({ categoryId: it.categoryId, page: 1 }) + '">' + esc(it.categoryName) + '</a><span>/</span>' +
        '<span class="muted">' + esc(it.title) + '</span></div>' +

      '<div class="detail">' +
        '<div class="gallery">' +
          '<div class="gallery-main" id="galleryMain">' +
            (images.length
              ? '<img id="galleryImg" src="' + esc(images[0]) + '" alt="" onerror="this.onerror=null;this.parentNode.classList.add(\'no-img\');this.remove()">'
              : '') +
          '</div>' +
          (thumbs ? '<div class="gallery-thumbs">' + thumbs + '</div>' : '') +
          '<div style="margin-top:18px;background:var(--surface);border:1px solid var(--line);border-radius:18px;padding:20px">' +
            '<h3 style="font-size:14px;margin-bottom:10px">商品描述</h3>' +
            '<p class="detail-desc" style="margin-top:0">' + esc(it.description) + '</p>' +
          '</div>' +
        '</div>' +

        '<div class="detail-panel">' +
          '<div class="detail-badges">' +
            '<span class="pill ' + (it.status === 'ON_SALE' ? 'pill-onsale' : it.status === 'SOLD' ? 'pill-sold' : 'pill-off') + '">' + ITEM_STATUS[it.status] + '</span>' +
            '<span class="badge badge-cond">' + CONDITION[it.condition] + '</span>' +
            '<span class="badge">' + (TRADE[it.tradeType] || '面交') + '</span>' +
            (it.favorited ? '<span class="badge" style="color:var(--accent)">♥ 已收藏</span>' : '') +
          '</div>' +
          '<h1>' + esc(it.title) + '</h1>' +
          '<div class="detail-price"><span class="price"><small>¥</small>' + money(it.price) + '</span>' +
            (it.originalPrice ? '<span class="price-origin">原价 ¥' + money(it.originalPrice) + '</span>' : '') +
          '</div>' +
          '<div class="card-meta"><span>浏览 ' + (it.viewCount || 0) + '</span><span class="dot-sep">·</span>' +
            '<span>收藏 ' + (it.favoriteCount || 0) + '</span><span class="dot-sep">·</span>' +
            '<span>' + timeAgo(it.createdAt) + '发布</span></div>' +
          statusNote +
          '<div class="detail-rule"></div>' +
          '<dl class="spec-grid">' +
            '<div class="spec"><dt>分类</dt><dd>' + esc(it.categoryName) + '</dd></div>' +
            '<div class="spec"><dt>成色</dt><dd>' + CONDITION[it.condition] + '</dd></div>' +
            '<div class="spec"><dt>校区</dt><dd>' + esc(it.campus || '本校') + '</dd></div>' +
            '<div class="spec"><dt>交易方式</dt><dd>' + (TRADE[it.tradeType] || '面交') + '</dd></div>' +
            '<div class="spec" style="grid-column:1/-1"><dt>交付地点</dt><dd>' + esc(it.tradePlace || '下单后与卖家约定') + '</dd></div>' +
          '</dl>' +
          actions +
          '<div class="seller-card">' +
            (function () {
              var sp = it.sellerProfile || { nickname: it.sellerNickname, avatar: it.sellerAvatar, creditScore: 100 };
              return avatarHTML(sp) +
                '<div class="info"><div class="name">' + esc(sp.nickname) + (isOwner ? '<span class="badge" style="margin-left:6px">我发布的</span>' : '') + '</div>' +
                '<div class="sub">信用分 ' + (sp.creditScore == null ? '—' : sp.creditScore) +
                  ' · 在售 ' + (sp.onSaleCount == null ? '—' : sp.onSaleCount) + ' 件 · 已卖出 ' + (sp.soldCount == null ? '—' : sp.soldCount) + ' 件</div></div>' +
                '<button class="btn btn-ghost btn-sm" type="button" data-action="contact-seller" data-id="' + esc(it.id) + '">联系卖家</button>';
            })() +
          '</div>' +
        '</div>' +
      '</div>';

    /* 缩略图切换 */
    $$('.gallery-thumbs button').forEach(function (b) {
      b.addEventListener('click', function () {
        $$('.gallery-thumbs button').forEach(function (x) { x.classList.remove('active'); });
        b.classList.add('active');
        var main = $('#galleryMain');
        main.innerHTML = '<img src="' + esc(b.getAttribute('data-thumb')) + '" alt="">';
      });
    });

    window.__currentItem = it;
  }

  /* ---------------- 发布 / 编辑 ---------------- */
  function viewPublish(root, ctx) {
    var editId = ctx.query.id || '';
    if (!state.categories.length) {
      root.innerHTML = '<div class="form-card">' + emptyHTML('📚', '分类加载中', '正在获取分类，请稍候…') + '</div>';
      CS.api('GET', '/categories').then(function (list) {
        state.categories = list || [];
        render();
      }).catch(function (err) {
        root.innerHTML = '<div class="form-card">' + emptyHTML('🔌', '分类加载失败', errorText(err), '#/home', '回首页') + '</div>';
      });
      return;
    }

    var model = {
      title: '', description: '', price: '', originalPrice: '', categoryId: '',
      condition: 'LIKE_NEW', tradeType: 'MEETUP',
      campus: (currentUser() && currentUser().campus) || '浙江大学紫金港校区',
      tradePlace: '', images: []
    };

    function syncModel() {
      // 重新渲染表单前，把用户已输入的内容写回 model，避免上传图片后丢失输入
      if (!$('#fTitle')) return;
      model.title = $('#fTitle').value;
      model.description = $('#fDesc').value;
      model.price = $('#fPrice').value;
      model.originalPrice = $('#fOrigin').value;
      model.categoryId = $('#fCategory').value;
      model.condition = $('#fCondition').value;
      model.campus = $('#fCampus').value;
      model.tradePlace = $('#fPlace').value;
    }

    function paint() {
      syncModel();
      var catOpts = state.categories.map(function (c) {
        return '<option value="' + esc(c.id) + '" ' + (String(model.categoryId) === String(c.id) ? 'selected' : '') + '>' + esc(c.name) + '</option>';
      }).join('');
      var thumbs = model.images.map(function (src, i) {
        return '<div class="upload-tile"><img src="' + esc(src) + '" alt="">' +
          '<button class="remove" type="button" data-remove-img="' + i + '">×</button></div>';
      }).join('') + (model.images.length < 9
        ? '<button class="upload-tile add" type="button" id="addImage"><span>＋</span>添加图片<br>' + model.images.length + '/9</button>'
        : '');

      root.innerHTML =
        '<div class="crumbs"><a href="#/home">逛闲置</a><span>/</span><span class="muted">' + (editId ? '编辑商品' : '发布闲置') + '</span></div>' +
        '<div class="page-head"><div><h1>' + (editId ? '编辑商品' : '发布闲置') + '</h1>' +
          '<p>信息越具体，越容易遇到合适的同学。图片最多 9 张，单张 5MB 以内。</p></div></div>' +
        '<div class="publish-layout">' +
          '<form class="form-card" id="publishForm" novalidate>' +
            '<div class="field"><label>标题<span class="req">*</span><span class="char-count" id="cntTitle">0/40</span></label>' +
              '<input class="input" id="fTitle" maxlength="40" placeholder="例：九成新 iPad Air 5 64G 深空灰" value="' + esc(model.title) + '" /></div>' +
            '<div class="field"><label>描述<span class="req">*</span><span class="char-count" id="cntDesc">0/500</span></label>' +
              '<textarea class="textarea" id="fDesc" maxlength="500" placeholder="使用多久、有无磕碰、配件是否齐全、为什么出……（10-500 字）">' + esc(model.description) + '</textarea></div>' +
            '<div class="form-row">' +
              '<div class="field"><label>售价（元）<span class="req">*</span></label>' +
                '<input class="input" id="fPrice" type="number" min="0.01" step="0.01" placeholder="0.01 - 999999.99" value="' + esc(model.price) + '" /></div>' +
              '<div class="field"><label>原价（元）</label>' +
                '<input class="input" id="fOrigin" type="number" min="0" step="0.01" placeholder="选填，用于展示折扣" value="' + esc(model.originalPrice) + '" /></div>' +
            '</div>' +
            '<div class="form-row">' +
              '<div class="field"><label>分类<span class="req">*</span></label>' +
                '<select class="select" id="fCategory"><option value="">请选择分类</option>' + catOpts + '</select></div>' +
              '<div class="field"><label>成色<span class="req">*</span></label>' +
                '<select class="select" id="fCondition">' +
                  Object.keys(CONDITION).map(function (k) {
                    return '<option value="' + k + '" ' + (model.condition === k ? 'selected' : '') + '>' + CONDITION[k] + '（' + CONDITION_DESC[k] + '）</option>';
                  }).join('') +
                '</select></div>' +
            '</div>' +
            '<div class="field"><label>交易方式<span class="req">*</span></label>' +
              '<div class="radio-cards" id="tradeRadio">' +
                ['MEETUP', 'DELIVERY'].map(function (k) {
                  return '<label class="radio-card ' + (model.tradeType === k ? 'checked' : '') + '" data-trade="' + k + '">' +
                    '<input type="radio" name="tradeType" value="' + k + '" ' + (model.tradeType === k ? 'checked' : '') + ' />' +
                    '<strong>' + TRADE[k] + '</strong><span>' + (k === 'MEETUP' ? '约在校内地点当面交易' : '送到宿舍或驿站') + '</span></label>';
                }).join('') +
              '</div></div>' +
            '<div class="form-row">' +
              '<div class="field"><label>校区</label><input class="input" id="fCampus" maxlength="50" value="' + esc(model.campus) + '" /></div>' +
              '<div class="field"><label>交付地点</label><input class="input" id="fPlace" maxlength="100" placeholder="例：紫金港校区东门" value="' + esc(model.tradePlace) + '" /></div>' +
            '</div>' +
            '<div class="field"><label>图片<span class="req">*</span></label>' +
              '<div class="uploader" id="uploader">' + thumbs + '</div>' +
              '<p class="hint">支持 jpg / jpeg / png / webp，第一张为封面。</p>' +
              '<input type="file" id="fileInput" accept="image/jpeg,image/png,image/webp" multiple hidden />' +
            '</div>' +
            '<div class="form-actions">' +
              '<a class="btn btn-ghost" href="' + (editId ? '#/item/' + esc(editId) : '#/home') + '">取消</a>' +
              '<button class="btn btn-primary" type="submit" id="submitBtn">' + (editId ? '保存修改' : '发布闲置') + '</button>' +
            '</div>' +
          '</form>' +

          '<aside style="position:sticky;top:88px">' +
            '<div class="form-card" style="padding:20px">' +
              '<h3 style="font-size:14px;margin-bottom:10px">发布小贴士</h3>' +
              '<ul style="margin:0;padding-left:18px;color:var(--muted);font-size:12.5px;line-height:2">' +
                '<li>标题写清品牌、型号、容量</li>' +
                '<li>如实描述瑕疵，减少沟通成本</li>' +
                '<li>自然光下拍 3 张以上实拍图</li>' +
                '<li>价格参考同款二手成交价</li>' +
                '<li>交易尽量约在人多的公共区域</li>' +
              '</ul>' +
            '</div>' +
          '</aside>' +
        '</div>';

      bind();
    }

    function bind() {
      var title = $('#fTitle'), desc = $('#fDesc');
      function syncCount() {
        $('#cntTitle').textContent = title.value.length + '/40';
        $('#cntDesc').textContent = desc.value.length + '/500';
      }
      title.addEventListener('input', syncCount);
      desc.addEventListener('input', syncCount);
      syncCount();

      $$('.radio-card', root).forEach(function (card) {
        card.addEventListener('click', function () {
          $$('.radio-card', root).forEach(function (c) { c.classList.remove('checked'); });
          card.classList.add('checked');
          model.tradeType = card.getAttribute('data-trade');
        });
      });

      var addBtn = $('#addImage');
      if (addBtn) addBtn.addEventListener('click', function () { $('#fileInput').click(); });
      $('#fileInput').addEventListener('change', function (e) {
        var files = Array.prototype.slice.call(e.target.files || []);
        e.target.value = '';
        if (!files.length) return;
        if (model.images.length + files.length > 9) {
          toast('最多上传 9 张图片', 'err');
          files = files.slice(0, 9 - model.images.length);
        }
        files.forEach(function (file) {
          if (file.size > 5 * 1024 * 1024) { toast('「' + file.name + '」超过 5MB', 'err'); return; }
          if (['image/jpeg', 'image/png', 'image/webp'].indexOf(file.type) < 0) { toast('仅支持 jpg / png / webp', 'err'); return; }
          uploadOne(file);
        });
      });

      $$('[data-remove-img]', root).forEach(function (b) {
        b.addEventListener('click', function () {
          model.images.splice(Number(b.getAttribute('data-remove-img')), 1);
          paint();
        });
      });

      $('#publishForm').addEventListener('submit', function (e) {
        e.preventDefault();
        var payload = {
          title: title.value.trim(),
          description: desc.value.trim(),
          price: Number($('#fPrice').value),
          originalPrice: $('#fOrigin').value ? Number($('#fOrigin').value) : null,
          categoryId: $('#fCategory').value,
          condition: $('#fCondition').value,
          tradeType: model.tradeType,
          campus: $('#fCampus').value.trim(),
          tradePlace: $('#fPlace').value.trim(),
          images: model.images.slice()
        };
        if (payload.title.length < 4) return toast('标题至少 4 个字', 'err');
        if (payload.description.length < 10) return toast('描述至少 10 个字', 'err');
        if (!(payload.price >= 0.01)) return toast('请填写正确的售价', 'err');
        if (!payload.categoryId) return toast('请选择分类', 'err');
        if (!payload.images.length) return toast('请至少上传 1 张图片', 'err');

        var btn = $('#submitBtn');
        btn.disabled = true;
        btn.textContent = '提交中…';
        var req = editId
          ? CS.api('PUT', '/commodities/' + encodeURIComponent(editId), { body: payload })
          : CS.api('POST', '/commodities', { body: payload });
        req.then(function (saved) {
          toast(editId ? '已保存修改' : '发布成功，已上架', 'ok');
          navigate('#/item/' + saved.id);
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
          btn.disabled = false;
          btn.textContent = editId ? '保存修改' : '发布闲置';
        });
      });
    }

    function uploadOne(file) {
      var placeholder = document.createElement('div');
      placeholder.className = 'upload-tile loading';
      var up = $('#uploader');
      up.insertBefore(placeholder, $('#addImage'));

      var fd = new FormData();
      fd.append('file', file);
      CS.api('POST', '/files/images', { form: fd }).then(function (res) {
        model.images.push(res.url);
        paint();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        placeholder.remove();
        toast(errorText(err), 'err');
      });
    }

    if (editId) {
      CS.api('GET', '/commodities/' + encodeURIComponent(editId)).then(function (it) {
        model.title = it.title || '';
        model.description = it.description || '';
        model.price = it.price;
        model.originalPrice = it.originalPrice || '';
        model.categoryId = it.categoryId;
        model.condition = it.condition;
        model.tradeType = it.tradeType;
        model.campus = it.campus || model.campus;
        model.tradePlace = it.tradePlace || '';
        model.images = (it.images || []).slice();
        paint();
      }).catch(function (err) {
        root.innerHTML = '<div class="form-card">' + emptyHTML('📦', '商品加载失败', errorText(err), '#/my-items', '回我的商品') + '</div>';
      });
    } else {
      paint();
    }
  }

  /* ---------------- 我的商品 ---------------- */
  function viewMyItems(root, ctx) {
    var status = ctx.query.status || '';
    var tabDefs = [['', '全部'], ['ON_SALE', '在售'], ['OFF_SHELF', '已下架'], ['SOLD', '已售出']];
    root.innerHTML =
      '<div class="page-head"><div><h1>我的商品</h1><p>管理已发布的闲置，支持编辑、上下架与删除。</p></div>' +
        '<a class="btn btn-primary" href="#/publish">发布闲置</a></div>' +
      '<div class="tabs">' + tabDefs.map(function (t) {
        return '<a class="tab ' + (status === t[0] ? 'active' : '') + '" style="text-decoration:none" href="#/my-items' + (t[0] ? '?status=' + t[0] : '') + '">' + t[1] + '</a>';
      }).join('') + '</div>' +
      '<div id="myItemsList">' + skeletonHTML(3) + '</div>';

    CS.apiPage('GET', '/users/me/commodities', { query: { status: status, page: 1, size: 50 } }).then(function (pg) {
      var el = $('#myItemsList');
      if (!el) return;
      if (!pg.records.length) {
        el.innerHTML = emptyHTML('📦', '还没有发布过闲置', '把宿舍里用不上的东西发出来，让它继续被需要。', '#/publish', '发布第一件');
        return;
      }
      el.innerHTML = '<div class="list-rows">' + pg.records.map(function (it) {
        var pill = it.status === 'ON_SALE' ? 'pill-onsale' : it.status === 'SOLD' ? 'pill-sold' : 'pill-off';
        return '<div class="row-item">' +
          '<a class="row-thumb" href="#/item/' + esc(it.id) + '">' +
            (it.cover ? '<img src="' + esc(it.cover) + '" alt="" onerror="this.remove()">' : '') +
          '</a>' +
          '<div class="row-main">' +
            '<h3><a href="#/item/' + esc(it.id) + '">' + esc(it.title) + '</a></h3>' +
            '<div class="meta"><span class="pill ' + pill + '">' + ITEM_STATUS[it.status] + '</span>' +
              '<span class="price" style="font-size:15px">¥' + money(it.price) + '</span>' +
              '<span>浏览 ' + (it.viewCount || 0) + '</span><span>收藏 ' + (it.favoriteCount || 0) + '</span>' +
              '<span>' + timeAgo(it.createdAt) + '</span></div>' +
          '</div>' +
          '<div class="row-actions">' +
            '<a class="btn btn-ghost btn-sm" href="#/item/' + esc(it.id) + '">查看</a>' +
            (it.status !== 'SOLD' ? '<a class="btn btn-soft btn-sm" href="#/publish?id=' + esc(it.id) + '">编辑</a>' : '') +
            (it.status === 'ON_SALE'
              ? '<button class="btn btn-ghost btn-sm" data-action="toggle-item" data-id="' + esc(it.id) + '" data-status="OFF_SHELF">下架</button>'
              : it.status === 'OFF_SHELF'
                ? '<button class="btn btn-ghost btn-sm" data-action="toggle-item" data-id="' + esc(it.id) + '" data-status="ON_SALE">上架</button>'
                : '') +
            '<button class="btn btn-danger btn-sm" data-action="delete-item" data-id="' + esc(it.id) + '">删除</button>' +
          '</div>' +
        '</div>';
      }).join('') + '</div>';
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      var el = $('#myItemsList');
      if (el) el.innerHTML = emptyHTML('🔌', '加载失败', errorText(err), '#/my-items', '重试');
    });
  }

  /* ---------------- 我的交易 ---------------- */
  function viewOrders(root, ctx) {
    var role = ctx.query.role === 'seller' ? 'seller' : 'buyer';
    var status = ctx.query.status || '';
    var statusOpts = [['', '全部状态'], ['PENDING_PAYMENT', '待支付'], ['PAID', '待收货'], ['COMPLETED', '已完成'], ['CANCELLED', '已取消']]
      .map(function (s) {
        return '<option value="' + s[0] + '" ' + (status === s[0] ? 'selected' : '') + '>' + s[1] + '</option>';
      }).join('');

    function hashFor(patch) {
      var q = Object.assign({ role: role, status: status }, patch);
      var usp = new URLSearchParams();
      if (q.role === 'seller') usp.append('role', 'seller');
      if (q.status) usp.append('status', q.status);
      var qs = usp.toString();
      return '#/orders' + (qs ? '?' + qs : '');
    }

    root.innerHTML =
      '<div class="page-head"><div><h1>我的交易</h1><p>下单后 30 分钟内完成支付，卖家不参与订单状态流转。</p></div>' +
        '<a class="btn btn-ghost" href="#/messages">去消息里约时间</a></div>' +
      '<div class="tabs">' +
        '<a class="tab ' + (role === 'buyer' ? 'active' : '') + '" style="text-decoration:none" href="' + hashFor({ role: 'buyer' }) + '">我买到的</a>' +
        '<a class="tab ' + (role === 'seller' ? 'active' : '') + '" style="text-decoration:none" href="' + hashFor({ role: 'seller' }) + '">我卖出的</a>' +
      '</div>' +
      '<div class="filter-bar" style="margin-bottom:16px"><select id="orderStatus">' + statusOpts + '</select>' +
        '<span class="small muted">当前身份：' + (role === 'buyer' ? '买家' : '卖家') + '</span></div>' +
      '<div id="orderList">' + skeletonHTML(3) + '</div>';

    $('#orderStatus').addEventListener('change', function (e) {
      navigate(hashFor({ status: e.target.value }));
    });

    CS.apiPage('GET', '/orders', { query: { role: role, status: status, page: 1, size: 30 } }).then(function (pg) {
      var el = $('#orderList');
      if (!el) return;
      if (!pg.records.length) {
        el.innerHTML = role === 'buyer'
          ? emptyHTML('🧾', '还没有买到的交易', '看中什么就直接下单，线下当面交付。', '#/home', '去逛闲置')
          : emptyHTML('🧾', '还没有卖出的交易', '发布闲置，等待同学下单。', '#/publish', '去发布');
        return;
      }
      el.innerHTML = '<div class="list-rows">' + pg.records.map(function (o) {
        var isBuyer = o.buyerId === (currentUser() && currentUser().id);
        var note = '';
        if (o.status === 'PENDING_PAYMENT') {
          note = isBuyer ? ('请在 ' + remainMinutes(o.expireAt) + ' 分钟内完成支付，超时自动取消') : '等待买家支付，卖家暂无需操作';
        } else if (o.status === 'PAID') {
          note = isBuyer ? '已支付，与卖家当面交付后点击「确认收货」' : '买家已支付，请按约定完成交付';
        } else if (o.status === 'COMPLETED') {
          note = '交易已完成 · ' + dateTime(o.completedAt);
        } else {
          note = '已取消' + (o.cancelReason ? ' · ' + o.cancelReason : '');
        }

        var actions = '';
        if (isBuyer && role === 'buyer') {
          if (o.status === 'PENDING_PAYMENT') {
            actions = '<button class="btn btn-primary btn-sm" data-action="pay-order" data-id="' + esc(o.id) + '">支付（模拟）</button>' +
              '<button class="btn btn-ghost btn-sm" data-action="cancel-order" data-id="' + esc(o.id) + '">取消订单</button>';
          } else if (o.status === 'PAID') {
            actions = '<button class="btn btn-primary btn-sm" data-action="confirm-order" data-id="' + esc(o.id) + '">确认收货</button>';
          }
        }
        actions += '<button class="btn btn-ghost btn-sm" data-action="order-detail" data-id="' + esc(o.id) + '">订单详情</button>';

        return '<article class="order-card">' +
          '<div class="order-head"><span class="no">' + esc(o.orderNo) + '</span>' +
            '<span class="pill ' + ORDER_PILL[o.status] + '">' + ORDER_STATUS[o.status] + '</span></div>' +
          '<div class="order-main">' +
            '<div class="thumb">' + (o.commodityCover ? '<img src="' + esc(o.commodityCover) + '" alt="" onerror="this.remove()">' : '') + '</div>' +
            '<div><h3><a href="#/item/' + esc(o.commodityId) + '">' + esc(o.commodityTitle) + '</a></h3>' +
              '<div class="sub">' + (role === 'buyer' ? '卖家：' + esc(o.sellerNickname) : '买家：' + esc(o.buyerNickname)) +
              ' · ' + esc(o.tradePlace || '地点待约定') + ' · 下单于 ' + dateTime(o.createdAt) + '</div></div>' +
            '<div class="amount">¥' + money(o.price) + '</div>' +
          '</div>' +
          '<div class="order-foot"><span class="note">' + esc(note) + '</span>' + actions + '</div>' +
        '</article>';
      }).join('') + '</div>';
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      var el = $('#orderList');
      if (el) el.innerHTML = emptyHTML('🔌', '加载失败', errorText(err), '#/orders', '重试');
    });
  }

  /* ---------------- 消息 ---------------- */
  function viewMessages(root, ctx) {
    var activeId = ctx.params && ctx.params[1] ? ctx.params[1].replace(/^\//, '') : '';
    var me = currentUser() || { id: '' };

    root.innerHTML = '<div class="im"><div class="im-list">' +
        '<div class="skeleton" style="height:78px;margin-bottom:10px"></div>' +
        '<div class="skeleton" style="height:78px"></div>' +
      '</div><div class="im-main"><div class="skeleton" style="height:320px"></div></div></div>';

    Promise.all([
      CS.apiPage('GET', '/conversations', { query: { page: 1, size: 50 } }),
      activeId
        ? CS.apiPage('GET', '/conversations/' + encodeURIComponent(activeId) + '/messages', { query: { page: 1, size: 50 } })
        : Promise.resolve(null)
    ]).then(function (res) {
      var list = (res[0] && res[0].records) || [];
      var msgs = (res[1] && res[1].records) || [];
      paint(list, msgs);
      if (activeId) {
        CS.api('POST', '/conversations/' + encodeURIComponent(activeId) + '/read').catch(function () {});
      }
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      root.innerHTML =
        '<div class="page-head"><div><h1>消息</h1><p>围绕商品的买卖沟通，约好时间地点再线下交付。</p></div></div>' +
        emptyHTML('🔌', '接口未就绪', errorText(err), '#/messages', '重试');
    });

    function peerOf(c) {
      var isBuyer = String(c.buyerId) === String(me.id);
      return {
        nickname: isBuyer ? c.sellerNickname : c.buyerNickname,
        avatar: isBuyer ? c.sellerAvatar : c.buyerAvatar
      };
    }

    function paint(list, msgs) {
      var active = list.filter(function (c) { return String(c.id) === String(activeId); })[0];

      var listHTML = list.length ? list.map(function (c) {
        var peer = peerOf(c);
        return '<a class="im-item ' + (String(c.id) === String(activeId) ? 'active' : '') + '" href="#/messages/' + esc(c.id) + '">' +
          avatarHTML(peer) +
          '<div class="im-body"><div class="im-top"><span class="im-name">' + esc(peer.nickname || '对方') + '</span>' +
            '<span class="im-time">' + timeAgo(c.lastMessageAt) + '</span></div>' +
            '<div class="im-preview">' + esc(c.lastMessagePreview || '') + '</div>' +
            '<div class="im-ref">关于：' + esc(c.commodityTitle || '') + '</div></div>' +
          (c.unreadCount ? '<span class="unread">' + c.unreadCount + '</span>' : '') +
        '</a>';
      }).join('') : '<div class="im-empty">还没有会话<br><span class="small">从商品详情页发起咨询后，会话会出现在这里。</span></div>';

      var mainHTML = '';
      if (active) {
        var peer = peerOf(active);
        mainHTML =
          '<div class="im-head">' + avatarHTML(peer) +
            '<div><h3>' + esc(peer.nickname || '对方') + '</h3><div class="sub">' +
            '<a href="#/item/' + esc(active.commodityId) + '" style="color:var(--primary)">' + esc(active.commodityTitle || '关联商品') + '</a></div></div>' +
          '</div>' +
          '<div class="im-msgs" id="imMsgs">' +
            (msgs.length ? msgs.map(function (m) {
              return String(m.senderId) === String(me.id)
                ? '<div class="msg mine"><div class="msg-bubble">' + esc(m.content) + '</div></div>'
                : '<div class="msg">' + avatarHTML(peer, 'sm') +
                  '<div><div class="msg-bubble">' + esc(m.content) + '</div><div class="msg-time">' + dateTime(m.createdAt) + '</div></div></div>';
            }).join('') : '<div class="im-empty">还没有消息<br><span class="small">发送第一条消息，约个时间地点。</span></div>') +
          '</div>' +
          '<form class="im-compose" id="imForm">' +
            '<input class="input" id="imInput" maxlength="500" placeholder="说点什么，约个时间地点…" autocomplete="off" />' +
            '<button class="btn btn-primary" type="submit">发送</button>' +
          '</form>';
      } else {
        mainHTML = '<div class="im-empty">选择左侧会话开始沟通<br><span class="small">消息仅用于交易沟通，请勿发送违规内容。</span></div>';
      }

      root.innerHTML =
        '<div class="page-head"><div><h1>消息</h1><p>围绕商品的买卖沟通，约好时间地点再线下交付。</p></div></div>' +
        '<div class="im ' + (active ? 'has-active' : '') + '">' +
          '<div class="im-list">' + listHTML + '</div>' +
          '<div class="im-main">' + mainHTML + '</div>' +
        '</div>';

      var msgsEl = $('#imMsgs');
      if (msgsEl) msgsEl.scrollTop = msgsEl.scrollHeight;

      var form = $('#imForm');
      if (form) {
        form.addEventListener('submit', function (e) {
          e.preventDefault();
          var input = $('#imInput');
          var text = input.value.trim();
          if (!text) return;
          if (text.length > 500) { toast('消息不超过 500 字', 'err'); return; }
          var btn = form.querySelector('button');
          btn.disabled = true;
          CS.api('POST', '/conversations/' + encodeURIComponent(activeId) + '/messages', {
            body: { type: 'TEXT', content: text }
          }).then(function () {
            render();
          }).catch(function (err) {
            if (CS.handleAuthError(err)) return;
            btn.disabled = false;
            toast(errorText(err), 'err');
          });
        });
      }
    }
  }

  /* ---------------- 个人中心 ---------------- */
  function viewMe(root) {
    var cached = currentUser();
    if (!CS.session.isLoggedIn()) {
      // 本地没有 token：直接按未登录处理，不发 /user/me 请求
      var back = encodeURIComponent(location.hash || '#/me');
      location.hash = '#/login?redirect=' + back;
      return;
    }
    root.innerHTML = '<div class="profile-grid"><div class="skeleton" style="height:420px"></div><div class="skeleton" style="height:420px"></div></div>';

    Promise.all([
      CS.api('GET', '/user/me'),
      cached && cached.id ? CS.api('GET', '/users/' + encodeURIComponent(cached.id)).catch(function () { return null; }) : Promise.resolve(null)
    ]).then(function (res) {
      var me = res[0];
      CS.session.setUser(me);
      var pub = res[1] || {};
      paint(me, pub);
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      root.innerHTML = emptyHTML('🔌', '资料加载失败', errorText(err), '#/home', '回首页');
    });

    function paint(me, pub) {
      root.innerHTML =
        '<div class="page-head"><div><h1>个人中心</h1><p>资料越完整，交易时对方越放心。</p></div>' +
          '<button class="btn btn-ghost btn-sm" data-action="logout">退出登录</button></div>' +
        '<div class="profile-grid">' +
          '<div class="profile-card">' +
            avatarHTML(me, 'lg') +
            '<h2>' + esc(me.nickname) + '</h2>' +
            '<div class="campus">' + esc(me.campus || '未填写校区') + ' · 信用分 ' + (me.creditScore == null ? '—' : me.creditScore) + '</div>' +
            '<p class="small muted" style="margin-top:10px">' + esc(me.bio || '这个人很懒，还没有写简介。') + '</p>' +
            '<div class="profile-stats">' +
              '<div><strong>' + (pub.onSaleCount == null ? 0 : pub.onSaleCount) + '</strong><span>在售</span></div>' +
              '<div><strong>' + (pub.soldCount == null ? 0 : pub.soldCount) + '</strong><span>已卖出</span></div>' +
              '<div><strong>' + (me.creditScore == null ? '—' : me.creditScore) + '</strong><span>信用分</span></div>' +
            '</div>' +
            '<div class="profile-links">' +
              '<a class="profile-link" href="#/my-items">我的商品<span class="arrow">›</span></a>' +
              '<a class="profile-link" href="#/orders">我的交易<span class="arrow">›</span></a>' +
              '<a class="profile-link" href="#/favorites">我的收藏<span class="arrow">›</span></a>' +
              '<a class="profile-link" href="#/messages">消息<span class="arrow">›</span></a>' +
              '<a class="profile-link" href="#/admin">管理后台（P1）<span class="arrow">›</span></a>' +
            '</div>' +
          '</div>' +

          '<div>' +
            '<div class="form-card">' +
              '<h3 style="font-size:16px;margin-bottom:16px">编辑资料</h3>' +
              '<form id="profileForm">' +
                '<div class="form-row">' +
                  '<div class="field"><label>昵称</label><input class="input" id="pNick" maxlength="20" value="' + esc(me.nickname) + '" /></div>' +
                  '<div class="field"><label>校区</label><input class="input" id="pCampus" maxlength="50" value="' + esc(me.campus || '') + '" /></div>' +
                '</div>' +
                '<div class="field"><label>头像</label>' +
                  '<div class="avatar-upload">' +
                    '<span class="avatar avatar-lg" id="pAvatarPreview">' +
                      (me.avatar ? '<img src="' + esc(me.avatar) + '" alt="">' : esc((me.nickname || '游').slice(0, 1))) +
                    '</span>' +
                    '<div class="avatar-upload-side">' +
                      '<input class="input-file" id="pAvatarFile" type="file" accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp" />' +
                      '<p class="hint" id="pAvatarHint">支持 jpg / jpeg / png / webp，不超过 5MB，选中后自动上传</p>' +
                    '</div>' +
                  '</div>' +
                  '<input type="hidden" id="pAvatar" value="' + esc(me.avatar || '') + '" />' +
                '</div>' +
                '<div class="field"><label>简介</label><textarea class="textarea" id="pBio" maxlength="200" style="min-height:90px">' + esc(me.bio || '') + '</textarea></div>' +
                '<div class="form-actions"><button class="btn btn-primary" type="submit">保存资料</button></div>' +
              '</form>' +
            '</div>' +
            '<div class="form-card" style="margin-top:16px">' +
              '<h3 style="font-size:16px;margin-bottom:6px">账号信息</h3>' +
              '<p class="small muted">账号 ID：' + esc(me.id) + ' · 注册于 ' + dateTime(me.createdAt) + '</p>' +
              '<p class="small muted" style="margin-top:6px">接口地址：' + esc(CS.cfg.apiBase) + '</p>' +
            '</div>' +
          '</div>' +
        '</div>';

      /* ---------- 头像上传：选中即预览，校验通过后自动上传 ---------- */
      var avatarUploading = false;
      var avatarInput = $('#pAvatarFile');
      var avatarHint = $('#pAvatarHint');
      var avatarPreview = $('#pAvatarPreview');
      var avatarHidden = $('#pAvatar');

      function setAvatarPreview(url) {
        if (url) {
          avatarPreview.innerHTML = '<img src="' + esc(url) + '" alt="">';
        } else {
          var name = ($('#pNick') && $('#pNick').value.trim()) || '游';
          avatarPreview.textContent = name.slice(0, 1);
        }
      }

      avatarInput.addEventListener('change', function () {
        var file = avatarInput.files && avatarInput.files[0];
        if (!file) return;

        var allowed = ['image/jpeg', 'image/png', 'image/webp'];
        var extOk = /\.(jpe?g|png|webp)$/i.test(file.name);
        if (allowed.indexOf(file.type) === -1 && !extOk) {
          avatarHint.textContent = '只支持 jpg / jpeg / png / webp 格式';
          avatarInput.value = '';
          return;
        }
        if (file.size > 5 * 1024 * 1024) {
          avatarHint.textContent = '图片不能超过 5MB（当前 ' + (file.size / 1024 / 1024).toFixed(1) + 'MB）';
          avatarInput.value = '';
          return;
        }

        // 本地即时预览
        setAvatarPreview(URL.createObjectURL(file));
        avatarHint.textContent = '上传中…';
        avatarInput.disabled = true;
        avatarUploading = true;

        var fd = new FormData();
        fd.append('file', file);
        CS.api('POST', '/files/images', { form: fd }).then(function (res) {
          var url = (res && res.url) || '';
          if (!url) throw new CS.ApiError(0, '上传成功但未返回图片地址', 200);
          avatarHidden.value = url;
          setAvatarPreview(url);
          avatarHint.textContent = '上传成功，保存资料后生效';
        }).catch(function (err) {
          setAvatarPreview(avatarHidden.value);
          if (CS.handleAuthError(err)) return;
          var msg;
          if (err && err.status === 404) msg = '上传接口未就绪（HTTP 404），暂时无法更换头像';
          else if (err && err.status >= 500) msg = '上传接口异常（HTTP ' + err.status + '），请稍后再试';
          else msg = '上传失败：' + errorText(err);
          avatarHint.textContent = msg;
        }).then(function () {
          avatarUploading = false;
          avatarInput.disabled = false;
          avatarInput.value = '';
        });
      });

      $('#profileForm').addEventListener('submit', function (e) {
        e.preventDefault();
        if (avatarUploading) return toast('头像正在上传，请稍候', 'err');
        var payload = {
          nickname: $('#pNick').value.trim(),
          campus: $('#pCampus').value.trim(),
          avatarUrl: avatarHidden.value.trim(),
          bio: $('#pBio').value.trim()
        };
        if (payload.nickname.length < 2) return toast('昵称至少 2 个字', 'err');
        CS.api('PUT', '/user/me', { body: payload }).then(function (updated) {
          CS.session.setUser(updated);
          toast('资料已更新', 'ok');
          render();
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        });
      });
    }
  }

  /* ---------------- 我的收藏 ---------------- */
  function viewFavorites(root) {
    root.innerHTML =
      '<div class="page-head"><div><h1>我的收藏</h1><p>先收着，等发生活费再下手。</p></div>' +
        '<a class="btn btn-ghost" href="#/home">继续逛逛</a></div>' +
      '<div id="favList">' + skeletonHTML(4) + '</div>';

    CS.apiPage('GET', '/users/me/favorites', { query: { page: 1, size: 50 } }).then(function (pg) {
      var el = $('#favList');
      if (!el) return;
      if (!pg.records.length) {
        el.innerHTML = emptyHTML('♡', '还没有收藏任何闲置', '看到喜欢的就点一下收藏，方便回头找。', '#/home', '去逛逛');
        return;
      }
      el.innerHTML = '<div class="grid">' + pg.records.map(itemCardHTML).join('') + '</div>';
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      var el = $('#favList');
      if (el) el.innerHTML = emptyHTML('🔌', '加载失败', errorText(err), '#/favorites', '重试');
    });
  }

  /* ---------------- 登录 / 注册 ---------------- */
  function viewLogin(root, ctx) {
    if (CS.session.isLoggedIn()) {
      var redirectTo = ctx.query.redirect ? decodeURIComponent(ctx.query.redirect) : '#/home';
      location.hash = redirectTo;
      return;
    }

    root.innerHTML =
      '<div class="auth-wrap">' +
        '<aside class="auth-side">' +
          '<div><div class="brand" style="margin-bottom:34px"><span class="brand-mark">CS</span>' +
            '<span class="brand-text" style="color:#eaf4ef"><strong>CampusSwap</strong><small style="color:rgba(234,244,239,.6)">校园闲置</small></span></div>' +
            '<h2>把闲置交给<br>下一个需要它的人</h2>' +
            '<p>单校实名、当面交付。没有中间商，也没有复杂规则。</p>' +
            '<ul><li>校内学生实名发布</li><li>一物一单，状态清晰</li><li>线下面交，先验货再付款</li></ul></div>' +
          '<p class="small" style="color:rgba(234,244,239,.45)">CampusSwap · 校园二手交易平台</p>' +
        '</aside>' +
        '<div class="auth-panel">' +
          '<div class="auth-tabs"><button type="button" data-auth="login" class="active">登录</button>' +
            '<button type="button" data-auth="register">注册</button></div>' +
          '<div id="authFormWrap"></div>' +
        '</div>' +
      '</div>';

    var mode = 'login';
    var redirect = ctx.query.redirect ? decodeURIComponent(ctx.query.redirect) : '#/home';

    $$$('.auth-tabs button').forEach(function (b) {
      b.addEventListener('click', function () {
        mode = b.getAttribute('data-auth');
        $$$('.auth-tabs button').forEach(function (x) { x.classList.toggle('active', x === b); });
        paintForm();
      });
    });

    function $$$(sel) { return $$(sel, root); }

    function paintForm() {
      var wrap = $('#authFormWrap');
      if (mode === 'login') {
        wrap.innerHTML =
          '<h1>欢迎回来</h1><p class="sub">用学号或昵称登录，继续逛校园闲置。</p>' +
          '<form id="loginForm" novalidate>' +
            '<div class="field"><label>学号 / 昵称</label><input class="input" id="lAccount" placeholder="学号或昵称" autocomplete="username" /></div>' +
            '<div class="field"><label>密码</label><input class="input" id="lPassword" type="password" placeholder="8-32 位密码" autocomplete="current-password" /></div>' +
            '<button class="btn btn-primary btn-block btn-lg" type="submit">登录</button>' +
          '</form>' +
          '<div class="auth-hint">未注册？切换到「注册」，30 秒创建账号。</div>';
        $('#loginForm').addEventListener('submit', function (e) {
          e.preventDefault();
          var account = $('#lAccount').value.trim();
          var password = $('#lPassword').value;
          if (!account) return toast('请输入学号或昵称', 'err');
          if (password.length < 8) return toast('密码至少 8 位', 'err');
          // 后端 DTO：studentNo / nickname / passwordHash；同一输入同时用于学号与昵称匹配
          CS.api('POST', '/auth/login', {
            body: { studentNo: account, nickname: account, passwordHash: password }
          }).then(function (data) {
            CS.session.set(data);
            toast('欢迎回来，' + (data.nickname || data.studentNo), 'ok');
            location.hash = redirect;
            if (location.hash === redirect) render();
          }).catch(function (err) {
            toast(errorText(err), 'err');
          });
        });
      } else {
        wrap.innerHTML =
          '<h1>创建账号</h1><p class="sub">注册后可发布闲置、下单与收藏。</p>' +
          '<form id="registerForm" novalidate>' +
            '<div class="form-row">' +
              '<div class="field"><label>学号<span class="req">*</span></label><input class="input" id="rStudentNo" maxlength="20" placeholder="4-20 位学号" autocomplete="username" /></div>' +
              '<div class="field"><label>昵称<span class="req">*</span></label><input class="input" id="rNickname" maxlength="20" placeholder="同学怎么称呼你" /></div>' +
            '</div>' +
            '<div class="form-row">' +
              '<div class="field"><label>手机号<span class="req">*</span></label><input class="input" id="rPhone" maxlength="11" placeholder="11 位手机号" /></div>' +
              '<div class="field"><label>校区</label><input class="input" id="rCampus" maxlength="50" placeholder="例：紫金港校区" /></div>' +
            '</div>' +
            '<div class="field"><label>密码<span class="req">*</span></label><input class="input" id="rPassword" type="password" placeholder="8-32 位" autocomplete="new-password" /></div>' +
            '<button class="btn btn-primary btn-block btn-lg" type="submit">注册并登录</button>' +
          '</form>' +
          '<div class="auth-hint">注册即表示同意校园闲置交易规范：禁止发布违禁物品，交易请约在校内公共区域。</div>';
        $('#registerForm').addEventListener('submit', function (e) {
          e.preventDefault();
          var payload = {
            studentNo: $('#rStudentNo').value.trim(),
            nickname: $('#rNickname').value.trim(),
            phone: $('#rPhone').value.trim(),
            passwordHash: $('#rPassword').value,
            campus: $('#rCampus').value.trim()
          };
          if (payload.studentNo.length < 4) return toast('学号至少 4 位', 'err');
          if (payload.nickname.length < 2) return toast('昵称至少 2 个字', 'err');
          if (!/^1\d{10}$/.test(payload.phone)) return toast('请输入 11 位手机号', 'err');
          if (payload.passwordHash.length < 8) return toast('密码至少 8 位', 'err');
          CS.api('POST', '/auth/register', { body: payload }).then(function (data) {
            CS.session.set(data);
            toast('注册成功，欢迎加入', 'ok');
            location.hash = redirect;
            if (location.hash === redirect) render();
          }).catch(function (err) {
            toast(errorText(err), 'err');
          });
        });
      }
    }

    paintForm();
  }

  /* ---------------- 管理后台占位 ---------------- */
  function viewAdmin(root) {
    root.innerHTML =
      '<div class="page-head"><div><h1>管理后台</h1><p>商品审核、举报处理、用户管理的占位页。</p></div>' +
        '<span class="pill pill-pending">待接入</span></div>' +
      '<div class="form-card">' +
        '<h3 style="font-size:15px;margin-bottom:8px">暂无可用管理接口</h3>' +
        '<p class="small muted" style="line-height:1.9">' +
          '当前后端未提供 /admin 系列接口，本页仅保留入口与样式。接口就绪后在这里接入审核队列、举报处理与用户管理。</p>' +
      '</div>';
  }

  /* ---------------- 动作分发 ---------------- */
  var ACTIONS = {
    'favorite': function (el) {
      if (!requireLogin()) return;
      var id = el.getAttribute('data-id');
      var faved = el.getAttribute('data-fav') === '1';
      var req = faved
        ? CS.api('DELETE', '/commodities/' + encodeURIComponent(id) + '/favorite')
        : CS.api('POST', '/commodities/' + encodeURIComponent(id) + '/favorite');
      req.then(function () {
        toast(faved ? '已取消收藏' : '已加入收藏', 'ok');
        render();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        toast(errorText(err), 'err');
      });
    },

    'create-order': function (el) {
      if (!requireLogin()) return;
      var it = window.__currentItem;
      if (!it) return;
      var isMeetup = it.tradeType === 'MEETUP';
      openModal(
        '<button class="modal-close" data-action="close-modal">×</button>' +
        '<h3>确认下单</h3><p class="sub">下单后商品会为你锁定，请在 30 分钟内完成模拟支付。</p>' +
        '<div style="display:flex;gap:12px;align-items:center;background:var(--surface-2);border:1px solid var(--line);border-radius:14px;padding:12px;margin-bottom:18px">' +
          (it.cover ? '<img src="' + esc(it.cover) + '" alt="" style="width:64px;height:52px;object-fit:cover;border-radius:8px" />' : '') +
          '<div style="min-width:0"><div style="font-size:13.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">' + esc(it.title) + '</div>' +
          '<div class="price" style="font-size:17px">¥' + money(it.price) + '</div></div>' +
        '</div>' +
        '<form id="orderForm">' +
          '<div class="field"><label>交易地点' + (isMeetup ? '<span class="req">*</span>' : '') + '</label>' +
            '<input class="input" id="oTradePlace" maxlength="100" value="' + esc(it.tradePlace || '') + '" placeholder="例：紫金港校区东门" /></div>' +
          '<div class="field"><label>给卖家留言</label>' +
            '<textarea class="textarea" id="oRemark" maxlength="200" style="min-height:78px" placeholder="约个方便的时间，或说明你的需求"></textarea></div>' +
          '<div class="form-actions"><button class="btn btn-ghost" type="button" data-action="close-modal">再想想</button>' +
            '<button class="btn btn-primary" type="submit">确认下单</button></div>' +
        '</form>'
      );
      $('#orderForm').addEventListener('submit', function (e) {
        e.preventDefault();
        var place = $('#oTradePlace').value.trim();
        if (isMeetup && !place) return toast('面交请填写交易地点', 'err');
        CS.api('POST', '/orders', {
          body: { commodityId: it.id, tradePlace: place, remark: $('#oRemark').value.trim() }
        }).then(function () {
          closeModal();
          toast('下单成功，请在 30 分钟内支付', 'ok');
          navigate('#/orders');
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        });
      });
    },

    'toggle-item': function (el) {
      var id = el.getAttribute('data-id');
      var status = el.getAttribute('data-status');
      CS.api('PATCH', '/commodities/' + encodeURIComponent(id) + '/status', { body: { status: status } })
        .then(function () {
          toast(status === 'ON_SALE' ? '已重新上架' : '已下架', 'ok');
          render();
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        });
    },

    'delete-item': function (el) {
      var id = el.getAttribute('data-id');
      if (!window.confirm('确定删除这件商品吗？删除后不可恢复。')) return;
      CS.api('DELETE', '/commodities/' + encodeURIComponent(id)).then(function () {
        toast('商品已删除', 'ok');
        if ((location.hash || '').indexOf('#/item/' + id) === 0) navigate('#/my-items');
        else render();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        toast(errorText(err), 'err');
      });
    },

    'pay-order': function (el) {
      var id = el.getAttribute('data-id');
      openModal(
        '<button class="modal-close" data-action="close-modal">×</button>' +
        '<h3>模拟支付</h3><p class="sub">当前为模拟支付：点击确认即视为支付成功，商品状态将变为已售出。</p>' +
        '<div class="field"><label>支付方式</label>' +
          '<div class="radio-cards"><label class="radio-card checked"><strong>校园钱包（模拟）</strong><span>无需真实扣款</span></label></div></div>' +
        '<div class="form-actions"><button class="btn btn-ghost" type="button" data-action="close-modal">取消</button>' +
          '<button class="btn btn-primary" type="button" data-action="pay-confirm" data-id="' + esc(id) + '">确认支付</button></div>'
      );
    },

    'pay-confirm': function (el) {
      var id = el.getAttribute('data-id');
      CS.api('POST', '/orders/' + encodeURIComponent(id) + '/pay').then(function () {
        closeModal();
        toast('支付成功，记得线下验货', 'ok');
        render();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        toast(errorText(err), 'err');
      });
    },

    'cancel-order': function (el) {
      var id = el.getAttribute('data-id');
      openModal(
        '<button class="modal-close" data-action="close-modal">×</button>' +
        '<h3>取消订单</h3><p class="sub">取消后商品会重新上架，可能被其他同学买走。</p>' +
        '<form id="cancelForm"><div class="field"><label>取消原因</label>' +
          '<input class="input" id="cReason" maxlength="100" placeholder="选填，例：临时不需要了" /></div>' +
          '<div class="form-actions"><button class="btn btn-ghost" type="button" data-action="close-modal">保留订单</button>' +
          '<button class="btn btn-danger" type="submit">确认取消</button></div></form>'
      );
      $('#cancelForm').addEventListener('submit', function (e) {
        e.preventDefault();
        CS.api('POST', '/orders/' + encodeURIComponent(id) + '/cancel', {
          body: { reason: $('#cReason').value.trim() || '买家取消' }
        }).then(function () {
          closeModal();
          toast('订单已取消', 'ok');
          render();
        }).catch(function (err) {
          toast(errorText(err), 'err');
        });
      });
    },

    'confirm-order': function (el) {
      var id = el.getAttribute('data-id');
      if (!window.confirm('确认已经当面收到商品且无问题？确认后订单完成。')) return;
      CS.api('POST', '/orders/' + encodeURIComponent(id) + '/confirm').then(function () {
        toast('交易完成，感谢使用 CampusSwap', 'ok');
        render();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        toast(errorText(err), 'err');
      });
    },

    'order-detail': function (el) {
      var id = el.getAttribute('data-id');
      openModal('<button class="modal-close" data-action="close-modal">×</button><h3>订单详情</h3><p class="sub">加载中…</p>');
      CS.api('GET', '/orders/' + encodeURIComponent(id)).then(function (o) {
        var c = o.commodity || {};
        openModal(
          '<button class="modal-close" data-action="close-modal">×</button>' +
          '<h3>订单详情</h3><p class="sub">' + esc(o.orderNo) + ' · ' + dateTime(o.createdAt) + ' 下单</p>' +
          '<div style="display:flex;gap:12px;align-items:center;background:var(--surface-2);border:1px solid var(--line);border-radius:14px;padding:12px;margin-bottom:16px">' +
            (o.commodityCover ? '<img src="' + esc(o.commodityCover) + '" alt="" style="width:64px;height:52px;object-fit:cover;border-radius:8px" />' : '') +
            '<div style="min-width:0"><div style="font-size:13.5px;font-weight:600">' + esc(o.commodityTitle) + '</div>' +
              '<div class="price" style="font-size:17px">¥' + money(o.price) + '</div></div>' +
          '</div>' +
          '<dl class="spec-grid">' +
            '<div class="spec"><dt>订单状态</dt><dd>' + ORDER_STATUS[o.status] + '</dd></div>' +
            '<div class="spec"><dt>交易方式</dt><dd>' + (TRADE[c.tradeType] || '面交') + '</dd></div>' +
            '<div class="spec"><dt>交易地点</dt><dd>' + esc(o.tradePlace || '未约定') + '</dd></div>' +
            '<div class="spec"><dt>支付时间</dt><dd>' + dateTime(o.paidAt) + '</dd></div>' +
            '<div class="spec"><dt>买家</dt><dd>' + esc(o.buyerNickname) + '</dd></div>' +
            '<div class="spec"><dt>卖家</dt><dd>' + esc(o.sellerNickname) + '</dd></div>' +
            '<div class="spec" style="grid-column:1/-1"><dt>留言</dt><dd>' + esc(o.remark || '无') + '</dd></div>' +
          '</dl>' +
          '<div class="form-actions"><button class="btn btn-ghost" type="button" data-action="close-modal">关闭</button></div>'
        );
      }).catch(function (err) {
        toast(errorText(err), 'err');
        closeModal();
      });
    },

    'contact-seller': function (el) {
      if (!requireLogin()) return;
      var id = el.getAttribute('data-id');
      el.disabled = true;
      CS.api('POST', '/conversations', { body: { commodityId: id } }).then(function (conv) {
        location.hash = '#/messages/' + conv.id;
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        el.disabled = false;
        toast(errorText(err), 'err');
      });
    },

    'logout': function () {
      // 先发请求（此时请求头已带上当前 token），随后立即清本地状态：
      // 无论接口成功、失败、超时还是返回空/非 JSON，都不能把用户卡在已登录状态。
      CS.api('POST', '/auth/logout').catch(function () {});
      CS.session.clear();
      toast('已退出登录');
      navigate('#/login');
    },

    'close-modal': function () { closeModal(); }
  };

  document.addEventListener('click', function (e) {
    var el = e.target.closest ? e.target.closest('[data-action]') : null;
    if (!el) return;
    var name = el.getAttribute('data-action');
    if (!ACTIONS[name]) return;
    e.preventDefault();
    ACTIONS[name](el, e);
  });

  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape' && modalRoot.classList.contains('open')) closeModal();
  });

  /* ---------------- 启动 ---------------- */
  function bootstrap() {
    updateChrome('');
    var p = parseHash();
    var needLogin = ROUTES.some(function (r) { return p.path.match(r.re) && r.auth; });
    if (needLogin && !CS.session.isLoggedIn()) {
      location.hash = '#/login?redirect=' + encodeURIComponent(location.hash || '#/home');
      return;
    }
    CS.api('GET', '/categories').then(function (list) {
      state.categories = list || [];
    }).catch(function () {
      state.categories = [];
    }).then(function () {
      render();
    });
  }

  window.addEventListener('hashchange', render);
  bootstrap();
})();
