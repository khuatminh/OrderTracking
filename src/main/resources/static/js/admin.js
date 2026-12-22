import { actions, adminLayout, api, badge, closeDialog, date, dateTime, html, icon, img, label, money, openDialog,
  pager, paint, render, route, session, setQuery, shortId, toast, values } from './core.js';

const admin = { role: 'ADMIN' };
const page = content => paint(adminLayout(content));
const stat = (title, value, note = '', cls = 'panel') => html`<div class="${cls}"><div class="kicker">${title}</div><div class="big">${value}</div><div class="small">${note}</div></div>`;
const search = (q, placeholder) => html`<form data-submit="adminSearch" class="row" role="search" style="display:flex">
  <input name="q" value="${q}" placeholder="${placeholder}" aria-label="${placeholder}" class="grow"><button>${icon('search')} Tìm</button></form>`;
actions.adminSearch = (_, form) => setQuery({ q: values(form).q, page: '' });

const orderTable = orders => html`<div class="table-wrap"><table><thead><tr><th>Mã đơn</th><th>Khách hàng</th><th>Ngày tạo</th><th>Số tiền</th><th>Trạng thái</th><th>Đơn vị vận chuyển</th><th></th></tr></thead>
  <tbody>${orders.map(o => html`<tr><td class="money">${shortId(o.id)}</td><td>${o.recipientName}<div class="small muted">${o.recipientPhone}</div></td><td>${dateTime(o.createdAt)}</td>
    <td><b>${money(o.totalAmount)}</b></td><td>${badge(o.status)}</td><td>${o.carrierName ?? html`<span class="muted">Chưa gán</span>`}</td>
    <td>${o.status === 'PENDING' ? html`<button class="sm" data-action="decide" data-id="${o.id}" data-verb="confirm">Xác nhận</button>` : ''}</td></tr>`)}</tbody></table></div>`;
actions.decide = async d => {
  if (d.verb === 'reject' && !confirm('Từ chối đơn này? Hàng sẽ được hoàn lại kho.')) return;
  await api(`/admin/orders/${d.id}/${d.verb}`, { method: 'PATCH' });
  toast(d.verb === 'confirm' ? 'Đã xác nhận đơn' : 'Đã từ chối đơn'); await render();
};

route('/admin', async ({ query }) => {
  const q = query.get('q') ?? '', status = query.get('status') ?? '';
  const [s, orders] = await Promise.all([api('/admin/dashboard/stats'),
    api('/admin/orders?' + new URLSearchParams({ keyword: q, status, page: query.get('page') ?? 0, size: 8 }))]);
  const count = c => s.ordersByStatus[c] ?? 0;
  const COLORS = ['#00288e', '#3b5bc4', '#4edea3', '#9a4d00', '#ba1a1a', '#8891ad'];
  let from = 0;
  const slices = s.carriers.map((c, i) => `${COLORS[i % 6]} ${from}% ${from += Number(c.percent)}%`).join(',');
  const rate = (n, d) => d ? Math.round(n * 100 / d) : 0;
  page(html`<div class="row between"><div><h1>Order Operations</h1><p class="muted">Đơn hàng từ ${date(s.from)} đến ${date(s.to)}</p></div>
      <button class="primary" data-action="bulkConfirm">${icon('check_circle')} Xác nhận hàng loạt</button></div>
    <div class="stats">${stat('Doanh thu (tháng này)', money(s.revenue), s.revenueGrowthPercent == null ? 'Kỳ trước chưa có doanh thu' : `${s.revenueGrowthPercent}% so với kỳ trước`, 'hero-card')}
      ${stat('Tổng đơn', s.totalOrders)}${stat('Chờ xác nhận', count('PENDING'), 'Cần xử lý')}${stat('Đang giao', count('SHIPPING'))}
      ${stat('Giao lỗi', s.failedShipments, `${s.failureRatePercent ?? 0}% kiện hàng`)}</div>
    <section class="card stack"><div class="row between"><h2>Đơn hàng gần đây</h2>${search(q, 'Tìm mã đơn, tên, SĐT...')}</div>
      <div class="chips">${['', 'PENDING', 'CONFIRMED', 'SHIPPING', 'DELIVERED', 'CANCELLED', 'REJECTED'].map(v => html`
        <button class="${v === status ? 'on' : ''}" data-action="filter" data-key="status" data-value="${v}">${v ? label(v) : 'Tất cả'}</button>`)}</div>
      ${orderTable(orders.items)}${pager(orders, 'page')}</section>
    <div class="cols"><section class="card stack"><h2>Chỉ số vận hành</h2>
        ${[['Tỷ lệ đơn đã xử lý', rate(s.totalOrders - count('PENDING'), s.totalOrders)], ['Tỷ lệ giao không lỗi', rate(s.totalShipments - s.failedShipments, s.totalShipments)]]
          .map(([t, v]) => html`<div><div class="row between"><b>${t}</b><b>${v}%</b></div><div class="bar"><i style="width:${v}%"></i></div></div>`)}</section>
      <section class="panel stack"><h2>Carrier Distribution</h2>
        <div class="donut" style="background:conic-gradient(${slices || '#d3d6e6 0 100%'})"><span><b class="big">${s.totalShipments}</b>kiện</span></div>
        ${s.carriers.map((c, i) => html`<div class="row between"><span><b style="color:${COLORS[i % 6]}">●</b> ${c.carrierName}</span><b>${c.percent}%</b></div>`)}</section></div>`);
}, admin);
actions.bulkConfirm = async () => {
  const pending = await api('/admin/orders?status=PENDING&size=100');
  if (!pending.totalElements) return toast('Không có đơn chờ xác nhận');
  if (!confirm(`Xác nhận ${pending.items.length} đơn đang chờ?`)) return;
  for (const o of pending.items) await api(`/admin/orders/${o.id}/confirm`, { method: 'PATCH' });
  toast(`Đã xác nhận ${pending.items.length} đơn`); await render();
};

