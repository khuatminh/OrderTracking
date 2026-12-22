import { render, route, paint, html } from './core.js';
import './shop.js';
import './account.js';
import './admin.js';
import './shipper.js';

window.addEventListener('hashchange', () => { window.scrollTo(0, 0); render(); });
render();
