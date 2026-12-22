import { actions, api, badge, closeDialog, date, dateTime, has, html, icon, img, label, money, openDialog, pager,
  paint, render, route, session, setQuery, shortId, storeLayout, toast, values } from './core.js';

const cartCount = async () => session() ? (await api('/cart')).items.length : 0;
const shop = async content => paint(storeLayout(content, await cartCount()));
const needLogin = () => { if (session()) return false; location.hash = '#/login'; return true; };

const productCard = p => html`<a class="product stack" href="#/product/${p.id}">
  <div class="pic">${img(p.thumbnail, '', p.name)}${badge(p.stockStatus)}</div>
  <div><div class="kicker">${p.categoryName}</div><h3>${p.name}</h3><div class="money">${money(p.price)}</div></div></a>`;

route('/', async () => {
  const [categories, products] = await Promise.all([api('/categories'), api('/products?size=8')]);
  await shop(html`
    <section class="hero stack"><span class="badge green" style="justify-self:start">Bộ sưu tập mới</span>
      <h1>Định nghĩa<br>sự chính xác.</h1>
      <p>Khám phá những sản phẩm công nghệ và thời trang hàng đầu, được tuyển chọn kỹ lưỡng cho phong cách sống hiện đại của bạn.</p>
      <div class="row"><a class="btn" href="#/products">Mua ngay ${icon('arrow_forward')}</a></div></section>
    <section class="stack"><div><div class="kicker">Khám phá</div><h2>Danh mục nổi bật</h2></div>
      <div class="cats">${categories.map(c => html`<a href="#/products?category=${c.id}">${c.name}</a>`)}</div></section>
    <section class="stack"><div class="row between"><h2>Sản phẩm nổi bật</h2><a href="#/products">Xem tất cả</a></div>
      <div class="grid">${products.items.map(productCard)}</div></section>`);
});

route('/products', async ({ query }) => {
  const category = query.get('category') ?? '', q = query.get('q') ?? '';
  const [categories, page] = await Promise.all([api('/categories'), api('/products?' + new URLSearchParams(
    { categoryId: category, keyword: q, page: query.get('page') ?? 0, size: 12 }))]);
  await shop(html`<h1>${q ? `Kết quả cho “${q}”` : 'Sản phẩm'}</h1>
    <div class="chips">${[{ id: '', name: 'Tất cả' }, ...categories].map(c => html`
      <button class="${c.id === category ? 'on' : ''}" data-action="filter" data-key="category" data-value="${c.id}">${c.name}</button>`)}</div>
    ${page.items.length ? html`<div class="grid">${page.items.map(productCard)}</div>` : html`<p class="muted">Không tìm thấy sản phẩm.</p>`}
    ${pager(page, 'page')}`);
});

const stars = n => html`<span class="stars" aria-label="${n} trên 5 sao">${'★'.repeat(Math.round(n))}${'☆'.repeat(5 - Math.round(n))}</span>`;