route('/admin/confirm', async ({ query }) => {
  const q = query.get('q') ?? '';
  const today = new Date().toLocaleDateString('sv-SE');
  const [orders, stats] = await Promise.all([
    api('/admin/orders?' + new URLSearchParams({ status: 'PENDING', keyword: q, page: query.get('page') ?? 0, size: 6 })),
    api(`/admin/dashboard/stats?from=${today}&to=${today}`)]);
  page(html`<div class="row between"><div><div class="kicker">Quản lý vận hành</div><h1>Xác nhận Đơn hàng</h1>
      <p class="muted">Bạn có <b class="money">${orders.totalElements} đơn hàng</b> đang chờ xử lý.</p></div>${search(q, 'Tìm kiếm đơn hàng...')}</div>
    <div class="cols"><div class="stack">${orders.items.map(o => {
      // Checkout đã trừ kho; tồn hiển thị là số còn lại sau đơn này.
      return html`<article class="card stack"><div class="row between"><div><h3 class="money">${shortId(o.id)}</h3><div class="small muted">Khách hàng: ${o.recipientName} · ${dateTime(o.createdAt)}</div></div>
          <div style="text-align:right"><div class="big money" style="font-size:22px">${money(o.totalAmount)}</div><div class="small">${label(o.paymentMethod)} · ${label(o.paymentStatus)}</div></div></div>
        <div class="table-wrap"><table><thead><tr><th>Sản phẩm</th><th>SL</th><th>Tồn còn lại</th><th>Đơn giá</th></tr></thead><tbody>${o.items.map(i => html`
          <tr><td>${i.name}<div class="small muted">${i.variantName}</div></td><td>${i.quantity}</td><td>${i.stock}</td><td>${money(i.unitPrice)}</td></tr>`)}</tbody></table></div>
        <div class="row between"><span class="small">${icon('location_on')} ${o.shippingAddress}</span><div class="row">
          <button class="danger" data-action="decide" data-verb="reject" data-id="${o.id}">Từ chối đơn</button>
          <button class="primary" data-action="decide" data-verb="confirm" data-id="${o.id}">Xác nhận đơn</button></div></div></article>`; })}
      ${orders.items.length ? '' : html`<p class="muted">Không còn đơn nào chờ xác nhận.</p>`}${pager(orders, 'page')}</div>
    <aside class="hero-card stack"><h3>Thống kê ngày hôm nay</h3><div class="big">${stats.totalOrders}</div><div class="kicker">Tổng đơn hàng</div>
      <div class="row between"><span><b class="big">${stats.ordersByStatus.DELIVERED ?? 0}</b><br>Thành công</span><span><b class="big">${stats.ordersByStatus.PENDING ?? 0}</b><br>Chờ xử lý</span></div></aside></div>`);
}, admin);

