// Lõi dùng chung: escape HTML, gọi API (HTTP Basic), router theo hash, khung trang.
class Safe { constructor(s) { this.s = s; } toString() { return this.s; } }
const ESC = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
const escape = v => v instanceof Safe ? v.s
  : Array.isArray(v) ? v.map(escape).join('')
  : v === null || v === undefined || v === false ? ''
  : String(v).replace(/[&<>"']/g, c => ESC[c]);
/** Mọi giá trị chèn vào template đều được escape, trừ khi nó cũng sinh ra từ html``. */
export const html = (strings, ...values) =>
  new Safe(strings.reduce((out, s, i) => out + escape(values[i - 1]) + s));

export const $ = (sel, root = document) => root.querySelector(sel);
export const icon = name => html`<span class="icon" aria-hidden="true">${name}</span>`;
export const money = n => new Intl.NumberFormat('vi-VN').format(n ?? 0) + 'đ';
export const date = s => s ? new Date(s).toLocaleDateString('vi-VN') : '—';
export const dateTime = s => s ? new Date(s).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' }) : '—';
export const shortId = id => '#' + String(id).slice(-8).toUpperCase();
export const img = (url, cls = 'thumb', alt = '') => url
  ? html`<img class="${cls}" src="${url}" alt="${alt}" loading="lazy">`
  : html`<span class="${cls} ph">${icon('image')}</span>`;

const LABELS = {
  PENDING: ['Chờ xác nhận', 'amber'], CONFIRMED: ['Đã xác nhận', ''], SHIPPING: ['Đang giao', ''],
  DELIVERED: ['Hoàn thành', 'green'], CANCELLED: ['Đã hủy', 'grey'], REJECTED: ['Bị từ chối', 'red'],
  PICKED_UP: ['Đã lấy hàng', ''], IN_TRANSIT: ['Đang vận chuyển', ''], AT_SORT_FACILITY: ['Tới trung tâm phân loại', ''],
  FAILED: ['Giao thất bại', 'red'], ORDER_PLACED: ['Đã đặt hàng', ''],
  PAID: ['Đã thanh toán', 'green'], REFUND_PENDING: ['Chờ hoàn tiền', 'amber'], REFUNDED: ['Đã hoàn tiền', 'green'],
  RECEIVED: ['Kho đã nhận', ''], RESTOCKED: ['Đã nhập kho', 'green'],
  IN_STOCK: ['Còn hàng', 'green'], LOW_STOCK: ['Sắp hết hàng', 'amber'], LIMITED_STOCK: ['Sắp hết hàng', 'amber'],
  OUT_OF_STOCK: ['Hết hàng', 'red'], UNAVAILABLE: ['Ngừng bán', 'grey'],
  COD: ['COD', ''], BANK_TRANSFER: ['Chuyển khoản', ''], E_WALLET: ['Ví điện tử', ''],
};
export const label = code => LABELS[code]?.[0] ?? code ?? '—';
export const badge = code => html`<span class="badge ${LABELS[code]?.[1] ?? ''}">${label(code)}</span>`;

const store = sessionStorage;
export const session = () => JSON.parse(store.getItem('auth') || 'null');
export const signOut = () => { store.removeItem('auth'); location.hash = '#/login'; };
const basic = (u, p) => 'Basic ' + btoa(String.fromCharCode(...new TextEncoder().encode(`${u}:${p}`)));
export const signIn = (account, password) => store.setItem('auth', JSON.stringify({ ...account, token: basic(account.username, password) }));
export const setPassword = password => { const a = session(); signIn(a, password); };
export const has = role => session()?.roles?.some(r => r.replace('ROLE_', '') === role) ?? false;

/** Trả về data; lỗi thì ném Error kèm thông báo của server. */
export async function api(path, { method = 'GET', body } = {}) {
  const headers = {};
  if (session()) headers.Authorization = session().token;
  if (body && !(body instanceof FormData)) { headers['Content-Type'] = 'application/json'; body = JSON.stringify(body); }
  // credentials: 'omit' để trình duyệt không bật hộp đăng nhập Basic của riêng nó khi 401.
  const res = await fetch('/api' + path, { method, headers, body, credentials: 'omit' });
  const json = await res.json().catch(() => null);
  if (!res.ok) {
    if (res.status === 401 && session()) signOut();
    const details = json?.meta?.errors?.map(e => e.message).join('; ');
    throw new Error(details || json?.meta?.message || `Lỗi ${res.status}`);
  }
  return json.data;
}

export function toast(message, bad = false) {
  const el = document.createElement('div');
  el.textContent = message;
  if (bad) el.className = 'bad';
  $('#toast').append(el);
  setTimeout(() => el.remove(), 4500);
}

export const routes = [];
/** route('/product/:id', handler, {role}) — handler nhận ({params, query}) và tự vẽ. */
export const route = (pattern, handler, options = {}) =>
  routes.push({ regex: new RegExp('^' + pattern.replace(/:(\w+)/g, '(?<$1>[^/]+)') + '$'), handler, ...options });

let generation = 0;
export async function render() {
  const [path, search] = (location.hash.slice(1) || '/').split('?');
  const found = routes.find(r => r.regex.test(path));
  if (!found) { location.hash = '#/'; return; }
  if ((found.auth || found.role) && !session()) { location.hash = '#/login'; return; }
  if (found.role && !has(found.role)) { toast('Bạn không có quyền vào trang này', true); location.hash = '#/'; return; }
  const mine = ++generation;
  try {
    await found.handler({ params: found.regex.exec(path).groups ?? {}, query: new URLSearchParams(search),
      stale: () => mine !== generation });
  } catch (e) {
    toast(e.message, true);
  }
}
export const paint = markup => { $('#app').innerHTML = markup.toString(); };

// Sự kiện: data-action="ten" trên phần tử, data-submit="ten" trên form.
export const actions = {};
async function run(el, name, event) {
  if (el.dataset.busy) return;
  el.dataset.busy = 1;
  try { await actions[name](el.dataset, el, event); }
  catch (e) { toast(e.message, true); }
  finally { delete el.dataset.busy; }
}
document.addEventListener('click', e => {
  const el = e.target.closest('[data-action]');
  if (el && !el.matches('input,select')) { e.preventDefault(); run(el, el.dataset.action, e); }
});
document.addEventListener('change', e => {
  const el = e.target.closest('input[data-action],select[data-action]');
  if (el) run(el, el.dataset.action, e);
});
document.addEventListener('submit', e => {
  const el = e.target.closest('form[data-submit]');
  if (el) { e.preventDefault(); run(el, el.dataset.submit, e); }
});

export const values = form => Object.fromEntries(new FormData(form));
export const openDialog = markup => { const d = $('#dialog'); d.innerHTML = markup.toString(); d.showModal(); };
export const closeDialog = () => $('#dialog').close();
actions.closeDialog = closeDialog;
actions.signOut = signOut;

export const pager = (page, action) => page.totalPages > 1 ? html`<div class="pager">
  <span class="muted small grow">Trang ${page.page + 1}/${page.totalPages} · ${page.totalElements} kết quả</span>
  <button data-action="${action}" data-page="${page.page - 1}" ${page.page === 0 ? 'disabled' : ''} aria-label="Trang trước">‹</button>
  <button class="on">${page.page + 1}</button>
  <button data-action="${action}" data-page="${page.page + 1}" ${page.page + 1 >= page.totalPages ? 'disabled' : ''} aria-label="Trang sau">›</button>
</div>` : '';

/** Đổi tham số trên URL (bộ lọc, phân trang) rồi router vẽ lại. */
export function setQuery(changes) {
  const [path, search] = location.hash.slice(1).split('?');
  const q = new URLSearchParams(search);
  for (const [k, v] of Object.entries(changes)) v === '' || v == null ? q.delete(k) : q.set(k, v);
  location.hash = `${path}?${q}`;
}
actions.page = d => setQuery({ page: d.page });
actions.filter = d => setQuery({ [d.key]: d.value, page: '' });

const active = prefix => (location.hash.slice(1).split('?')[0] === prefix ? 'on' : '');
export function storeLayout(content, cartCount) {
  const account = session();
  return html`<header class="top"><a class="brand" href="#/">Storefront</a>
    <nav><a class="${active('/')}" href="#/">Shop</a><a class="${active('/products')}" href="#/products">Categories</a>
      <a class="${active('/orders')}" href="#/orders">Tracking</a></nav>
    <form data-submit="search" role="search"><input name="q" placeholder="Tìm kiếm sản phẩm..." aria-label="Tìm kiếm sản phẩm"></form>
    <div class="tools"><a href="#/cart" aria-label="Giỏ hàng">${icon('shopping_cart')}${cartCount ? html` <span class="badge">${cartCount}</span>` : ''}</a>
      ${has('ADMIN') ? html`<a href="#/admin">Quản trị</a>` : ''}${has('SHIPPER') ? html`<a href="#/shipper">Shipper</a>` : ''}
      ${account ? html`<a href="#/account" aria-label="Tài khoản">${icon('account_circle')}</a>` : html`<a class="btn primary sm" href="#/login">Đăng nhập</a>`}</div>
  </header><main class="wrap">${content}</main>`;
}
actions.search = (_, form) => { location.hash = '#/products?q=' + encodeURIComponent(values(form).q); };

export function adminLayout(content) {
  const link = (path, ic, text) => html`<a class="${active(path)}" href="#${path}">${icon(ic)} ${text}</a>`;
  return html`<div class="shell"><aside class="side"><a class="brand" href="#/admin">Precision Ops</a>
    ${link('/admin', 'dashboard', 'Dashboard')}${link('/admin/confirm', 'fact_check', 'Xác nhận đơn')}
    ${link('/admin/products', 'inventory_2', 'Sản phẩm')}${link('/admin/returns', 'assignment_return', 'Trả hàng')}
    ${link('/admin/shipping', 'local_shipping', 'Vận chuyển')}
    <a class="last" href="#/">${icon('storefront')} Cửa hàng</a><button data-action="signOut">${icon('logout')} Đăng xuất</button>
    </aside><main class="wrap">${content}</main></div>`;
}
export function shipperLayout(content) {
  return html`<header class="top"><span class="brand">${icon('local_shipping')} LogisticsPro</span>
    <div class="tools"><a href="#/">Cửa hàng</a></div></header><main class="mobile">${content}</main>
    <nav class="bottom"><a class="${active('/shipper')}" href="#/shipper">${icon('assignment')}Công việc</a>
      <a class="${active('/shipper/pickup')}" href="#/shipper/pickup">${icon('qr_code_scanner')}Lấy hàng</a>
      <button data-action="signOut">${icon('logout')}Thoát</button></nav>`;
}