route('/product/:id', async ({ params, query }) => {
  const size = Number(query.get('reviews') ?? 3);
  const [p, reviews] = await Promise.all([api(`/products/${params.id}`), api(`/products/${params.id}/reviews?size=${size}`)]);
  const v = p.variants.find(x => x.id === query.get('variant')) ?? p.variants[0];
  const images = [p.thumbnail, ...p.images].filter(Boolean);
  await shop(html`<div class="cols" style="grid-template-columns:repeat(auto-fit,minmax(320px,1fr))">
    <div class="stack"><div class="card">${img(images[0], '', p.name)}</div>
      <div class="row">${images.map(u => html`<button class="ghost" data-action="showImage" data-url="${u}" aria-label="Xem ảnh">${img(u, 'thumb lg')}</button>`)}</div></div>
    <div class="stack">
      <div class="kicker"><a href="#/products">Sản phẩm</a> / <a href="#/products?category=${p.categoryId}">${p.categoryName}</a></div>
      <h1>${p.name}</h1>
      <div class="row">${stars(reviews.average)} <span class="muted">(${reviews.reviews.totalElements} đánh giá)</span><b class="small">SKU: ${v?.sku}</b></div>
      <div class="big money">${money(v?.price)}</div>
      ${p.variants.length > 1 ? html`<div class="chips">${p.variants.map(x => html`
        <button class="${x.id === v.id ? 'on' : ''}" data-action="filter" data-key="variant" data-value="${x.id}">${x.name}</button>`)}</div>` : ''}
      <div class="panel stack"><div class="row between"><b class="kicker">Kiểm tra tồn kho thời gian thực</b><span class="badge green">● Trực tiếp</span></div>
        ${p.variants.map(x => html`<div class="row between card" style="padding:10px 14px"><span>${x.name}</span>
          <b style="color:${x.stock ? 'var(--green)' : 'var(--red)'}">${x.stock ? `Còn ${x.stock} sản phẩm` : 'Hết hàng'}</b></div>`)}</div>
      <div><div class="kicker">Mô tả chi tiết</div><p>${p.description || 'Chưa có mô tả.'}</p></div>
      <form data-submit="buy" data-variant="${v?.id}">
        <div class="row"><input name="quantity" type="number" min="1" max="${v?.stock}" value="1" aria-label="Số lượng" style="width:90px">
          <button class="outline grow" name="mode" value="cart" ${v?.stock ? '' : 'disabled'}>${icon('add_shopping_cart')} Thêm vào giỏ hàng</button></div>
        <button class="primary" name="mode" value="now" ${v?.stock ? '' : 'disabled'}>MUA NGAY</button>
      </form>
    </div></div>
    <section class="stack"><div class="row between"><h2>Đánh giá khách hàng</h2>
      <div class="panel row"><span class="big money">${reviews.average}</span>/ 5.0
        ${session() ? html`<button class="sm" data-action="writeReview" data-product="${p.id}">Viết đánh giá</button>` : ''}</div></div>
      <div class="grid">${reviews.reviews.items.map(r => html`<article class="card stack"><div><b>${r.author}</b><div class="muted small">Đã mua hàng tại Storefront</div></div>
        ${stars(r.rating)}<p>${r.comment}</p><div class="muted small">${date(r.createdAt)}</div></article>`)}</div>
      ${reviews.reviews.totalElements > size ? html`<button style="justify-self:center" data-action="filter" data-key="reviews" data-value="${size + 9}">Xem thêm đánh giá</button>` : ''}
    </section>`);
});
actions.showImage = d => { document.querySelector('.card img').src = d.url; };
actions.buy = async (d, form, event) => {
  if (needLogin()) return;
  const quantity = Number(values(form).quantity);
  const cart = await api('/cart/items', { method: 'POST', body: { productVariantId: d.variant, quantity } });
  if (event.submitter.value === 'now') { location.hash = '#/cart'; return; }
  toast(`Đã thêm vào giỏ (${cart.items.length} mặt hàng)`);
  await render();
};
actions.writeReview = d => openDialog(html`<form data-submit="sendReview" data-product="${d.product}"><h3>Viết đánh giá</h3>
  <label>Số sao<select name="rating">${[5, 4, 3, 2, 1].map(n => html`<option>${n}</option>`)}</select></label>
  <label>Nhận xét<textarea name="comment" rows="3" maxlength="1000"></textarea></label>
  <div class="row end"><button type="button" class="ghost" data-action="closeDialog">Hủy</button><button class="primary">Gửi đánh giá</button></div></form>`);
actions.sendReview = async (d, form) => {
  const v = values(form);
  await api(`/products/${d.product}/reviews`, { method: 'POST', body: { rating: Number(v.rating), comment: v.comment } });
  closeDialog(); toast('Cảm ơn bạn đã đánh giá'); await render();
};

