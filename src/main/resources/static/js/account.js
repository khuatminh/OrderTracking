import { actions, api, closeDialog, has, html, icon, paint, render, route, session, setPassword, signIn, storeLayout, toast, values } from './core.js';

const ROLES = [['USER', 'person', 'Khách hàng'], ['SHIPPER', 'two_wheeler', 'Shipper'], ['ADMIN', 'admin_panel_settings', 'Admin']];
// Tài khoản demo từ seed-full.sql, hiện sẵn để người xem thử ngay.
const DEMO = { USER: 'khach01', SHIPPER: 'shipper01', ADMIN: 'admin01' };
let role = 'USER';

route('/login', async ({ query }) => {
  const mode = query.get('mode') ?? 'login';
  const forms = {
    login: html`<div><h1>Chào mừng trở lại</h1><p class="muted">Vui lòng chọn vai trò và đăng nhập vào hệ thống</p></div>
      <div class="tabs">${ROLES.map(([v, ic, t]) => html`<button type="button" class="${v === role ? 'on' : ''}" data-action="role" data-role="${v}">${icon(ic)}${t}</button>`)}</div>
      <form data-submit="login"><label>Email, số điện thoại hoặc tên đăng nhập<input name="login" required autocomplete="username"></label>
        <label>Mật khẩu<input name="password" type="password" required autocomplete="current-password"></label>
        <div class="row end"><a href="#/login?mode=forgot">Quên mật khẩu?</a></div>
        <button class="primary">Đăng nhập vào hệ thống ${icon('arrow_forward')}</button></form>
      <div class="panel small">Tài khoản demo: <b>${DEMO[role]}</b> / <b>Demo123!</b></div>
      <p style="text-align:center">Chưa có tài khoản? <a href="#/login?mode=register"><b>Đăng ký ngay</b></a></p>`,
    register: html`<h1>Tạo tài khoản</h1><form data-submit="register">
        <label>Họ tên<input name="name" required></label><label>Email<input name="email" type="email" required></label>
        <label>Số điện thoại<input name="phone" required inputmode="tel"></label><label>Ngày sinh<input name="dob" type="date" required></label>
        <label>Mật khẩu (8+ ký tự, có chữ và số)<input name="password" type="password" minlength="8" required autocomplete="new-password"></label>
        <button class="primary">Đăng ký</button></form><a href="#/login">Đã có tài khoản? Đăng nhập</a>`,
    forgot: html`<h1>Quên mật khẩu</h1><form data-submit="forgot"><label>Email<input name="email" type="email" required></label>
        <button class="primary">Gửi mã đặt lại</button></form>
      <h3>Đã có mã?</h3><form data-submit="reset"><label>Mã đặt lại<input name="token" required></label>
        <label>Mật khẩu mới<input name="newPassword" type="password" minlength="8" required autocomplete="new-password"></label>
        <button>Đặt lại mật khẩu</button></form><a href="#/login">Quay lại đăng nhập</a>`,
  };
  paint(html`<div class="split"><div class="art"><a href="#/" class="brand" style="color:#fff">${icon('local_shipping')} LogisticsPro</a>
      <div class="stack"><h1>Chuyên nghiệp hóa mọi điểm chạm giao vận.</h1>
        <p>Hệ thống quản lý chuỗi cung ứng kết nối liền mạch giữa Khách hàng, Shipper và Đội ngũ Admin.</p></div>
      <div class="small">OrderTracking · dự án demo</div></div>
    <div class="form"><div class="stack">${forms[mode] ?? forms.login}</div></div></div>`);
});
actions.role = d => { role = d.role; return render(); };
actions.login = async (_, form) => {
  const body = { ...values(form), role };
  const account = await api('/auth/login', { method: 'POST', body });
  signIn(account, body.password);
  location.hash = role === 'ADMIN' ? '#/admin' : role === 'SHIPPER' ? '#/shipper' : '#/';
};
actions.register = async (_, form) => {
  await api('/auth/register', { method: 'POST', body: values(form) });
  toast('Đăng ký thành công, mời bạn đăng nhập'); role = 'USER'; location.hash = '#/login';
};
actions.forgot = async (_, form) => toast((await api('/auth/forgot-password', { method: 'POST', body: values(form) })).message);
actions.reset = async (_, form) => {
  await api('/auth/reset-password', { method: 'POST', body: values(form) });
  toast('Đã đặt lại mật khẩu'); location.hash = '#/login';
};

route('/account', async () => {
  const a = session();
  paint(storeLayout(html`<h1>Tài khoản</h1><div class="card stack" style="max-width:480px"><div><b>${a.name}</b><div class="muted">${a.username} · ${a.roles.join(', ')}</div></div>
    <form data-submit="changePassword"><label>Mật khẩu hiện tại<input name="currentPassword" type="password" required autocomplete="current-password"></label>
      <label>Mật khẩu mới<input name="newPassword" type="password" minlength="8" required autocomplete="new-password"></label><button class="primary">Đổi mật khẩu</button></form>
    <button class="danger" data-action="signOut">Đăng xuất</button></div>`));
}, { auth: true });
actions.changePassword = async (_, form) => {
  const body = values(form);
  await api('/auth/password', { method: 'PUT', body });
  setPassword(body.newPassword); form.reset(); toast('Đã đổi mật khẩu');
};
