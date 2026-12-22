import { actions, api, badge, closeDialog, dateTime, html, icon, label, money, openDialog, paint, render, route,
  shipperLayout, shortId, toast, values } from './core.js';

const shipper = { role: 'SHIPPER' };
const maps = address => 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(address);
const recipient = s => html`<div>${icon('person')} <b>${s.recipientName}</b><br><a href="tel:${s.recipientPhone}">${icon('call')} ${s.recipientPhone}</a></div>
  <div>${icon('location_on')} ${s.shippingAddress}<br><a target="_blank" rel="noopener noreferrer" href="${maps(s.shippingAddress)}">${icon('map')} Mở bản đồ</a></div>`;

route('/shipper', async () => {
  const [mine, pending, summary] = await Promise.all([api('/shipper/shipments'), api('/shipper/orders/pending'), api('/shipper/summary')]);
  paint(shipperLayout(html`<div class="row"><div class="hero-card grow"><div class="kicker">Hiệu suất hôm nay</div><div class="big">${summary.efficiency == null ? '—' : summary.efficiency + '%'}</div></div>
      <div class="panel"><div class="big money">${summary.done}</div><div class="kicker">Đã giao</div></div>
      <div class="panel"><div class="big" style="color:var(--red)">${summary.failed}</div><div class="kicker">Lỗi</div></div></div>
    <h2>Đang giữ (${mine.length})</h2>
    ${mine.map(s => html`<article class="card stack"><div class="row between"><div><div class="kicker">Mã đơn</div><h3 class="money">${shortId(s.orderId)}</h3></div>${badge(s.status)}<b>${s.totalQuantity} món</b></div>
      ${recipient(s)}<div class="small">Thu: <b>${money(s.totalAmount)}</b> · ${s.trackingNumber}</div>
      <div class="row"><a class="btn success grow" href="#/shipper/pickup?shipment=${s.id}">Giao hàng</a>
        <button class="grow" data-action="update" data-id="${s.id}">Cập nhật trạng thái</button></div></article>`)}
    ${mine.length ? '' : html`<p class="muted">Bạn chưa giữ kiện nào.</p>`}
    <div class="row between"><h2>Hàng đợi</h2><span class="muted">${pending.length} chờ lấy</span></div>
    ${pending.slice(0, 10).map(o => html`<div class="panel row between"><div><b>${shortId(o.orderId)}</b><div class="small muted">${o.totalQuantity} món · ${o.shippingAddress}</div></div>
      <button class="primary sm" data-action="pickup" data-id="${o.orderId}">Nhận đơn</button></div>`)}
    <h2>Hôm nay</h2><ol class="timeline">${summary.timeline.map(e => html`<li><b>${label(e.status)} ${shortId(e.orderId)}</b><div class="small muted">${dateTime(e.occurredAt)} ${e.location ?? ''}</div></li>`)}</ol>`));
}, shipper);
actions.pickup = async d => {
  const s = await api(`/shipper/orders/${encodeURIComponent(d.id)}/pickup`, { method: 'POST' });
  toast('Đã nhận đơn'); location.hash = '#/shipper/pickup?shipment=' + s.id;
};
actions.update = d => openDialog(html`<form data-submit="sendStatus" data-id="${d.id}"><h3>Cập nhật trạng thái</h3>
  <label>Trạng thái<select name="status">${['IN_TRANSIT', 'AT_SORT_FACILITY', 'FAILED'].map(s => html`<option value="${s}">${label(s)}</option>`)}</select></label>
  <label>Vị trí<input name="location" maxlength="500"></label><label>Ghi chú (bắt buộc nếu giao thất bại)<textarea name="note" rows="2" maxlength="500"></textarea></label>
  <div class="row end"><button type="button" class="ghost" data-action="closeDialog">Hủy</button><button class="primary">Lưu</button></div></form>`);
actions.sendStatus = async (d, form) => {
  await api(`/shipper/shipments/${d.id}/status`, { method: 'PATCH', body: values(form) });
  closeDialog(); toast('Đã cập nhật'); await render();
};