let categories = [], rows = [];
route('/admin/products', async ({ query }) => {
  const q = query.get('q') ?? '', categoryId = query.get('category') ?? '';
  const n = query.get('page') ?? 0;
  const [stats, result, cats] = await Promise.all([api('/admin/products/stats'),
    q ? api('/admin/products/search?' + new URLSearchParams({ keyword: q, page: n }))
      : api('/admin/products?' + new URLSearchParams({ categoryId, page: n })), api('/categories')]);
  categories = cats; rows = result.items;
  page(html`<div class="row between"><div><h1>Quản lý sản phẩm</h1><p class="muted">Kiểm soát danh mục hàng hóa và lưu kho thời gian thực.</p></div>
      <button class="primary" data-action="editProduct">${icon('add_circle')} Thêm sản phẩm mới</button></div>
    <div class="stats">${stat('Tổng giá trị tồn kho', money(stats.totalInventoryValue))}${stat('Tổng sản phẩm', stats.totalProducts)}
      ${stat('Sắp hết hàng', stats.lowStockProducts)}${stat('Hết hàng', stats.outOfStockProducts)}</div>
    <section class="card stack"><div class="row between">${search(q, 'Tìm kiếm theo tên hoặc SKU...')}
        <div class="row"><select data-action="category" aria-label="Lọc danh mục"><option value="">Mọi danh mục</option>${categories.map(c => html`<option value="${c.id}" ${c.id === categoryId ? 'selected' : ''}>${c.name}</option>`)}</select>
        <button data-action="exportCsv">${icon('download')} Xuất CSV</button></div></div>
      <div class="table-wrap"><table><thead><tr><th>Tên sản phẩm</th><th>SKU</th><th>Giá</th><th>Số lượng</th><th>Trạng thái</th><th></th></tr></thead><tbody>
        ${rows.map(p => html`<tr><td><div class="line">${img(p.thumbnail, 'thumb', p.name)}<div><b>${p.name}</b><div class="small muted">${p.categoryName}</div></div></div></td>
          <td><code>${p.sku}</code></td><td>${money(p.price)}</td><td>${p.stock}</td><td>${badge(p.stockStatus)}</td>
          <td class="row"><button class="sm" data-action="editProduct" data-id="${p.id}" aria-label="Sửa ${p.name}">${icon('edit')}</button>
            <button class="sm danger" data-action="deleteProduct" data-id="${p.id}" aria-label="Xóa ${p.name}">${icon('delete')}</button></td></tr>`)}</tbody></table></div>
      ${pager(result, 'page')}</section>`);
}, admin);
actions.category = (_, el) => setQuery({ category: el.value, q: '', page: '' });
actions.editProduct = async d => {
  const p = d.id ? await api(`/admin/products/${d.id}`) : null;
  openDialog(html`<form data-submit="saveProduct" data-id="${p?.id}" data-version="${p?.version}"><h3>Chi tiết sản phẩm</h3>
    <label>Ảnh sản phẩm (PNG/JPEG ≤ 5MB)<input type="file" accept="image/png,image/jpeg" data-action="upload"></label>
    <label>URL ảnh<input name="thumbnail" value="${p?.thumbnail}" maxlength="500"></label>
    <label>Tên sản phẩm<input name="name" required value="${p?.name}"></label>
    <label>Mã SKU<input name="sku" required value="${p?.sku}"></label>
    <label>Danh mục<select name="categoryId" required>${categories.map(c => html`<option value="${c.id}" ${c.id === p?.categoryId ? 'selected' : ''}>${c.name}</option>`)}</select></label>
    <label>Giá bán (VND)<input name="price" type="number" min="0" required value="${p?.price}"></label>
    <label>Tồn kho<input name="stock" type="number" min="0" required value="${p?.stock ?? 0}"></label>
    <label>Mô tả<textarea name="description" rows="3">${p?.description}</textarea></label>
    <div class="row end"><button type="button" class="ghost" data-action="closeDialog">Hủy</button><button class="primary">Lưu thay đổi</button></div></form>`);
};
actions.upload = async (_, input) => {
  if (!input.files[0]) return;
  const body = new FormData();
  body.append('file', input.files[0]);
  input.form.elements.thumbnail.value = (await api('/admin/uploads', { method: 'POST', body })).url;
  toast('Đã tải ảnh lên');
};
actions.saveProduct = async (d, form) => {
  const v = values(form);
  const body = { ...v, price: Number(v.price), stock: Number(v.stock) };
  if (d.id) body.version = Number(d.version);
  await api('/admin/products' + (d.id ? '/' + d.id : ''), { method: d.id ? 'PUT' : 'POST', body });
  closeDialog(); toast('Đã lưu sản phẩm'); await render();
};
actions.deleteProduct = async d => {
  if (!confirm('Ngừng bán và ẩn sản phẩm này?')) return;
  await api(`/admin/products/${d.id}`, { method: 'DELETE' }); toast('Đã xóa sản phẩm'); await render();
};
actions.exportCsv = async () => {
  const res = await fetch('/api/admin/products/export-csv', { headers: { Authorization: session().token }, credentials: 'omit' });
  if (!res.ok) throw new Error('Không xuất được CSV');
  const a = document.createElement('a');
  a.href = URL.createObjectURL(await res.blob()); a.download = 'products.csv'; a.click();
  URL.revokeObjectURL(a.href);
};

const NEXT = { PENDING: [['RECEIVED', 'Đã nhận hàng'], ['IN_TRANSIT', 'Đang gửi về'], ['REJECTED', 'Từ chối']],
  IN_TRANSIT: [['RECEIVED', 'Đã nhận hàng']], RECEIVED: [['RESTOCKED', 'Nhập lại kho']], RESTOCKED: [['REFUNDED', 'Hoàn tiền']] };