// Giỏ hàng. Các dòng được tick giữ ở đây; server luôn tính lại tiền từ DB.
let unticked = new Set();
const picked = i => i.available && !unticked.has(i.id); // dòng thiếu hàng không được tính vào đơn
route('/cart', async () => {
  const [cart, methods] = await Promise.all([api('/cart'), api('/payment-methods')]);
  const ids = cart.items.filter(picked).map(i => i.id);
  const summary = cart.items.length ? await api('/cart/calculate', { method: 'POST', body: { itemIds: ids } }) : cart;
  const account = session();
  await paint(storeLayout(html`<div><h1>Your Cart</h1><p class="muted">Kiểm tra tồn kho và chốt đơn hàng của bạn.</p></div>
    <div class="cols"><div class="stack">
      ${cart.items.some(i => !i.available) ? html`<div class="alert" role="alert"><b>Một số sản phẩm không đủ hàng, chưa tính vào đơn</b><br>Hãy giảm số lượng hoặc xóa dòng đó.</div>`
        : summary.errors?.length ? html`<div class="alert" role="alert"><b>Chưa thể đặt hàng</b><br>${summary.errors.join('. ')}</div>` : ''}
      ${cart.items.map(i => html`<article class="panel line ${i.available ? '' : 'faded'}">
        <input type="checkbox" data-action="tick" data-id="${i.id}" aria-label="Chọn ${i.productName}" ${picked(i) ? 'checked' : ''} ${i.available ? '' : 'disabled'}>
        ${img(i.thumbnail, 'thumb lg', i.productName)}
        <div class="grow"><a href="#/product/${i.productId}"><h3>${i.productName}</h3></a><div class="muted small">${i.variantName} · SKU: ${i.sku}</div>
          <div class="row"><span class="qty"><button data-action="quantity" data-id="${i.id}" data-q="${i.quantity - 1}" ${i.quantity <= 1 ? 'disabled' : ''} aria-label="Giảm">−</button><b>${i.quantity}</b>
            <button data-action="quantity" data-id="${i.id}" data-q="${i.quantity + 1}" aria-label="Tăng">+</button></span>
            <button class="ghost sm" data-action="removeItem" data-id="${i.id}">${icon('delete')} Xóa</button></div></div>
        <div class="stack" style="justify-items:end"><div class="money">${money(i.unitPrice)}</div>${i.available ? badge(i.stockStatus) : html`<span class="badge red">Không đủ hàng</span>`}
          ${i.stockStatus === 'LIMITED_STOCK' || !i.available ? html`<span class="small muted">còn ${i.stockQuantity}</span>` : ''}</div></article>`)}
      ${cart.items.length ? '' : html`<div class="panel">Giỏ hàng đang trống. <a href="#/products">Mua sắm ngay</a></div>`}
    </div>
    <aside class="panel stack"><h2>Order Summary</h2>
      <div class="row between"><span>Tạm tính</span><b>${money(summary.subtotalAmount)}</b></div>
      <div class="row between"><span>Giảm giá (5%)</span><b style="color:var(--green)">-${money(summary.discountAmount)}</b></div>
      <div class="row between"><span>Phí vận chuyển</span><b>${money(summary.shippingFee)}</b></div><hr style="width:100%">
      <div><div class="kicker">Tổng thanh toán</div><div class="big money">${money(summary.totalAmount)}</div></div>
      <form data-submit="checkout">
        <label>Người nhận<input name="recipientName" required maxlength="300" value="${account.name}"></label>
        <label>Số điện thoại<input name="recipientPhone" required maxlength="20" inputmode="tel"></label>
        <label>Địa chỉ (gồm tỉnh/thành phố)<textarea name="shippingAddress" required maxlength="500" rows="2"></textarea></label>
        <label>Thanh toán<select name="paymentMethod">${methods.filter(m => m.enabled).map(m => html`<option value="${m.code}">${label(m.code)}</option>`)}</select></label>
        <button class="primary" ${summary.canCheckout ? '' : 'disabled'}>Đặt hàng ${icon('arrow_forward')}</button>
        <button type="button" class="ghost" data-action="revalidate">${icon('inventory')} Kiểm tra lại tồn kho</button>
      </form></aside></div>`, cart.items.length));
}, { auth: true });
actions.tick = (d, el) => { el.checked ? unticked.delete(d.id) : unticked.add(d.id); return render(); };
actions.quantity = async d => { await api(`/cart/items/${d.id}`, { method: 'PATCH', body: { quantity: Number(d.q) } }); await render(); };
actions.removeItem = async d => { await api(`/cart/items/${d.id}`, { method: 'DELETE' }); await render(); };
actions.revalidate = async () => { await render(); toast('Đã kiểm tra lại tồn kho'); };
actions.checkout = async (_, form) => {
  const cart = await api('/cart');
  const itemIds = cart.items.filter(picked).map(i => i.id);
  const order = await api('/cart/checkout', { method: 'POST', body: { ...values(form), itemIds } });
  unticked = new Set();
  toast('Đặt hàng thành công');
  location.hash = '#/orders/' + order.id;
};

