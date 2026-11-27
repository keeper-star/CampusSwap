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

  // 商品主键兼容：详情/我的商品返回 id，收藏列表返回 itemId（历史版本为 commodityId）
  function itemId(it) {
    if (!it) return '';
    if (it.id != null && it.id !== '') return it.id;
    if (it.itemId != null && it.itemId !== '') return it.itemId;
    if (it.commodityId != null && it.commodityId !== '') return it.commodityId;
    return '';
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
    PENDING_SHIP: '待发货',
    PAID: '待收货',
    COMPLETED: '已完成',
    CANCELLED: '已取消',
    REJECTED: '已拒绝'
  };
  var ORDER_PILL = {
    PENDING_PAYMENT: 'pill-pending',
    PENDING_SHIP: 'pill-ship',
    PAID: 'pill-paid',
    COMPLETED: 'pill-done',
    CANCELLED: 'pill-cancel',
    REJECTED: 'pill-reject'
  };
  var CAT_ICON = {
    '数码电子': '📱', '图书教材': '📚', '运动户外': '🏸',
    '宿舍家居': '🛋️', '服饰鞋包': '👕', '其他闲置': '✨'
  };

  function catIcon(name) { return CAT_ICON[name] || '◈'; }

  // 后端 /categories 返回平表：一级 parentId=0，二级 parentId=一级 id
  function buildCategoryGroups() {
    var roots = [];
    var map = {};
    state.categories.forEach(function (c) {
      if (Number(c.parentId) === 0 || c.parentId == null) {
        var r = { id: c.id, name: c.name, icon: c.iconUrl || catIcon(c.name), children: [] };
        roots.push(r);
        map[String(c.id)] = r;
      }
    });
    state.categories.forEach(function (c) {
      if (Number(c.parentId) !== 0 && c.parentId != null && map[String(c.parentId)]) {
        map[String(c.parentId)].children.push({ id: c.id, name: c.name });
      }
    });
    return { roots: roots, map: map };
  }

  function avatarHTML(user, size) {
    var cls = 'avatar' + (size ? ' avatar-' + size : '');
    var src = user && (user.avatar || user.avatarUrl);
    if (src) {
      return '<span class="' + cls + '"><img src="' + esc(src) + '" alt=""></span>';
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

  /* 顶栏「消息」上的未读总数：所有会话 unread 之和 */
  var unreadTotal = 0;
  var unreadRefreshSeq = 0;

  function setNavUnread(n) {
    unreadTotal = Math.max(0, Number(n) || 0);
    var el = document.getElementById('navUnread');
    if (!el) return;
    el.textContent = unreadTotal > 99 ? '99+' : String(unreadTotal);
    el.hidden = unreadTotal === 0;
    var link = el.parentNode;
    if (link) link.setAttribute('aria-label', unreadTotal ? '消息，' + unreadTotal + ' 条未读' : '消息');
  }

  /* 从服务端重新拉取未读总数；seq 用来丢弃过期响应，避免覆盖新推送的计数 */
  function refreshUnreadCount() {
    if (!CS.session.isLoggedIn()) { setNavUnread(0); return Promise.resolve(); }
    var seq = ++unreadRefreshSeq;
    return CS.api('GET', '/conversations', { query: { page: 1, size: 50 } }).then(function (list) {
      if (seq !== unreadRefreshSeq) return;
      var total = 0;
      (list || []).forEach(function (c) { total += Number(c.unread) || 0; });
      setNavUnread(total);
    }).catch(function (err) {
      if (CS.handleAuthError(err)) setNavUnread(0);
    });
  }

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
    updateMockBanner();
  }

  function updateMockBanner() {
    var banner = document.getElementById('mockBanner');
    if (!banner) return;
    banner.classList.toggle('hidden', !CS.isMock());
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
    { re: /^\/favorites\/?$/, view: viewFavorites, nav: 'favorites', auth: true },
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
    // 收藏列表不带 status，缺省时退回展示成色，避免出现 undefined 文案
    var statusBadge = (it.status && it.status !== 'ON_SALE')
      ? '<span class="badge ' + (it.status === 'SOLD' ? 'badge-sold' : 'badge-off') + '">' + (ITEM_STATUS[it.status] || '') + '</span>'
      : '<span class="badge badge-cond">' + (CONDITION[it.condition] || '成色未知') + '</span>';
    var sellerName = it.sellerNickname || it.nickname || '匿名同学';
    var ago = timeAgo(it.createdAt);
    return '<article class="card">' +
      '<a class="card-media" href="#/item/' + esc(itemId(it)) + '">' + coverHTML(it.coverUrl) + statusBadge + '</a>' +
      '<div class="card-body">' +
        '<h3 class="card-title"><a href="#/item/' + esc(itemId(it)) + '">' + esc(it.title) + '</a></h3>' +
        '<div class="card-price"><span class="price"><small>¥</small>' + money(it.price) + '</span>' +
          (it.originalPrice ? '<span class="price-origin">¥' + money(it.originalPrice) + '</span>' : '') +
        '</div>' +
        '<div class="card-meta"><span>' + esc(it.campus || '校内') + '</span><span class="dot-sep">·</span>' +
          '<span>' + (TRADE[it.tradeMode] || '面交') + '</span>' +
          (ago ? '<span class="dot-sep">·</span><span>' + ago + '</span>' : '') + '</div>' +
        '<div class="card-seller">' + avatarHTML({ nickname: sellerName, avatar: it.avatarUrl }, 'sm') +
          '<span>' + esc(sellerName) + '</span>' +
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
    var groups = buildCategoryGroups();
    var selId = f.categoryId ? String(f.categoryId) : '';
    var selRoot = '';
    groups.roots.forEach(function (r) {
      if (String(r.id) === selId || r.children.some(function (ch) { return String(ch.id) === selId; })) {
        selRoot = String(r.id);
      }
    });

    var catChips = '<a class="chip ' + (!selId ? 'active' : '') + '" href="' + homeHash({ categoryId: '', page: 1 }) + '">全部</a>';
    groups.roots.forEach(function (c) {
      var active = selRoot === String(c.id);
      // 已选中该一级时再点一次回到全部
      var href = active && selId === String(c.id)
        ? homeHash({ categoryId: '', page: 1 })
        : homeHash({ categoryId: c.id, page: 1 });
      catChips += '<a class="chip ' + (active ? 'active' : '') + '" href="' + href + '">' +
        '<span class="ico">' + esc(c.icon) + '</span>' + esc(c.name) + '</a>';
    });

    var subChips = '';
    if (selRoot && groups.map[selRoot]) {
      groups.map[selRoot].children.forEach(function (ch) {
        subChips += '<a class="chip chip-sub ' + (selId === String(ch.id) ? 'active' : '') + '" href="' +
          homeHash({ categoryId: ch.id, page: 1 }) + '">' + esc(ch.name) + '</a>';
      });
    }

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
        (subChips ? '<div class="subcategory-strip">' + subChips + '</div>' : '') +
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
      tradeMode: f.tradeType,
      sort: f.sort,
      page: f.page,
      size: 12
    };
    CS.api('GET', '/commodities', { query: query }).then(function (pg) {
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
      CS.api('GET', '/users/' + encodeURIComponent(it.sellerId)).then(function (u) {
        it.sellerProfile = {
          nickname: it.sellerNickname || u.nickname,
          avatar: it.avatarUrl || u.avatarUrl,
          creditScore: u.creditScore,
          onSaleCount: u.onSaleCount,
          soldCount: u.soldCount
        };
        renderDetail(it);
      }).catch(function () {});
    }).catch(function (err) {
      if (err && err.code === 40101) { CS.handleAuthError(err); return; }
      root.innerHTML = emptyHTML('📦', '没有找到这件闲置', err && err.code === 40401 ? '它可能已经被删除或下架了。' : errorText(err), '#/home', '回首页看看');
    });
  }

  function renderDetail(it) {
    var me = currentUser();
    var isOwner = me && it.sellerId === me.id;
    var images = it.images && it.images.length ? it.images : [it.coverUrl].filter(Boolean);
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
        '<a class="btn btn-soft" href="#/publish?id=' + esc(itemId(it)) + '">编辑商品</a>' +
        (it.status === 'ON_SALE'
          ? '<button class="btn btn-ghost" data-action="toggle-item" data-id="' + esc(itemId(it)) + '" data-status="OFF_SHELF">下架</button>'
          : it.status === 'OFF_SHELF'
            ? '<button class="btn btn-ghost" data-action="toggle-item" data-id="' + esc(itemId(it)) + '" data-status="ON_SALE">重新上架</button>'
            : '') +
        '<button class="btn btn-danger" data-action="delete-item" data-id="' + esc(itemId(it)) + '">删除</button>' +
      '</div>';
    } else {
      var favCls = it.favorited ? ' active' : '';
      var buyDisabled = it.status !== 'ON_SALE' || !!it.activeOrderId;
      actions = '<div class="detail-actions">' +
        '<button class="btn btn-ghost fav-btn' + favCls + '" data-action="favorite" data-id="' + esc(itemId(it)) + '" data-fav="' + (it.favorited ? '1' : '0') + '">' +
          (it.favorited ? '♥ 已收藏' : '♡ 收藏') + '（' + (it.favoriteCount || 0) + '）</button>' +
        '<button class="btn btn-primary" data-action="create-order" data-id="' + esc(itemId(it)) + '" ' + (buyDisabled ? 'disabled' : '') + '>' +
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
            '<span class="badge">' + (TRADE[it.tradeMode] || '面交') + '</span>' +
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
            '<div class="spec"><dt>交易方式</dt><dd>' + (TRADE[it.tradeMode] || '面交') + '</dd></div>' +
            '<div class="spec" style="grid-column:1/-1"><dt>交付地点</dt><dd>' + esc(it.location || '下单后与卖家约定') + '</dd></div>' +
          '</dl>' +
          actions +
          '<div class="seller-card">' +
            (function () {
              var sp = it.sellerProfile || { nickname: it.sellerNickname, avatar: it.avatarUrl, creditScore: 100 };
              return avatarHTML(sp) +
                '<div class="info"><div class="name">' + esc(sp.nickname) + (isOwner ? '<span class="badge" style="margin-left:6px">我发布的</span>' : '') + '</div>' +
                '<div class="sub">信用分 ' + (sp.creditScore == null ? '—' : sp.creditScore) +
                  ' · 在售 ' + (sp.onSaleCount == null ? '—' : sp.onSaleCount) + ' 件 · 已卖出 ' + (sp.soldCount == null ? '—' : sp.soldCount) + ' 件</div></div>' +
                (isOwner ? '' : '<button class="btn btn-ghost btn-sm" data-action="consult" data-id="' + esc(itemId(it)) + '" data-peer="' + esc(it.sellerId) + '">留言咨询</button>');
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
              '<p class="hint">支持 jpg / jpeg / png / webp，第一张为封面。' + (CS.isMock() ? '演示模式下上传会生成占位图。' : '') + '</p>' +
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
          tradeMode: model.tradeType,
          campus: $('#fCampus').value.trim(),
          location: $('#fPlace').value.trim(),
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
          toast(editId ? '已保存修改' : '发布成功', 'ok');
          // 后端已 save 入库，但回显的 ItemPublishVo 可能未带 id：
          // 有 id 跳详情；没有 id 时回首页，避免 #/item/null
          var targetId = (saved && saved.id) || editId;
          navigate(targetId ? '#/item/' + targetId : '#/home');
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

      if (CS.isMock()) {
        // 演示模式：本地读取为 dataURL，避免依赖后端上传接口
        var reader = new FileReader();
        reader.onload = function () {
          model.images.push(reader.result);
          paint();
        };
        reader.readAsDataURL(file);
        return;
      }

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
        model.tradeType = it.tradeMode;
        model.campus = it.campus || model.campus;
        model.tradePlace = it.location || '';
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

    CS.api('GET', '/users/me/commodities', { query: { status: status, page: 1, size: 50 } }).then(function (pg) {
      var el = $('#myItemsList');
      if (!el) return;
      if (!pg.records.length) {
        el.innerHTML = emptyHTML('📦', '还没有发布过闲置', '把宿舍里用不上的东西发出来，让它继续被需要。', '#/publish', '发布第一件');
        return;
      }
      el.innerHTML = '<div class="list-rows">' + pg.records.map(function (it) {
        var pill = it.status === 'ON_SALE' ? 'pill-onsale' : it.status === 'SOLD' ? 'pill-sold' : 'pill-off';
        return '<div class="row-item">' +
          '<a class="row-thumb" href="#/item/' + esc(itemId(it)) + '">' +
            (it.coverUrl ? '<img src="' + esc(it.coverUrl) + '" alt="" onerror="this.remove()">' : '') +
          '</a>' +
          '<div class="row-main">' +
            '<h3><a href="#/item/' + esc(itemId(it)) + '">' + esc(it.title) + '</a></h3>' +
            '<div class="meta"><span class="pill ' + pill + '">' + ITEM_STATUS[it.status] + '</span>' +
              '<span class="price" style="font-size:15px">¥' + money(it.price) + '</span>' +
              '<span>浏览 ' + (it.viewCount || 0) + '</span><span>收藏 ' + (it.favoriteCount || 0) + '</span>' +
              '<span>' + timeAgo(it.createdAt) + '</span></div>' +
          '</div>' +
          '<div class="row-actions">' +
            '<a class="btn btn-ghost btn-sm" href="#/item/' + esc(itemId(it)) + '">查看</a>' +
            (it.status !== 'SOLD' ? '<a class="btn btn-soft btn-sm" href="#/publish?id=' + esc(itemId(it)) + '">编辑</a>' : '') +
            (it.status === 'ON_SALE'
              ? '<button class="btn btn-ghost btn-sm" data-action="toggle-item" data-id="' + esc(itemId(it)) + '" data-status="OFF_SHELF">下架</button>'
              : it.status === 'OFF_SHELF'
                ? '<button class="btn btn-ghost btn-sm" data-action="toggle-item" data-id="' + esc(itemId(it)) + '" data-status="ON_SALE">上架</button>'
                : '') +
            '<button class="btn btn-danger btn-sm" data-action="delete-item" data-id="' + esc(itemId(it)) + '">删除</button>' +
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
    var statusOpts = [['', '全部状态'], ['PENDING_PAYMENT', '待支付'], ['PENDING_SHIP', '待发货'], ['PAID', '待收货'], ['COMPLETED', '已完成'], ['CANCELLED', '已取消'], ['REJECTED', '已拒绝']]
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
      '<div class="page-head"><div><h1>我的交易</h1><p>下单后 30 分钟内完成支付；付款后卖家发货，你再确认收货。</p></div>' +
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

    CS.api('GET', '/orders', { query: { role: role, status: status, page: 1, size: 30 } }).then(function (pg) {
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
          var left = remainMinutes(o.expireAt);
          note = isBuyer
            ? (left <= 0 ? '支付窗口已过期，请重新下单' : ('请在 ' + left + ' 分钟内完成支付，超时自动取消'))
            : '等待买家支付，卖家暂无需操作';
        } else if (o.status === 'PENDING_SHIP') {
          note = isBuyer ? '已支付，等待卖家发货' : '买家已付款，请尽快「发货」或「拒绝发货」';
        } else if (o.status === 'PAID') {
          note = isBuyer ? '卖家已发货，与卖家当面交付后点击「确认收货」' : '已发货，等待买家确认收货';
        } else if (o.status === 'COMPLETED') {
          note = '交易已完成 · ' + dateTime(o.completedAt);
        } else if (o.status === 'REJECTED') {
          note = '卖家拒绝发货' + (o.rejectReason ? ' · 理由：' + o.rejectReason : '') + '，商品已重新上架';
        } else {
          note = '已取消' + (o.cancelReason ? ' · ' + o.cancelReason : '');
        }

        var actions = '';
        if (role === 'seller' && o.status === 'PENDING_SHIP') {
          actions = '<button class="btn btn-primary btn-sm" data-action="ship-order" data-id="' + esc(o.id) + '">发货</button>' +
            '<button class="btn btn-ghost btn-sm" data-action="reject-order" data-id="' + esc(o.id) + '">拒绝发货</button>';
        } else if (isBuyer && role === 'buyer') {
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
              ' · ' + esc(o.agreePlace || '地点待约定') + ' · 下单于 ' + dateTime(o.createdAt) + '</div></div>' +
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

  /* ---------------- 实时消息（WebSocket） ----------------
     约定：ws(s)://<host>/ws?token=<登录 token>
     服务端推送：{"type":"NEW_MESSAGE","data":{消息对象，字段同 4.4}}
     心跳：客户端每 30s 发送 {"type":"PING"}，服务端可回 {"type":"PONG"} 或忽略
     后端未实现时连接失败会静默退避重连，不影响页面其它功能 */
  var WS_PATH = '/ws';
  var wsState = { sock: null, timer: null, retry: 0, ping: null, listeners: [] };
  var liveChat = { conversationId: '' };

  function wsUrl() {
    var proto = location.protocol === 'https:' ? 'wss://' : 'ws://';
    return proto + location.host + WS_PATH + '?token=' + encodeURIComponent(CS.session.token || '');
  }

  function wsOn(fn) { wsState.listeners.push(fn); }

  function wsEmit(msg) {
    wsState.listeners.forEach(function (fn) {
      try { fn(msg); } catch (e) { /* 单个监听器异常不影响其它逻辑 */ }
    });
  }

  function wsConnect() {
    if (!CS.session.isLoggedIn()) return;
    if (wsState.sock && (wsState.sock.readyState === 0 || wsState.sock.readyState === 1)) return;
    var sock;
    try {
      sock = new WebSocket(wsUrl());
    } catch (e) {
      wsReconnect();
      return;
    }
    wsState.sock = sock;
    sock.onopen = function () {
      wsState.retry = 0;
      // 连接建立（含断线重连）后与服务端对一次账，补上离线期间漏掉的未读
      refreshUnreadCount();
      if (wsState.ping) clearInterval(wsState.ping);
      wsState.ping = setInterval(function () {
        if (sock.readyState === 1) {
          try { sock.send(JSON.stringify({ type: 'PING' })); } catch (e) { /* ignore */ }
        }
      }, 30000);
    };
    sock.onmessage = function (ev) {
      var data;
      try { data = JSON.parse(ev.data); } catch (e) { return; }
      if (data && data.type) wsEmit(data);
    };
    sock.onclose = function () {
      wsState.sock = null;
      if (wsState.ping) { clearInterval(wsState.ping); wsState.ping = null; }
      wsReconnect();
    };
    sock.onerror = function () { /* 交给 onclose 统一退避重连 */ };
  }

  function wsReconnect() {
    if (!CS.session.isLoggedIn() || wsState.timer) return;
    var delay = Math.min(30000, 1000 * Math.pow(2, Math.min(wsState.retry, 5)));
    wsState.retry += 1;
    wsState.timer = setTimeout(function () {
      wsState.timer = null;
      wsConnect();
    }, delay);
  }

  function wsStop() {
    if (wsState.timer) { clearTimeout(wsState.timer); wsState.timer = null; }
    if (wsState.ping) { clearInterval(wsState.ping); wsState.ping = null; }
    if (wsState.sock) {
      try { wsState.sock.close(); } catch (e) { /* ignore */ }
      wsState.sock = null;
    }
    wsState.retry = 0;
  }

  function chatBubbleHTML(m) {
    var me = currentUser() || {};
    var mine = String(m.senderId) === String(me.id);
    if (mine) {
      return '<div class="msg mine" data-msg-id="' + esc(m.id) + '"><div class="msg-bubble">' +
        esc(m.content) + '</div></div>';
    }
    return '<div class="msg" data-msg-id="' + esc(m.id) + '"><div class="msg-bubble">' + esc(m.content) + '</div>' +
      '<div class="msg-time">' + dateTime(m.createdAt) + '</div></div>';
  }

  /* 收到服务端推送：更新当前会话气泡 + 左侧列表摘要/未读 */
  wsOn(function (msg) {
    if (msg.type !== 'NEW_MESSAGE' || !msg.data) return;
    var m = msg.data;
    if (m.conversationId == null) return;
    var cid = String(m.conversationId);
    var me = currentUser() || {};
    var link = document.querySelector('.im-item[href="#/messages/' + cid + '"]');

    if (link) {
      var preview = link.querySelector('.im-preview');
      if (preview) preview.textContent = m.content || '';
      var time = link.querySelector('.im-time');
      if (time) time.textContent = timeAgo(m.createdAt);
    }

    if (liveChat.conversationId && liveChat.conversationId === cid) {
      var box = $('#imMsgs');
      if (box && !box.querySelector('[data-msg-id="' + m.id + '"]')) {
        box.insertAdjacentHTML('beforeend', chatBubbleHTML(m));
        box.scrollTop = box.scrollHeight;
      }
      if (String(m.senderId) !== String(me.id)) {
        CS.api('POST', '/conversations/' + encodeURIComponent(cid) + '/read').then(function () {
          setNavUnread(unreadTotal - 1); // 对方刚发来的这条已被自动标记已读
        }).catch(function () {});
      }
      return;
    }

    if (String(m.senderId) !== String(me.id)) {
      setNavUnread(unreadTotal + 1); // 无论当前在哪个页面，顶栏总数都要 +1
      if (link) {
        var badge = link.querySelector('.unread');
        if (badge) {
          badge.textContent = String((Number(badge.textContent) || 0) + 1);
        } else {
          link.insertAdjacentHTML('beforeend', '<span class="unread">1</span>');
        }
      }
    }
  });

  /* ---------------- 消息 ---------------- */
  function viewMessages(root, ctx) {
    var activeId = ctx.params && ctx.params[1] ? ctx.params[1].replace(/^\//, '') : '';
    liveChat.conversationId = '';

    root.innerHTML =
      '<div class="page-head"><div><h1>消息</h1><p>围绕商品的买卖沟通，约好时间地点再线下交付。</p></div></div>' +
      '<div class="im" id="imRoot">' +
        '<div class="im-list">' +
          '<div class="skeleton" style="height:72px;margin-bottom:10px"></div>' +
          '<div class="skeleton" style="height:72px"></div>' +
        '</div>' +
        '<div class="im-main"><div class="im-empty">加载中…</div></div>' +
      '</div>';

    CS.api('GET', '/conversations', { query: { page: 1, size: 50 } }).then(function (list) {
      paintList(list || []);
      // 用同一份列表数据同步顶栏总数，避免重复请求和过期响应覆盖
      unreadRefreshSeq += 1;
      setNavUnread((list || []).reduce(function (sum, c) { return sum + (Number(c.unread) || 0); }, 0));
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      var box = $('#imRoot');
      if (!box) return;
      box.innerHTML =
        '<div class="im-list"><div class="im-empty">暂无会话</div></div>' +
        '<div class="im-main"><div class="im-empty">会话功能暂不可用<br><span class="small">' +
          esc(errorText(err)) + '</span></div></div>';
    });

    function paintList(list) {
      var box = $('#imRoot');
      if (!box) return;
      // 建会话时后端按发起人视角存了「您与XX的会话」，这里按当前查看者的对方重新生成
      function previewOf(c) {
        var p = c.lastMessagePreview;
        if (!p || /^您与.*的会话$/.test(p)) {
          return '您与' + (c.peerName || '对方') + '的会话';
        }
        return p;
      }
      var listHTML = list.length ? list.map(function (c) {
        return '<a class="im-item ' + (String(c.id) === String(activeId) ? 'active' : '') + '" href="#/messages/' + esc(c.id) + '">' +
          avatarHTML({ nickname: c.peerName, avatar: c.peerAvatar }) +
          '<div class="im-body"><div class="im-top"><span class="im-name">' + esc(c.peerName) + '</span>' +
            '<span class="im-time">' + timeAgo(c.lastMessageAt) + '</span></div>' +
            '<div class="im-preview">' + esc(previewOf(c)) + '</div>' +
            '<div class="im-ref">关于：' + esc(c.itemTitle || '') + '</div></div>' +
          (c.unread ? '<span class="unread">' + c.unread + '</span>' : '') +
        '</a>';
      }).join('') : '<div class="im-empty">还没有会话<br><span class="small">从商品详情页发起咨询后，会话会出现在这里。</span></div>';

      box.innerHTML = '<div class="im-list">' + listHTML + '</div>' +
        '<div class="im-main" id="imMain"><div class="im-empty">' +
          (activeId ? '加载中…' : '选择左侧会话开始沟通<br><span class="small">消息仅用于交易沟通，请勿发送违规内容。</span>') +
        '</div></div>';

      if (!activeId) return;
      var active = list.filter(function (c) { return String(c.id) === String(activeId); })[0];
      if (active) {
        paintChat(active);
        return;
      }
      CS.api('GET', '/conversations/' + encodeURIComponent(activeId)).then(function (c) {
        if (c) paintChat(c);
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        var main = $('#imMain');
        if (main) main.innerHTML = '<div class="im-empty">会话不存在或无权查看</div>';
      });
    }

    function paintChat(active) {
      var main = $('#imMain');
      if (!main) return;
      liveChat.conversationId = String(active.id);
      main.innerHTML = '<div class="im-empty">加载消息…</div>';
      CS.api('GET', '/conversations/' + encodeURIComponent(active.id) + '/messages',
        { query: { page: 1, size: 50 } }).then(function (msgs) {
        var box = $('#imMain');
        if (!box) return;
        var list = (msgs || []).slice().reverse();
        box.innerHTML =
          '<div class="im-head">' + avatarHTML({ nickname: active.peerName, avatar: active.peerAvatar }) +
            '<div><h3>' + esc(active.peerName) + '</h3><div class="sub">' +
            '<a href="#/item/' + esc(active.itemId) + '" style="color:var(--primary)">' + esc(active.itemTitle) + '</a></div></div>' +
          '</div>' +
          '<div class="im-msgs" id="imMsgs">' +
            (list.length ? list.map(chatBubbleHTML).join('') : '<div class="im-empty">还没有消息，先打个招呼吧</div>') +
          '</div>' +
          '<form class="im-compose" id="imForm">' +
            '<input class="input" id="imInput" maxlength="500" placeholder="说点什么，约个时间地点…" autocomplete="off" />' +
            '<button class="btn btn-primary" type="submit">发送</button>' +
          '</form>';
        var msgsEl = $('#imMsgs');
        if (msgsEl) msgsEl.scrollTop = msgsEl.scrollHeight;
        var cid = String(active.id);
        CS.api('POST', '/conversations/' + encodeURIComponent(cid) + '/read').then(function () {
          // 已读成功后，清掉该会话的红点，并从顶栏总数里减去对应数量
          var item = document.querySelector('.im-item[href="#/messages/' + cid + '"]');
          var badge = item && item.querySelector('.unread');
          if (badge) {
            var n = Number(badge.textContent) || 0;
            badge.remove();
            setNavUnread(unreadTotal - n);
          }
        }).catch(function () {});

        var form = $('#imForm');
        form.addEventListener('submit', function (e) {
          e.preventDefault();
          var input = $('#imInput');
          var text = input.value.trim();
          if (!text) return;
          if (text.length > 500) { toast('消息不超过 500 字', 'err'); return; }
          var btn = form.querySelector('button[type="submit"]');
          if (btn) btn.disabled = true;
          CS.api('POST', '/conversations/' + encodeURIComponent(active.id) + '/messages',
            { body: { content: text, type: 'TEXT' } }).then(function (msg) {
            input.value = '';
            var mbox = $('#imMsgs');
            if (mbox && msg) {
              mbox.insertAdjacentHTML('beforeend', chatBubbleHTML(msg));
              mbox.scrollTop = mbox.scrollHeight;
            }
          }).catch(function (err) {
            if (CS.handleAuthError(err)) return;
            toast(errorText(err), 'err');
          }).then(function () {
            if (btn) btn.disabled = false;
          });
        });
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        var box = $('#imMain');
        if (box) box.innerHTML = '<div class="im-empty">消息加载失败<br><span class="small">' + esc(errorText(err)) + '</span></div>';
      });
    }
  }

  /* ---------------- 个人中心 ---------------- */
  function viewMe(root) {
    var cached = currentUser();
    root.innerHTML = '<div class="profile-grid"><div class="skeleton" style="height:420px"></div><div class="skeleton" style="height:420px"></div></div>';

    Promise.all([
      CS.api('GET', '/user/me'),
      cached && cached.id ? CS.api('GET', '/users/' + encodeURIComponent(cached.id)).catch(function () { return null; }) : Promise.resolve(null)
    ]).then(function (res) {
      var me = CS.session.setUser(res[0]) || res[0];
      updateChrome('me');
      var pub = res[1] || {};
      paint(me, pub);
    }).catch(function (err) {
      if (CS.handleAuthError(err)) return;
      root.innerHTML = emptyHTML('🔌', '资料加载失败', errorText(err), '#/home', '回首页');
    });

    function paint(me, pub) {
      var avatarUrl = me.avatar || me.avatarUrl || '';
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
                  '<div class="avatar-edit" id="avatarEdit" title="点击上传新头像">' +
                    '<span class="avatar avatar-lg" id="avatarBox">' +
                      (avatarUrl ? '<img src="' + esc(avatarUrl) + '" alt="" />' : esc((me.nickname || '游').slice(0, 1))) +
                    '</span>' +
                    '<span class="avatar-tip" id="avatarTip">点击更换</span>' +
                  '</div>' +
                  '<input type="file" id="avatarFile" accept="image/jpeg,image/png,image/webp" hidden />' +
                  '<p class="small muted" style="margin-top:6px">支持 jpg / png / webp，不超过 5MB</p>' +
                '</div>' +
                '<div class="field"><label>简介</label><textarea class="textarea" id="pBio" maxlength="200" style="min-height:90px">' + esc(me.bio || '') + '</textarea></div>' +
                '<div class="form-actions"><button class="btn btn-primary" type="submit">保存资料</button></div>' +
              '</form>' +
            '</div>' +
            '<div class="form-card" style="margin-top:16px">' +
              '<h3 style="font-size:16px;margin-bottom:6px">账号信息</h3>' +
              '<p class="small muted">账号 ID：' + esc(me.id) + ' · 注册于 ' + dateTime(me.createdAt) + '</p>' +
            '</div>' +
          '</div>' +
        '</div>';

      $('#profileForm').addEventListener('submit', function (e) {
        e.preventDefault();
        var payload = {
          nickname: $('#pNick').value.trim(),
          campus: $('#pCampus').value.trim(),
          avatar: avatarUrl,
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

      var avatarEdit = $('#avatarEdit');
      var avatarFile = $('#avatarFile');

      function paintAvatar() {
        var box = $('#avatarBox');
        if (!box) return;
        box.innerHTML = avatarUrl
          ? '<img src="' + esc(avatarUrl) + '" alt="" />'
          : esc((me.nickname || '游').slice(0, 1));
      }

      avatarEdit.addEventListener('click', function () {
        if (avatarEdit.classList.contains('loading')) return;
        avatarFile.click();
      });

      avatarFile.addEventListener('change', function () {
        var file = avatarFile.files && avatarFile.files[0];
        avatarFile.value = '';
        if (!file) return;
        if (['image/jpeg', 'image/png', 'image/webp'].indexOf(file.type) < 0) {
          toast('仅支持 jpg / png / webp', 'err');
          return;
        }
        if (file.size > 5 * 1024 * 1024) {
          toast('头像不能超过 5MB', 'err');
          return;
        }
        var fd = new FormData();
        fd.append('file', file);
        avatarEdit.classList.add('loading');
        $('#avatarTip').textContent = '上传中…';
        CS.api('POST', '/files/images', { form: fd }).then(function (res) {
          avatarUrl = res.url;
          paintAvatar();
          toast('头像已上传，保存后生效', 'ok');
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        }).then(function () {
          avatarEdit.classList.remove('loading');
          var tip = $('#avatarTip');
          if (tip) tip.textContent = '点击更换';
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

    CS.api('GET', '/users/me/favorites', { query: { page: 1, size: 50 } }).then(function (pg) {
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
          '<h1>欢迎回来</h1><p class="sub">用用户名或手机号登录，继续逛校园闲置。</p>' +
          '<form id="loginForm" novalidate>' +
            '<div class="field"><label>账号</label><input class="input" id="lAccount" placeholder="用户名 / 手机号" autocomplete="username" /></div>' +
            '<div class="field"><label>密码</label><input class="input" id="lPassword" type="password" placeholder="8-32 位密码" autocomplete="current-password" /></div>' +
            '<button class="btn btn-primary btn-block btn-lg" type="submit">登录</button>' +
          '</form>' +
          '<div class="auth-hint">' + (CS.isMock()
            ? '当前为演示模式：任意已存在的用户名（如 <b>linxiaoman</b>）配任意 8 位以上密码即可登录。'
            : '未注册？切换到「注册」，30 秒创建账号。') + '</div>';
        $('#loginForm').addEventListener('submit', function (e) {
          e.preventDefault();
          var account = $('#lAccount').value.trim();
          var password = $('#lPassword').value;
          if (!account) return toast('请输入账号', 'err');
          if (password.length < 8) return toast('密码至少 8 位', 'err');
          CS.api('POST', '/auth/login', { body: { studentNo: account, nickname: account, passwordHash: password } }).then(function (auth) {
            CS.session.set(auth);
            wsConnect();
            refreshUnreadCount();
            toast('欢迎回来，' + auth.user.nickname, 'ok');
            location.hash = redirect;
            if (location.hash === redirect) render();
          }).catch(function (err) {
            toast(err && err.code === 40102 ? '账号或密码错误' : errorText(err), 'err');
          });
        });
      } else {
        wrap.innerHTML =
          '<h1>创建账号</h1><p class="sub">注册后可发布闲置、下单与收藏。</p>' +
          '<form id="registerForm" novalidate>' +
            '<div class="form-row">' +
              '<div class="field"><label>用户名<span class="req">*</span></label><input class="input" id="rUsername" maxlength="20" placeholder="4-20 位" autocomplete="username" /></div>' +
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
            studentNo: $('#rUsername').value.trim(),
            nickname: $('#rNickname').value.trim(),
            phone: $('#rPhone').value.trim(),
            passwordHash: $('#rPassword').value,
            campus: $('#rCampus').value.trim()
          };
          if (payload.studentNo.length < 4) return toast('用户名至少 4 位', 'err');
          if (payload.nickname.length < 2) return toast('昵称至少 2 个字', 'err');
          if (!/^1\d{10}$/.test(payload.phone)) return toast('请输入 11 位手机号', 'err');
          if (payload.passwordHash.length < 8) return toast('密码至少 8 位', 'err');
          CS.api('POST', '/auth/register', { body: payload }).then(function (auth) {
            CS.session.set(auth);
            wsConnect();
            refreshUnreadCount();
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
    var db = window.CampusMock.db();
    var pending = db.commodities.filter(function (c) { return c.status === 'ON_SALE'; }).slice(0, 4);
    var reports = [
      { id: 'r1', type: '商品', target: '「代写课程论文」', reason: '违禁内容', time: '2 小时前' },
      { id: 'r2', type: '用户', target: '匿名用户 u_1099', reason: '辱骂骚扰', time: '5 小时前' },
      { id: 'r3', type: '商品', target: '「AirPods 4 全新」', reason: '疑似虚假描述', time: '昨天' }
    ];

    root.innerHTML =
      '<div class="page-head"><div><h1>管理后台</h1><p>P1 模块占位：Apifox 契约暂未提供审核与举报接口。</p></div>' +
        '<span class="pill pill-pending">待后端接口</span></div>' +
      '<div class="mock-banner" style="margin:0 0 18px;max-width:none"><span class="dot"></span>' +
        '<span>本页仅展示交互样式，数据为本地示例；接入后端后替换为 /admin 接口。</span></div>' +
      '<div class="admin-grid">' +
        '<div class="admin-card"><h3>商品审核队列</h3><div class="sub">当前策略：先发后审 + 敏感词拦截</div>' +
          pending.map(function (c) {
            return '<div class="admin-row"><div class="grow"><div class="t">' + esc(c.title) + '</div>' +
              '<div class="s">' + esc(c.categoryId) + ' · ¥' + money(c.price) + ' · ' + esc(c.sellerId) + '</div></div>' +
              '<button class="btn btn-ghost btn-sm" disabled title="接口未定义">下架</button>' +
              '<button class="btn btn-soft btn-sm" disabled title="接口未定义">通过</button></div>';
          }).join('') +
        '</div>' +
        '<div class="admin-card"><h3>举报处理</h3><div class="sub">目标：24h 首响，72h 结案</div>' +
          reports.map(function (r) {
            return '<div class="admin-row"><div class="grow"><div class="t">' + esc(r.target) + '</div>' +
              '<div class="s">' + esc(r.type) + ' · ' + esc(r.reason) + ' · ' + esc(r.time) + '</div></div>' +
              '<button class="btn btn-ghost btn-sm" disabled title="接口未定义">驳回</button>' +
              '<button class="btn btn-soft btn-sm" disabled title="接口未定义">处置</button></div>';
          }).join('') +
        '</div>' +
      '</div>' +
      '<div class="form-card" style="margin-top:20px">' +
        '<h3 style="font-size:15px;margin-bottom:8px">接口缺口说明</h3>' +
        '<p class="small muted" style="line-height:1.9">' +
          'Apifox 现有契约共 24 个操作，覆盖认证、用户、分类、商品、收藏、订单、文件上传，' +
          '尚未包含：会话/消息、评价、举报、管理员审核与封禁。前端已按 P1 预留入口，待接口补齐后接入即可。</p>' +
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
      var isMeetup = it.tradeMode === 'MEETUP';
      openModal(
        '<button class="modal-close" data-action="close-modal">×</button>' +
        '<h3>确认下单</h3><p class="sub">下单后商品会为你锁定，请在 30 分钟内完成模拟支付。</p>' +
        '<div style="display:flex;gap:12px;align-items:center;background:var(--surface-2);border:1px solid var(--line);border-radius:14px;padding:12px;margin-bottom:18px">' +
          (it.coverUrl ? '<img src="' + esc(it.coverUrl) + '" alt="" style="width:64px;height:52px;object-fit:cover;border-radius:8px" />' : '') +
          '<div style="min-width:0"><div style="font-size:13.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">' + esc(it.title) + '</div>' +
          '<div class="price" style="font-size:17px">¥' + money(it.price) + '</div></div>' +
        '</div>' +
        '<form id="orderForm">' +
          '<div class="field"><label>交易地点' + (isMeetup ? '<span class="req">*</span>' : '') + '</label>' +
            '<input class="input" id="oTradePlace" maxlength="100" value="' + esc(it.location || '') + '" placeholder="例：紫金港校区东门" /></div>' +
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
          body: { commodityId: itemId(it), tradePlace: place, remark: $('#oRemark').value.trim() }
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
      CS.api('PATCH', '/commodities/' + encodeURIComponent(id) + '/status', { query: { status: status } })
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

    'ship-order': function (el) {
      var id = el.getAttribute('data-id');
      if (!window.confirm('确认已按约定完成交付或发出商品？确认后订单进入「待收货」，等待买家确认。')) return;
      CS.api('POST', '/orders/' + encodeURIComponent(id) + '/ship').then(function () {
        toast('已发货，等待买家确认收货', 'ok');
        render();
      }).catch(function (err) {
        if (CS.handleAuthError(err)) return;
        toast(errorText(err), 'err');
      });
    },

    'reject-order': function (el) {
      var id = el.getAttribute('data-id');
      openModal(
        '<button class="modal-close" data-action="close-modal">×</button>' +
        '<h3>拒绝发货</h3><p class="sub">拒绝后订单关闭，商品会重新上架。</p>' +
        '<form id="rejectForm"><div class="field"><label>拒绝理由</label>' +
          '<input class="input" id="rReason" maxlength="100" placeholder="例：商品已损坏，暂时无法交付" /></div>' +
          '<div class="form-actions"><button class="btn btn-ghost" type="button" data-action="close-modal">返回</button>' +
          '<button class="btn btn-danger" type="submit">确认拒绝</button></div></form>'
      );
      $('#rejectForm').addEventListener('submit', function (e) {
        e.preventDefault();
        CS.api('POST', '/orders/' + encodeURIComponent(id) + '/reject', {
          body: { reason: $('#rReason').value.trim() || '卖家拒绝发货' }
        }).then(function () {
          closeModal();
          toast('已拒绝发货，商品已重新上架', 'ok');
          render();
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        });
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
            '<div class="spec"><dt>交易方式</dt><dd>' + (TRADE[o.tradeMode || c.tradeMode || c.tradeType] || '面交') + '</dd></div>' +
            '<div class="spec"><dt>交易地点</dt><dd>' + esc(o.agreePlace || o.tradePlace || '未约定') + '</dd></div>' +
            '<div class="spec"><dt>支付时间</dt><dd>' + dateTime(o.agreeTime) + '</dd></div>' +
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

    'consult': function (el) {
      if (!CS.session.isLoggedIn()) {
        location.hash = '#/login?redirect=' + encodeURIComponent(location.hash || '#/home');
        return;
      }
      var commodityId = el.getAttribute('data-id');
      var peerId = el.getAttribute('data-peer');
      if (!commodityId) return;
      el.disabled = true;
      CS.api('POST', '/conversations', { body: { commodityId: Number(commodityId), peerId: Number(peerId) } })
        .then(function (c) {
          if (c && c.id) {
            location.hash = '#/messages/' + c.id;
          } else {
            toast('会话创建失败', 'err');
          }
        }).catch(function (err) {
          if (CS.handleAuthError(err)) return;
          toast(errorText(err), 'err');
        }).then(function () {
          el.disabled = false;
        });
    },

    'logout': function () {
      wsStop();
      setNavUnread(0);
      CS.api('POST', '/auth/logout').catch(function () {}).then(function () {
        CS.session.clear();
        toast('已退出登录');
        navigate('#/home');
      });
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

  /* 顶栏重试按钮 */
  document.addEventListener('click', function (e) {
    if (e.target && e.target.id === 'mockRetry') {
      CS.setMock(false, '手动重试连接后端');
      location.reload();
    }
  });

  /* 页面进入时的演示提示 */
  var mockHandler = function (on, reason) {
    updateMockBanner();
    if (on && reason) toast(reason);
  };
  CS.onMockChange(mockHandler);

  /* ---------------- 启动 ---------------- */
  function bootstrap() {
    updateChrome('');
    if (CS.session.isLoggedIn()) {
      wsConnect();
      refreshUnreadCount();
    }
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