route('/admin/returns', async ({ query }) => {
  const status = query.get('status') ?? '';
  const [s, list] = await Promise.all([api('/admin/returns/stats'),
    api('/admin/returns?' + new URLSearchParams({ status, page: query.get('page') ?? 0 }))]);
  page(html`<div><h1>Returns Management</h1><p class="muted">Quản lý hàng hoàn và hoàn tiền.</p></div>
    <div class="stats">${stat('Đang xử lý', s.activeReturns, '', 'hero-card')}${stat('Chờ kiểm hàng', s.awaitingInspection)}${stat('Đã hoàn tiền', money(s.totalRefunds))}</div>
    <div class="chips">${['', ...Object.keys(s.byStatus)].map(v => html`<button class="${v === status ? 'on' : ''}" data-action="filter" data-key="status" data-value="${v}">${v ? label(v) : 'Tất cả'}</button>`)}</div>
    <div class="table-wrap"><table><thead><tr><th>Mã trả</th><th>Khách / Đơn</th><th>Lý do</th><th>Nguồn</th><th>Số tiền hoàn</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>
      ${list.items.map(r => html`<tr><td class="money">${shortId(r.id)}<div class="small muted">${dateTime(r.createdAt)}</div></td><td>${r.customerName}<div class="small muted">${shortId(r.orderId)}</div></td>
        <td>${r.reason}</td><td>${r.origin === 'FAILED_DELIVERY' ? 'Giao thất bại' : 'Khách yêu cầu'}</td><td>${money(r.refundAmount)}</td><td>${badge(r.status)}</td>
        <td><div class="row">${(NEXT[r.status] ?? []).filter(([to]) => to !== 'REFUNDED' || r.refundAmount).map(([to, text]) => html`<button class="sm" data-action="moveReturn" data-id="${r.id}" data-to="${to}">${text}</button>`)}</div></td></tr>`)}
    </tbody></table></div>${list.items.length ? '' : html`<p class="muted">Chưa có yêu cầu trả hàng.</p>`}${pager(list, 'page')}`);
}, admin);
actions.moveReturn = async d => {
  await api(`/admin/returns/${d.id}`, { method: 'PATCH', body: { status: d.to } }); toast('Đã cập nhật'); await render();
};

route('/admin/shipping', async () => {
  const [carriers, methods] = await Promise.all([api('/admin/carriers'), api('/payment-methods')]);
  const toggle = (on, action, data, text) => html`<label class="row" style="text-transform:none"><input type="checkbox" role="switch" data-action="${action}" data-key="${data}" ${on ? 'checked' : ''}>${text}</label>`;
  page(html`<div><div class="kicker">Cấu hình hệ thống</div><h1>Quản lý vận chuyển</h1></div>
    <div class="cols"><section class="panel stack"><div class="row between"><h2>Đối tác vận chuyển</h2><button data-action="newCarrier">${icon('add')} Thêm đối tác</button></div>
      ${carriers.map(c => html`<div class="card row between ${c.active ? '' : 'muted'}"><div><h3>${c.name}</h3><div class="small muted">${c.code}${c.phoneNumber ? ` · ${c.phoneNumber}` : ''}</div></div>
        ${toggle(c.active, 'carrier', c.id, c.active ? 'Đang hoạt động' : 'Tạm dừng')}</div>`)}</section>
    <section class="hero-card stack"><h2>Phương thức thanh toán</h2>${methods.map(m => html`<div class="card row between" style="color:var(--ink)"><b>${label(m.code)}</b>${toggle(m.enabled, 'method', m.code, m.enabled ? 'Bật' : 'Tắt')}</div>`)}</section></div>`);
}, admin);
actions.carrier = async (d, el) => { await api(`/admin/carriers/${d.key}`, { method: 'PATCH', body: { active: el.checked } }); await render(); };
actions.method = async (d, el) => { await api(`/admin/payment-methods/${d.key}`, { method: 'PATCH', body: { enabled: el.checked } }); await render(); };
actions.newCarrier = () => openDialog(html`<form data-submit="saveCarrier"><h3>Thêm đối tác vận chuyển</h3>
  <label>Tên<input name="name" required maxlength="200"></label><label>Mã<input name="code" required maxlength="50"></label><label>Điện thoại<input name="phoneNumber" maxlength="20"></label>
  <div class="row end"><button type="button" class="ghost" data-action="closeDialog">Hủy</button><button class="primary">Lưu</button></div></form>`);
actions.saveCarrier = async (_, form) => { await api('/admin/carriers', { method: 'POST', body: values(form) }); closeDialog(); toast('Đã thêm đối tác'); await render(); };