const TABS = [['', 'Tất cả'], ['PENDING', 'Chờ xác nhận'], ['CONFIRMED', 'Đang xử lý'], ['SHIPPING', 'Đang giao'],
  ['DELIVERED', 'Hoàn thành'], ['CANCELLED,REJECTED', 'Đã hủy']];
route('/orders', async ({ query }) => {
  const status = query.get('status') ?? '';
  const data = await api('/orders?' + new URLSearchParams({ status, page: query.get('page') ?? 0 }));
  const count = code => data.counts[code] ?? 0;
  await shop(html`<div class="row between"><div><h1>Đơn hàng của tôi</h1><p class="muted">Quản lý và theo dõi tiến độ các đơn hàng của bạn.</p></div>
      <div class="row"><div class="panel"><div class="kicker">Đang giao</div><div class="big money">${count('SHIPPING')}</div></div>
        <div class="panel"><div class="kicker">Hoàn thành</div><div class="big" style="color:var(--green)">${count('DELIVERED')}</div></div></div></div>
    <div class="chips">${TABS.map(([v, t]) => html`<button class="${v === status ? 'on' : ''}" data-action="filter" data-key="status" data-value="${v}">${t}</button>`)}</div>
    <div class="stack">${data.orders.items.map(o => html`<article class="panel cols" style="grid-template-columns:minmax(0,3fr) minmax(180px,1fr)">
      <div class="stack"><div class="row between"><span><span class="kicker">Mã đơn hàng</span> <b class="money">${shortId(o.id)}</b></span>${badge(o.status)}</div>
        <div class="stats"><div><div class="kicker">Ngày đặt</div><b>${date(o.createdAt)}</b></div><div><div class="kicker">Thanh toán</div><b>${label(o.paymentMethod)}</b></div>
          <div><div class="kicker">Sản phẩm</div><b>${o.totalQuantity} sản phẩm</b></div><div><div class="kicker">Tổng cộng</div><b class="money">${money(o.totalAmount)}</b></div></div>
        <div class="row">${o.items.slice(0, 5).map(i => img(i.thumbnail, 'thumb', i.name))}</div></div>
      <div class="stack"><a class="btn primary" href="#/orders/${o.id}">${icon('location_on')} Xem hành trình</a>
        ${o.status === 'DELIVERED' ? html`<button data-action="reorder" data-items="${JSON.stringify(o.items.map(i => [i.productVariantId, i.quantity]))}">${icon('history')} Mua lại đơn này</button>
          <a class="btn ghost" href="#/product/${o.items[0]?.productId}">Viết đánh giá</a>
          <button class="ghost" data-action="askReturn" data-id="${o.id}">Yêu cầu trả hàng</button>` : ''}</div></article>`)}
      ${data.orders.items.length ? '' : html`<p class="muted">Chưa có đơn hàng nào.</p>`}</div>
    ${pager(data.orders, 'page')}`);
}, { auth: true });
actions.reorder = async d => {
  for (const [productVariantId, quantity] of JSON.parse(d.items)) {
    await api('/cart/items', { method: 'POST', body: { productVariantId, quantity } });
  }
  location.hash = '#/cart';
};
actions.askReturn = d => openDialog(html`<form data-submit="sendReturn" data-id="${d.id}"><h3>Yêu cầu trả hàng ${shortId(d.id)}</h3>
  <label>Lý do<textarea name="reason" required maxlength="500" rows="3"></textarea></label>
  <div class="row end"><button type="button" class="ghost" data-action="closeDialog">Hủy</button><button class="primary">Gửi yêu cầu</button></div></form>`);