// Màn "Xác nhận Giao/Nhận": quét mã để lấy hàng, chụp ảnh đồng kiểm và ký tên để hoàn tất.
let camera = null;
const stopCamera = () => { camera?.getTracks().forEach(t => t.stop()); camera = null; };
window.addEventListener('hashchange', stopCamera);

route('/shipper/pickup', async ({ query }) => {
  const mine = await api('/shipper/shipments');
  const s = mine.find(x => x.id === query.get('shipment')) ?? mine[0];
  paint(shipperLayout(html`<div class="row between"><h2 class="money">Lấy hàng (Picking)</h2></div>
    <div class="card stack"><video id="video" playsinline muted hidden></video>
      <button class="primary" data-action="scan">${icon('photo_camera')} MỞ CAMERA QUÉT MÃ</button>
      <form data-submit="manualPickup"><label>Hoặc nhập mã đơn<input name="id" required placeholder="ID đơn hàng"></label><button>Nhận đơn</button></form></div>
    ${s ? html`<h2 class="money">Thông tin giao nhận</h2><div class="panel stack"><b class="money">${shortId(s.orderId)} · ${s.trackingNumber}</b>${recipient(s)}</div>
      <h2 class="money">Xác nhận giao hàng</h2><form class="card" data-submit="deliver" data-id="${s.id}">
        <label>${icon('add_a_photo')} Chụp ảnh đồng kiểm<input name="photo" type="file" accept="image/png,image/jpeg" capture="environment" required></label>
        <div class="row between"><span class="kicker">Vùng ký tên (khách ký nhận)</span><button type="button" class="ghost sm" data-action="clearSign">Xóa chữ ký</button></div>
        <canvas class="sign" id="sign" width="700" height="300" aria-label="Vùng ký tên"></canvas>
        <label>Vị trí giao<input name="location" maxlength="500"></label>
        <button class="success">${icon('check_circle')} HOÀN TẤT GIAO HÀNG</button></form>` : html`<p class="muted">Chưa có kiện nào để giao.</p>`}`));
  signaturePad();
}, shipper);

let signed = false;
function signaturePad() {
  const c = document.getElementById('sign');
  signed = false;
  if (!c) return;
  const g = c.getContext('2d');
  g.lineWidth = 4; g.lineCap = 'round'; g.strokeStyle = '#151c2c';
  const at = e => { const r = c.getBoundingClientRect(); return [(e.clientX - r.left) * c.width / r.width, (e.clientY - r.top) * c.height / r.height]; };
  c.onpointerdown = e => { c.setPointerCapture(e.pointerId); g.beginPath(); g.moveTo(...at(e)); };
  c.onpointermove = e => { if (e.buttons) { g.lineTo(...at(e)); g.stroke(); signed = true; } };
}
actions.clearSign = () => { const c = document.getElementById('sign'); c.getContext('2d').clearRect(0, 0, c.width, c.height); signed = false; };
actions.deliver = async (d, form) => {
  if (!signed) throw new Error('Vui lòng để khách ký nhận');
  const body = new FormData(form);
  body.append('signature', await new Promise(done => document.getElementById('sign').toBlob(done, 'image/png')), 'signature.png');
  await api(`/shipper/shipments/${d.id}/deliver`, { method: 'POST', body });
  toast('Giao hàng thành công'); location.hash = '#/shipper';
};
actions.manualPickup = (_, form) => actions.pickup({ id: values(form).id.trim() });
actions.scan = async () => {
  if (!('BarcodeDetector' in window)) throw new Error('Trình duyệt này chưa hỗ trợ quét mã, hãy nhập mã đơn bên dưới');
  const video = document.getElementById('video');
  camera = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
  video.srcObject = camera; video.hidden = false; await video.play();
  const detector = new BarcodeDetector({ formats: ['qr_code', 'code_128'] });
  while (camera) {
    const [code] = await detector.detect(video);
    if (code) { stopCamera(); return actions.pickup({ id: code.rawValue.trim() }); }
    await new Promise(r => setTimeout(r, 300));
  }
};
