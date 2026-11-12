/* ============================================================
   CampusSwap — 本地 Mock 数据与接口模拟
   字段严格对齐 Apifox 导出的 OpenAPI 契约：
   CommodityVO / OrderVO / UserVO / Category / 分页结构
   数据持久化在 localStorage，便于演示"发布-收藏-下单-支付"闭环
   ============================================================ */
(function () {
  'use strict';

  var DB_KEY = 'cs_mock_db_v3';
  var CURRENT_ID = 'u_1001';

  function pad(n) { return n < 10 ? '0' + n : '' + n; }

  function toLocalISO(d) {
    return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) + 'T' +
      pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds());
  }

  function nowISO(offsetMin) {
    var d = new Date(Date.now() + (offsetMin || 0) * 60000);
    return toLocalISO(d);
  }

  function daysAgo(n) {
    var d = new Date(Date.now() - n * 86400000);
    return toLocalISO(d);
  }

  function img(prompt) {
    return 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=' +
      encodeURIComponent(prompt) + '&image_size=landscape_4_3';
  }

  /* ---------------- 种子数据 ---------------- */
  function seed() {
    var users = [
      {
        id: 'u_1001', username: 'linxiaoman', nickname: '林小满', phone: '13800001111',
        avatar: '', campus: '浙江大学紫金港校区', bio: '大四 · 数码与书都爱折腾，出闲置回血。',
        creditScore: 100, createdAt: daysAgo(120)
      },
      {
        id: 'u_1002', username: 'chenyu', nickname: '陈屿', phone: '13800002222',
        avatar: '', campus: '浙江大学紫金港校区', bio: '骑行社成员，装备升级出旧物。',
        creditScore: 98, createdAt: daysAgo(210)
      },
      {
        id: 'u_1003', username: 'zhouxia', nickname: '周知夏', phone: '13800003333',
        avatar: '', campus: '浙江大学玉泉校区', bio: '外语学院，教材和耳机常出。',
        creditScore: 96, createdAt: daysAgo(95)
      },
      {
        id: 'u_1004', username: 'heyiming', nickname: '何一鸣', phone: '13800004444',
        avatar: '', campus: '浙江大学紫金港校区', bio: '研究生，宿舍改造爱好者。',
        creditScore: 92, createdAt: daysAgo(64)
      },
      {
        id: 'u_1005', username: 'suxiao', nickname: '苏晓', phone: '13800005555',
        avatar: '', campus: '浙江大学紫金港校区', bio: '大一新生，正在收宿舍用品。',
        creditScore: 100, createdAt: daysAgo(30)
      }
    ];

    var categories = [
      { id: '1', name: '数码电子', icon: '', sort: 1 },
      { id: '2', name: '图书教材', icon: '', sort: 2 },
      { id: '3', name: '运动户外', icon: '', sort: 3 },
      { id: '4', name: '宿舍家居', icon: '', sort: 4 },
      { id: '5', name: '服饰鞋包', icon: '', sort: 5 },
      { id: '6', name: '其他闲置', icon: '', sort: 6 }
    ];

    var commodities = [
      {
        id: '2001', sellerId: 'u_1001', categoryId: '1',
        title: 'iPad Air 5 64G 深空灰 自用一年',
        description: '自用一年，无磕碰，屏幕无划痕，配原装充电器和保护壳。电池健康 91%，看网课和记笔记完全够用。诚心出，可当面验机。',
        price: 2600, originalPrice: 4399,
        condition: 'LIKE_NEW', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区东门',
        status: 'ON_SALE', favoriteCount: 18, viewCount: 342,
        images: [img('second hand iPad Air on a wooden desk in a bright dorm room, natural window light, minimal clean product photo, no text')],
        createdAt: daysAgo(2), updatedAt: daysAgo(2)
      },
      {
        id: '2002', sellerId: 'u_1003', categoryId: '1',
        title: '索尼 WH-1000XM4 头戴降噪耳机',
        description: '去年双十一买的，降噪很顶，耳罩无掉皮。因为换了入耳式所以出掉。附收纳包和音频线。',
        price: 899, originalPrice: 2299,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学玉泉校区', tradePlace: '玉泉校区图书馆门口',
        status: 'ON_SALE', favoriteCount: 12, viewCount: 208,
        images: [img('black Sony over-ear headphones on a clean beige table, soft daylight, product photography, no text')],
        createdAt: daysAgo(3), updatedAt: daysAgo(3)
      },
      {
        id: '2003', sellerId: 'u_1002', categoryId: '3',
        title: '捷安特 ATX 720 山地自行车 27.5 寸',
        description: '骑了两年，正常使用痕迹，刹车和变速都刚保养过。带车锁和尾灯。毕业出，只接受校内自提。',
        price: 650, originalPrice: 1899,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区东门',
        status: 'ON_SALE', favoriteCount: 26, viewCount: 511,
        images: [img('used Giant mountain bike parked beside a campus road, autumn afternoon light, realistic photo, no text')],
        createdAt: daysAgo(1), updatedAt: daysAgo(1)
      },
      {
        id: '2004', sellerId: 'u_1003', categoryId: '2',
        title: '考研数学全套 李永乐 + 张宇 18 本',
        description: '今年上岸，全套资料转给学弟学妹。有少量笔记和划线，不影响使用，可拆卖也可打包。',
        price: 45, originalPrice: 380,
        condition: 'FAIR', tradeType: 'MEETUP',
        campus: '浙江大学玉泉校区', tradePlace: '玉泉校区一食堂门口',
        status: 'ON_SALE', favoriteCount: 31, viewCount: 689,
        images: [img('stack of used math textbooks for graduate entrance exam on a desk, warm lamp light, realistic photo, no text')],
        createdAt: daysAgo(5), updatedAt: daysAgo(5)
      },
      {
        id: '2005', sellerId: 'u_1001', categoryId: '4',
        title: '宜家 台灯 + 小书桌 一套出',
        description: '宿舍换家具，一套 120 元。台灯暖光可调，书桌 100x50cm，需要自己搬走，可帮忙拆。',
        price: 120, originalPrice: 399,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区 5 舍楼下',
        status: 'ON_SALE', favoriteCount: 7, viewCount: 96,
        images: [img('small IKEA desk with a warm desk lamp in a tidy dorm room, cozy daylight, realistic photo, no text')],
        createdAt: daysAgo(6), updatedAt: daysAgo(6)
      },
      {
        id: '2006', sellerId: 'u_1002', categoryId: '3',
        title: '尤尼克斯 羽毛球拍 NF-800 一对',
        description: '买来打了一学期，磅数还在，拍框无磕碰。两支一起出，送手胶和球。',
        price: 180, originalPrice: 560,
        condition: 'LIKE_NEW', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港体育馆',
        status: 'ON_SALE', favoriteCount: 9, viewCount: 143,
        images: [img('two badminton rackets leaning against a gym wall, bright indoor light, realistic photo, no text')],
        createdAt: daysAgo(4), updatedAt: daysAgo(4)
      },
      {
        id: '2007', sellerId: 'u_1001', categoryId: '4',
        title: '迷你电煮锅 1.2L 宿舍可用',
        description: '功率 600W，宿舍不限电，煮面炖汤都行。内胆不粘，清洗方便，用了三个月。',
        price: 55, originalPrice: 129,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区 5 舍楼下',
        status: 'ON_SALE', favoriteCount: 14, viewCount: 231,
        images: [img('small white electric cooking pot on a dorm desk, natural light, clean minimal photo, no text')],
        createdAt: daysAgo(7), updatedAt: daysAgo(7)
      },
      {
        id: '2008', sellerId: 'u_1004', categoryId: '4',
        title: '冬季棉被 6 斤 1.5m 床',
        description: '去年冬天买的，晒过收纳袋装好。因为搬宿舍换了大床，出给需要的同学。',
        price: 80, originalPrice: 259,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区 12 舍',
        status: 'ON_SALE', favoriteCount: 5, viewCount: 87,
        images: [img('folded cotton quilt on a bed in a bright dormitory, soft morning light, realistic photo, no text')],
        createdAt: daysAgo(8), updatedAt: daysAgo(8)
      },
      {
        id: '2009', sellerId: 'u_1003', categoryId: '1',
        title: 'Keychron K3 机械键盘 茶轴',
        description: '超薄矮轴，茶轴手感，支持蓝牙三设备。键帽无打油，附原装数据线。',
        price: 320, originalPrice: 699,
        condition: 'LIKE_NEW', tradeType: 'DELIVERY',
        campus: '浙江大学玉泉校区', tradePlace: '玉泉校区菜鸟驿站',
        status: 'SOLD', favoriteCount: 11, viewCount: 402,
        images: [img('compact low profile mechanical keyboard on a light wooden desk, top down, clean product photo, no text')],
        createdAt: daysAgo(10), updatedAt: daysAgo(1)
      },
      {
        id: '2010', sellerId: 'u_1005', categoryId: '2',
        title: '英语四级真题 + 单词书 打包',
        description: '大一考完就闲置了，真题只做了两套，单词书基本全新。打包 20 元，单校自提。',
        price: 20, originalPrice: 78,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区图书馆',
        status: 'ON_SALE', favoriteCount: 4, viewCount: 61,
        images: [img('used English test preparation books stacked on a library table, daylight, realistic photo, no text')],
        createdAt: daysAgo(1), updatedAt: daysAgo(1)
      },
      {
        id: '2011', sellerId: 'u_1004', categoryId: '1',
        title: '24 寸显示器 1080P 60Hz',
        description: '外接屏自用两年，无坏点，附 HDMI 线。宿舍桌面放得下，毕业出。',
        price: 480, originalPrice: 999,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区 12 舍',
        status: 'ON_SALE', favoriteCount: 16, viewCount: 275,
        images: [img('24 inch computer monitor on a dorm desk showing a soft gradient wallpaper, daylight, realistic photo, no text')],
        createdAt: daysAgo(9), updatedAt: daysAgo(9)
      },
      {
        id: '2012', sellerId: 'u_1001', categoryId: '4',
        title: '收纳箱三件套 宿舍搬家神器',
        description: '带盖收纳箱，大中小三个，可叠放。搬家腾宿舍出，30 元三个一起走。',
        price: 30, originalPrice: 99,
        condition: 'GOOD', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区 5 舍楼下',
        status: 'SOLD', favoriteCount: 3, viewCount: 54,
        images: [img('three stacked storage boxes in a tidy dorm closet, natural light, realistic photo, no text')],
        createdAt: daysAgo(15), updatedAt: daysAgo(4)
      },
      {
        id: '2013', sellerId: 'u_1005', categoryId: '5',
        title: '学院风毛呢大衣 M 码 燕麦色',
        description: '买大了一码，只穿过两次，已干洗。版型很好，配围巾很好看。',
        price: 150, originalPrice: 499,
        condition: 'LIKE_NEW', tradeType: 'MEETUP',
        campus: '浙江大学紫金港校区', tradePlace: '紫金港校区西区教学楼下',
        status: 'ON_SALE', favoriteCount: 8, viewCount: 132,
        images: [img('oatmeal colored wool coat on a hanger against a white wall, soft daylight, fashion product photo, no text')],
        createdAt: daysAgo(2), updatedAt: daysAgo(2)
      }
    ];

    var orders = [
      {
        id: '3001', orderNo: 'CS202611110001', commodityId: '2003',
        price: 650, status: 'PENDING_PAYMENT',
        buyerId: 'u_1001', sellerId: 'u_1002',
        tradePlace: '紫金港校区东门', remark: '周六下午可以取，麻烦留一下',
        cancelReason: null, expireAt: nowISO(25), paidAt: null, completedAt: null,
        createdAt: nowISO(-5)
      },
      {
        id: '3002', orderNo: 'CS202611100002', commodityId: '2009',
        price: 320, status: 'PAID',
        buyerId: 'u_1001', sellerId: 'u_1003',
        tradePlace: '玉泉校区菜鸟驿站', remark: '',
        cancelReason: null, expireAt: nowISO(-30), paidAt: daysAgo(1), completedAt: null,
        createdAt: daysAgo(1)
      },
      {
        id: '3003', orderNo: 'CS202611070003', commodityId: '2012',
        price: 30, status: 'COMPLETED',
        buyerId: 'u_1004', sellerId: 'u_1001',
        tradePlace: '紫金港校区 5 舍楼下', remark: '晚上七点后都在',
        cancelReason: null, expireAt: daysAgo(3), paidAt: daysAgo(4), completedAt: daysAgo(4),
        createdAt: daysAgo(4)
      }
    ];

    var conversations = [
      {
        id: '4001', itemId: '2003', buyerId: 'u_1001', sellerId: 'u_1002',
        lastMessageAt: nowISO(-18), unread: 1, updatedAt: nowISO(-18)
      },
      {
        id: '4002', itemId: '2005', buyerId: 'u_1003', sellerId: 'u_1001',
        lastMessageAt: daysAgo(1), unread: 0, updatedAt: daysAgo(1)
      }
    ];

    var messages = [
      { id: 'm1', conversationId: '4001', senderId: 'u_1001', type: 'TEXT', content: '同学你好，这辆车还在吗？刹车状态怎么样？', createdAt: nowISO(-40) },
      { id: 'm2', conversationId: '4001', senderId: 'u_1002', type: 'TEXT', content: '在的，上周刚做过保养，前后刹都很灵敏。', createdAt: nowISO(-32) },
      { id: 'm3', conversationId: '4001', senderId: 'u_1001', type: 'TEXT', content: '方便周六下午在东门看车吗？', createdAt: nowISO(-24) },
      { id: 'm4', conversationId: '4001', senderId: 'u_1002', type: 'TEXT', content: '可以，三点到五点都在，你到了给我发消息。', createdAt: nowISO(-18) },
      { id: 'm5', conversationId: '4002', senderId: 'u_1003', type: 'TEXT', content: '桌椅还在吗？能帮忙拆吗？', createdAt: daysAgo(1) },
      { id: 'm6', conversationId: '4002', senderId: 'u_1001', type: 'TEXT', content: '在的，可以拆，不过需要你自己搬走哈。', createdAt: daysAgo(1) }
    ];

    return {
      users: users,
      categories: categories,
      commodities: commodities,
      orders: orders,
      favorites: ['2001', '2005', '2011'],
      conversations: conversations,
      messages: messages,
      sessionUserId: CURRENT_ID,
      seq: 4
    };
  }

  var db = null;

  function load() {
    if (db) return db;
    try {
      var raw = localStorage.getItem(DB_KEY);
      if (raw) {
        var parsed = JSON.parse(raw);
        if (parsed && parsed.commodities) { db = parsed; return db; }
      }
    } catch (e) { /* 损坏则重建 */ }
    db = seed();
    save();
    return db;
  }

  function save() {
    try { localStorage.setItem(DB_KEY, JSON.stringify(db)); } catch (e) { /* 忽略容量异常 */ }
  }

  function fail(code, message) {
    throw new window.CS.ApiError(code, message, code >= 50000 ? 500 : (String(code).slice(0, 3) === '409' ? 409 : 400));
  }

  function clone(v) { return JSON.parse(JSON.stringify(v)); }

  function user(id) {
    return load().users.filter(function (u) { return u.id === id; })[0] || null;
  }

  function currentUser() {
    return user(load().sessionUserId) || load().users[0];
  }

  function categoryName(id) {
    var c = load().categories.filter(function (x) { return x.id === id; })[0];
    return c ? c.name : '';
  }

  function userVO(u) {
    if (!u) return null;
    return {
      id: u.id,
      username: u.username,
      nickname: u.nickname,
      avatar: u.avatar,
      phone: u.phone ? u.phone.slice(0, 3) + '****' + u.phone.slice(-4) : '',
      campus: u.campus,
      bio: u.bio,
      creditScore: u.creditScore,
      createdAt: u.createdAt
    };
  }

  function profileVO(u) {
    if (!u) return null;
    var list = load().commodities;
    return {
      id: u.id,
      nickname: u.nickname,
      avatar: u.avatar,
      campus: u.campus,
      bio: u.bio,
      creditScore: u.creditScore,
      onSaleCount: list.filter(function (c) { return c.sellerId === u.id && c.status === 'ON_SALE'; }).length,
      soldCount: list.filter(function (c) { return c.sellerId === u.id && c.status === 'SOLD'; }).length,
      registeredAt: u.createdAt
    };
  }

  function commodityVO(c) {
    var d = load();
    var seller = user(c.sellerId) || { nickname: '已注销用户', avatar: '' };
    return {
      id: c.id,
      title: c.title,
      description: c.description,
      price: c.price,
      originalPrice: c.originalPrice,
      cover: c.images && c.images.length ? c.images[0] : '',
      images: c.images || [],
      categoryId: c.categoryId,
      categoryName: categoryName(c.categoryId),
      condition: c.condition,
      tradeType: c.tradeType,
      campus: c.campus,
      tradePlace: c.tradePlace,
      status: c.status,
      favoriteCount: c.favoriteCount || 0,
      viewCount: c.viewCount || 0,
      sellerId: c.sellerId,
      sellerNickname: seller.nickname,
      sellerAvatar: seller.avatar,
      favorited: d.favorites.indexOf(c.id) >= 0,
      createdAt: c.createdAt,
      updatedAt: c.updatedAt
    };
  }

  function activeOrderOf(commodityId) {
    return load().orders.filter(function (o) {
      return o.commodityId === commodityId && (o.status === 'PENDING_PAYMENT' || o.status === 'PAID');
    })[0] || null;
  }

  function orderVO(o) {
    var c = load().commodities.filter(function (x) { return x.id === o.commodityId; })[0] || {};
    var buyer = user(o.buyerId) || {};
    var seller = user(o.sellerId) || {};
    return {
      id: o.id,
      orderNo: o.orderNo,
      commodityId: o.commodityId,
      commodityTitle: c.title || '商品已删除',
      commodityCover: c.images && c.images.length ? c.images[0] : '',
      price: o.price,
      status: o.status,
      buyerId: o.buyerId,
      buyerNickname: buyer.nickname || '',
      sellerId: o.sellerId,
      sellerNickname: seller.nickname || '',
      tradePlace: o.tradePlace,
      remark: o.remark,
      cancelReason: o.cancelReason,
      expireAt: o.expireAt,
      paidAt: o.paidAt,
      completedAt: o.completedAt,
      createdAt: o.createdAt
    };
  }

  function page(list, query) {
    var current = Math.max(1, parseInt(query.page, 10) || 1);
    var size = Math.min(50, Math.max(1, parseInt(query.size, 10) || 10));
    var total = list.length;
    var pages = Math.max(1, Math.ceil(total / size));
    return {
      total: total,
      pages: pages,
      current: current,
      size: size,
      records: clone(list.slice((current - 1) * size, current * size))
    };
  }

  function pageQuery(query) { return query || {}; }

  /* ---------------- 路由分发 ---------------- */
  function handle(method, path, opts) {
    method = method.toUpperCase();
    opts = opts || {};
    var query = pageQuery(opts.query);
    var body = opts.body || {};
    var m;
    var d = load();

    /* 认证 */
    if (method === 'POST' && path === '/auth/register') {
      if (!body.username || body.username.length < 4) fail(40001, '用户名至少 4 个字符');
      if (!body.password || body.password.length < 8) fail(40001, '密码至少 8 位');
      if (d.users.some(function (u) { return u.username === body.username; })) fail(40901, '用户名已被注册');
      if (d.users.some(function (u) { return u.phone === body.phone; })) fail(40901, '手机号已被注册');
      var nu = {
        id: 'u_' + Date.now(), username: body.username, nickname: body.nickname || body.username,
        phone: body.phone || '', avatar: '', campus: body.campus || '浙江大学紫金港校区',
        bio: '', creditScore: 100, createdAt: nowISO()
      };
      d.users.push(nu);
      d.sessionUserId = nu.id;
      save();
      return {
        accessToken: 'mock-token-' + nu.id, tokenType: 'Bearer', expiresIn: 604800, user: userVO(nu)
      };
    }

    if (method === 'POST' && path === '/auth/login') {
      if (!body.account || !body.password) fail(40001, '请输入账号与密码');
      var found = d.users.filter(function (u) {
        return u.username === body.account || u.phone === body.account;
      })[0];
      var loginUser = found || currentUser();
      d.sessionUserId = loginUser.id;
      save();
      return {
        accessToken: 'mock-token-' + loginUser.id, tokenType: 'Bearer', expiresIn: 604800, user: userVO(loginUser)
      };
    }

    if (method === 'POST' && path === '/auth/logout') return null;

    if (method === 'GET' && path === '/users/me') return userVO(currentUser());

    if (method === 'PUT' && path === '/users/me') {
      var me = currentUser();
      ['nickname', 'avatar', 'bio', 'campus'].forEach(function (k) {
        if (typeof body[k] === 'string' && body[k].trim() !== '') me[k] = body[k].trim();
      });
      save();
      return userVO(me);
    }

    if ((m = path.match(/^\/users\/([^/]+)$/)) && method === 'GET') {
      var pu = user(m[1]);
      if (!pu) fail(40401, '用户不存在');
      return profileVO(pu);
    }

    /* 分类 */
    if (method === 'GET' && path === '/categories') {
      return clone(d.categories).sort(function (a, b) { return a.sort - b.sort; });
    }

    /* 商品列表 */
    if (method === 'GET' && path === '/commodities') {
      var list = d.commodities.filter(function (c) {
        if (c.status !== 'ON_SALE') return false;
        if (query.categoryId && c.categoryId !== String(query.categoryId)) return false;
        if (query.condition && c.condition !== query.condition) return false;
        if (query.tradeType && c.tradeType !== query.tradeType) return false;
        if (query.campus && c.campus.indexOf(query.campus) < 0) return false;
        if (query.minPrice !== undefined && query.minPrice !== '' && c.price < Number(query.minPrice)) return false;
        if (query.maxPrice !== undefined && query.maxPrice !== '' && c.price > Number(query.maxPrice)) return false;
        if (query.keyword) {
          var kw = String(query.keyword).toLowerCase();
          if ((c.title + ' ' + c.description).toLowerCase().indexOf(kw) < 0) return false;
        }
        return true;
      });
      var sort = query.sort || 'latest';
      list.sort(function (a, b) {
        if (sort === 'price_asc') return a.price - b.price;
        if (sort === 'price_desc') return b.price - a.price;
        if (sort === 'hot') return (b.viewCount || 0) - (a.viewCount || 0);
        return new Date(b.createdAt) - new Date(a.createdAt);
      });
      var p = page(list.map(commodityVO), query);
      return p;
    }

    /* 我的商品 */
    if (method === 'GET' && path === '/users/me/commodities') {
      var mine = d.commodities.filter(function (c) {
        return c.sellerId === currentUser().id && (!query.status || c.status === query.status);
      }).sort(function (a, b) { return new Date(b.createdAt) - new Date(a.createdAt); });
      return page(mine.map(commodityVO), query);
    }

    /* 收藏 */
    if (method === 'GET' && path === '/users/me/favorites') {
      var favs = d.commodities.filter(function (c) { return d.favorites.indexOf(c.id) >= 0; });
      return page(favs.map(commodityVO), query);
    }

    if ((m = path.match(/^\/commodities\/([^/]+)\/favorite$/))) {
      var fid = m[1];
      var fc = d.commodities.filter(function (c) { return c.id === fid; })[0];
      if (!fc) fail(40401, '商品不存在');
      var idx = d.favorites.indexOf(fid);
      if (method === 'POST') {
        if (idx >= 0) fail(40901, '已经收藏过该商品');
        d.favorites.push(fid);
        fc.favoriteCount = (fc.favoriteCount || 0) + 1;
        save();
        return null;
      }
      if (method === 'DELETE') {
        if (idx >= 0) d.favorites.splice(idx, 1);
        fc.favoriteCount = Math.max(0, (fc.favoriteCount || 0) - 1);
        save();
        return null;
      }
    }

    /* 发布商品 */
    if (method === 'POST' && path === '/commodities') {
      if (String(body.title || '').trim().length < 4) fail(40001, '标题需 4-40 字');
      if (String(body.description || '').trim().length < 10) fail(40001, '描述需 10-500 字');
      if (!(Number(body.price) >= 0.01)) fail(40001, '价格需大于 0.01 元');
      if (!body.categoryId) fail(40001, '请选择分类');
      if (!body.images || !body.images.length) fail(40001, '请至少上传 1 张图片');
      if (body.images.length > 9) fail(40001, '最多上传 9 张图片');
      var nc = {
        id: '2' + Date.now().toString().slice(-6),
        sellerId: currentUser().id,
        categoryId: String(body.categoryId),
        title: String(body.title).trim(),
        description: String(body.description).trim(),
        price: Number(body.price),
        originalPrice: body.originalPrice ? Number(body.originalPrice) : null,
        condition: body.condition || 'GOOD',
        tradeType: body.tradeType || 'MEETUP',
        campus: body.campus || currentUser().campus,
        tradePlace: body.tradePlace || '',
        status: 'ON_SALE',
        favoriteCount: 0,
        viewCount: 0,
        images: body.images.slice(0, 9),
        createdAt: nowISO(),
        updatedAt: nowISO()
      };
      d.commodities.unshift(nc);
      save();
      return commodityVO(nc);
    }

    /* 商品详情 */
    if ((m = path.match(/^\/commodities\/([^/]+)$/)) && method === 'GET') {
      var dc = d.commodities.filter(function (c) { return c.id === m[1]; })[0];
      if (!dc) fail(40401, '商品不存在');
      dc.viewCount = (dc.viewCount || 0) + 1;
      save();
      var vo = commodityVO(dc);
      var ao = activeOrderOf(dc.id);
      vo.sellerProfile = profileVO(user(dc.sellerId));
      vo.activeOrderId = ao ? ao.id : null;
      return vo;
    }

    /* 编辑商品 */
    if ((m = path.match(/^\/commodities\/([^/]+)$/)) && method === 'PUT') {
      var ec = d.commodities.filter(function (c) { return c.id === m[1]; })[0];
      if (!ec) fail(40401, '商品不存在');
      if (ec.sellerId !== currentUser().id) fail(40301, '只能编辑自己发布的商品');
      if (ec.status === 'SOLD') fail(40901, '商品已售出，不可编辑');
      ['title', 'description', 'price', 'originalPrice', 'categoryId', 'condition', 'tradeType', 'campus', 'tradePlace', 'images'].forEach(function (k) {
        if (body[k] !== undefined && body[k] !== null && body[k] !== '') ec[k] = body[k];
      });
      ec.updatedAt = nowISO();
      save();
      return commodityVO(ec);
    }

    /* 删除商品 */
    if ((m = path.match(/^\/commodities\/([^/]+)$/)) && method === 'DELETE') {
      var dc2 = d.commodities.filter(function (c) { return c.id === m[1]; })[0];
      if (!dc2) fail(40401, '商品不存在');
      if (dc2.sellerId !== currentUser().id) fail(40301, '只能删除自己发布的商品');
      if (activeOrderOf(dc2.id)) fail(40901, '存在进行中的订单，无法删除');
      d.commodities = d.commodities.filter(function (c) { return c.id !== dc2.id; });
      save();
      return null;
    }

    /* 上下架 */
    if ((m = path.match(/^\/commodities\/([^/]+)\/status$/)) && method === 'PATCH') {
      var sc = d.commodities.filter(function (c) { return c.id === m[1]; })[0];
      if (!sc) fail(40401, '商品不存在');
      if (sc.sellerId !== currentUser().id) fail(40301, '只能操作自己发布的商品');
      if (sc.status === 'SOLD') fail(40901, '商品已售出，状态不可变更');
      if (['ON_SALE', 'OFF_SHELF'].indexOf(body.status) < 0) fail(40001, '非法状态');
      sc.status = body.status;
      sc.updatedAt = nowISO();
      save();
      return commodityVO(sc);
    }

    /* 创建订单 */
    if (method === 'POST' && path === '/orders') {
      var oc = d.commodities.filter(function (c) { return c.id === String(body.commodityId); })[0];
      if (!oc) fail(40401, '商品不存在');
      if (oc.sellerId === currentUser().id) fail(40902, '不能购买自己发布的商品');
      if (oc.status !== 'ON_SALE') fail(40901, '商品已售出或已下架');
      if (activeOrderOf(oc.id)) fail(40901, '该商品已有进行中的订单');
      var seq = String(d.seq++).padStart(4, '0');
      var dateStr = nowISO().slice(0, 10).replace(/-/g, '');
      var order = {
        id: '3' + Date.now().toString().slice(-6),
        orderNo: 'CS' + dateStr + seq,
        commodityId: oc.id,
        price: oc.price,
        status: 'PENDING_PAYMENT',
        buyerId: currentUser().id,
        sellerId: oc.sellerId,
        tradePlace: body.tradePlace || oc.tradePlace,
        remark: body.remark || '',
        cancelReason: null,
        expireAt: nowISO(30),
        paidAt: null,
        completedAt: null,
        createdAt: nowISO()
      };
      d.orders.unshift(order);
      save();
      return orderVO(order);
    }

    /* 我的订单 */
    if (method === 'GET' && path === '/orders') {
      var role = query.role || 'buyer';
      var ol = d.orders.filter(function (o) {
        var mineFlag = role === 'seller' ? o.sellerId === currentUser().id : o.buyerId === currentUser().id;
        if (!mineFlag) return false;
        if (query.status && o.status !== query.status) return false;
        return true;
      }).sort(function (a, b) { return new Date(b.createdAt) - new Date(a.createdAt); });
      return page(ol.map(orderVO), query);
    }

    /* 订单详情 */
    if ((m = path.match(/^\/orders\/([^/]+)$/)) && method === 'GET') {
      var od = d.orders.filter(function (o) { return o.id === m[1]; })[0];
      if (!od) fail(40401, '订单不存在');
      if (od.buyerId !== currentUser().id && od.sellerId !== currentUser().id) fail(40301, '无权查看该订单');
      var ov = orderVO(od);
      var oc2 = d.commodities.filter(function (c) { return c.id === od.commodityId; })[0];
      ov.commodity = oc2 ? commodityVO(oc2) : null;
      ov.buyer = userVO(user(od.buyerId));
      ov.seller = profileVO(user(od.sellerId));
      return ov;
    }

    /* 支付 / 取消 / 确认收货 */
    if ((m = path.match(/^\/orders\/([^/]+)\/(pay|cancel|confirm)$/)) && method === 'POST') {
      var oid = m[1];
      var action = m[2];
      var target = d.orders.filter(function (o) { return o.id === oid; })[0];
      if (!target) fail(40401, '订单不存在');
      if (target.buyerId !== currentUser().id) fail(40301, '只有买家可以操作该订单');
      if (action === 'pay') {
        if (target.status !== 'PENDING_PAYMENT') fail(40901, '订单状态不允许支付');
        target.status = 'PAID';
        target.paidAt = nowISO();
        var pc = d.commodities.filter(function (c) { return c.id === target.commodityId; })[0];
        if (pc) { pc.status = 'SOLD'; pc.updatedAt = nowISO(); }
      } else if (action === 'cancel') {
        if (target.status !== 'PENDING_PAYMENT') fail(40901, '订单状态不允许取消');
        target.status = 'CANCELLED';
        target.cancelReason = (body && body.reason) || '买家取消';
        var cc = d.commodities.filter(function (c) { return c.id === target.commodityId; })[0];
        if (cc && cc.status !== 'SOLD') { cc.status = 'ON_SALE'; cc.updatedAt = nowISO(); }
      } else {
        if (target.status !== 'PAID') fail(40901, '订单状态不允许确认收货');
        target.status = 'COMPLETED';
        target.completedAt = nowISO();
      }
      save();
      return orderVO(target);
    }

    /* 图片上传 */
    if (method === 'POST' && path === '/files/images') {
      return {
        url: 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(
          '<svg xmlns="http://www.w3.org/2000/svg" width="900" height="675">' +
          '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">' +
          '<stop offset="0" stop-color="#dbece4"/><stop offset="1" stop-color="#f6e5d6"/></linearGradient></defs>' +
          '<rect width="900" height="675" fill="url(#g)"/>' +
          '<text x="450" y="330" font-family="sans-serif" font-size="42" fill="#1f6f5e" text-anchor="middle">示例图片</text>' +
          '<text x="450" y="380" font-family="sans-serif" font-size="22" fill="#74807a" text-anchor="middle">演示模式 · 上传已模拟</text>' +
          '</svg>'
        ),
        filename: 'mock-' + Date.now() + '.svg'
      };
    }

    fail(40401, 'Mock 未实现的接口: ' + method + ' ' + path);
  }

  /* ---------------- 会话（Apifox 未定义，仅本地演示） ---------------- */
  var chat = {
    list: function () {
      var d = load();
      var me = currentUser().id;
      return d.conversations.map(function (c) {
        var peerId = c.buyerId === me ? c.sellerId : c.buyerId;
        var peer = user(peerId) || {};
        var item = d.commodities.filter(function (x) { return x.id === c.itemId; })[0] || {};
        var last = d.messages.filter(function (m) { return m.conversationId === c.id; }).slice(-1)[0] || {};
        return {
          id: c.id,
          itemId: c.itemId,
          itemTitle: item.title || '商品已删除',
          peerId: peerId,
          peerName: peer.nickname || '对方',
          peerAvatar: peer.avatar || '',
          lastMessagePreview: last.content || '',
          lastMessageAt: last.createdAt || c.lastMessageAt,
          unread: c.unread || 0
        };
      }).sort(function (a, b) { return new Date(b.lastMessageAt) - new Date(a.lastMessageAt); });
    },
    messages: function (convId) {
      return clone(load().messages.filter(function (m) { return m.conversationId === convId; }));
    },
    send: function (convId, text) {
      var d = load();
      var msg = {
        id: 'm' + Date.now(),
        conversationId: convId,
        senderId: currentUser().id,
        type: 'TEXT',
        content: text,
        createdAt: nowISO()
      };
      d.messages.push(msg);
      var conv = d.conversations.filter(function (c) { return c.id === convId; })[0];
      if (conv) { conv.lastMessageAt = msg.createdAt; conv.unread = 0; }
      save();
      return clone(msg);
    },
    autoReply: function (convId) {
      var d = load();
      var conv = d.conversations.filter(function (c) { return c.id === convId; })[0];
      if (!conv) return null;
      var me = currentUser().id;
      var peerId = conv.buyerId === me ? conv.sellerId : conv.buyerId;
      var replies = [
        '好的，我看看时间，稍后回你。',
        '可以的，东西一直放在宿舍，随时能看。',
        '这个价格已经很实在了，诚心要的话可以再聊。',
        '我一般晚上都在，你到了提前说一声。'
      ];
      var msg = {
        id: 'm' + (Date.now() + 1),
        conversationId: convId,
        senderId: peerId,
        type: 'TEXT',
        content: replies[Math.floor(Math.random() * replies.length)],
        createdAt: nowISO()
      };
      d.messages.push(msg);
      conv.unread = 1;
      conv.lastMessageAt = msg.createdAt;
      save();
      return clone(msg);
    },
    markRead: function (convId) {
      var d = load();
      var conv = d.conversations.filter(function (c) { return c.id === convId; })[0];
      if (conv) { conv.unread = 0; save(); }
    },
    totalUnread: function () {
      return load().conversations.reduce(function (s, c) { return s + (c.unread || 0); }, 0);
    }
  };

  window.CampusMock = {
    handle: handle,
    chat: chat,
    db: load,
    reset: function () {
      db = seed();
      save();
    }
  };
})();