actions.sendReturn = async (d, form) => {
  await api(`/orders/${d.id}/returns`, { method: 'POST', body: values(form) });
  closeDialog(); toast('Đã gửi yêu cầu trả hàng');
};

route('/orders/:id', async ({ params }) => {
  const [t, order] = await Promise.all([api(`/orders/${params.id}/tracking`), api(`/orders/${params.id}`)]);
  await shop(html`<div class="row between"><div><div class="kicker">${t.trackingNumber ? 'Mã vận đơn' : 'Mã đơn hàng'}</div>
      <h1 class="money">${t.trackingNumber ?? shortId(t.orderId)}</h1></div>${badge(t.orderStatus)}</div>
    <div class="cols"><div class="stack">
      <div class="hero-card row between"><div><div class="kicker">${t.deliveredAt ? 'Đã giao ngày' : 'Dự kiến giao hàng'}</div>
          <h1>${date(t.deliveredAt ?? t.estimatedDeliveryAt)}</h1><div>${icon('local_shipping')} ${t.carrierName ?? 'Chưa có đơn vị vận chuyển'}${t.carrierPhone ? ` · ${t.carrierPhone}` : ''}</div></div>
        ${t.daysRemaining == null ? '' : html`<div style="text-align:center"><div class="big">${String(t.daysRemaining).padStart(2, '0')}</div><div class="kicker">ngày còn lại</div></div>`}</div>
      <div class="panel stack"><h2 class="money">Hành trình đơn hàng</h2><ol class="timeline">${t.timeline.map((e, i) => html`
        <li class="${i > 1 ? 'old' : ''}"><div class="row between"><b>${label(e.status)}</b><span class="small muted">${dateTime(e.occurredAt)}</span></div>
          <div>${e.note}${e.location ? ` — ${e.location}` : ''}</div></li>`)}</ol></div></div>
    <aside class="stack"><div class="card stack"><h3>Sản phẩm đã mua (${order.totalQuantity})</h3>
        ${order.items.map(i => html`<div class="line">${img(i.thumbnail, 'thumb', i.productName)}<div class="grow"><b>${i.productName}</b>
          <div class="small muted">${i.variantName} · SL ${i.quantity}</div><div class="money">${money(i.lineTotal)}</div></div></div>`)}
        <div class="row between"><span>Tổng tiền</span><b class="money">${money(order.totalAmount)}</b></div></div>
      <div class="card"><div class="kicker">${icon('location_on')} Địa chỉ nhận</div><h3>${order.recipientName}</h3><div>${order.recipientPhone}</div><div class="muted">${order.shippingAddress}</div></div>
      <div class="card stack"><div class="kicker">${icon('payments')} Phương thức thanh toán</div>${order.payments.map(p => html`<div class="row between"><b>${label(p.paymentMethod)}</b>${badge(p.status)}</div>`)}</div>
      ${t.currentLocation ? html`<div class="panel"><div class="kicker">Vị trí hiện tại</div><b class="money">${t.currentLocation}</b>
        <div><a target="_blank" rel="noopener noreferrer" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(t.currentLocation)}">Mở bản đồ</a></div></div>` : ''}
    </aside></div>`);
}, { auth: true });
