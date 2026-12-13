'use strict';
const el = id => document.getElementById(id);
let token, page = 0, pending, busy = false, registering = false;

function logout() {
    token = pending = undefined;
    page = 0;
    for (const id of ['member', 'admin', 'logout']) el(id).hidden = true;
    for (const id of ['identity', 'customer', 'points', 'rows', 'notice']) el(id).replaceChildren();
    document.querySelectorAll('form').forEach(form => form.reset());
    el('auth').hidden = false;
}

async function api(path, body, key) {
    const headers = {};
    if (token) headers.Authorization = 'Bearer ' + token;
    if (body) headers['Content-Type'] = 'application/json';
    if (key) headers['Idempotency-Key'] = key;
    const res = await fetch('/api/' + path, {
        method: body ? 'POST' : 'GET', headers, body: JSON.stringify(body),
        signal: AbortSignal.timeout(15000)
    });
    if (res.status === 401 && token) {
        logout();
        throw Error('Session expired. Sign in again and check your activity.');
    }
    const data = await res.json();
    if (!res.ok) throw Error(data.error || 'Request failed');
    return data;
}

async function run(action) {
    if (busy) return;
    busy = true;
    document.querySelector('main').inert = true;
    el('logout').disabled = true;
    el('notice').textContent = 'Loading…';
    try {
        el('notice').textContent = await action() || '';
    } catch (err) {
        el('notice').textContent = err.message + (pending ? ' Check activity before changing the request. Retry unchanged to reuse its key.' : '');
    } finally {
        busy = false;
        document.querySelector('main').inert = false;
        el('logout').disabled = false;
    }
}

async function refresh() {
    const path = el('history').value;
    el('rows').replaceChildren();
    el('points').textContent = '—';
    el('page').textContent = 'Page ' + (page + 1);
    el('prev').disabled = page === 0;
    el('next').disabled = true;
    const [balance, rows] = await Promise.all([
        api('rewards'), api(path + '?size=10&page=' + page + '&sort=' + el('sort').value)
    ]);
    el('points').textContent = balance.points.toLocaleString();
    el('next').disabled = rows.length < 10;
    for (const row of rows) {
        const li = document.createElement('li');
        const value = document.createElement('b');
        const date = new Date(row.created_at).toLocaleString();
        li.textContent = date + ' · ' + (row.merchant || row.entry_type || 'Redemption');
        value.textContent = path === 'transactions'
            ? '$' + Number(row.amount).toFixed(2) + ' · ' + row.status.replaceAll('_', ' ')
            : row.points.toLocaleString() + ' pts';
        li.append(value);
        el('rows').append(li);
    }
    if (!rows.length) el('rows').textContent = 'No activity on this page.';
}

el('toggle').onclick = () => {
    registering = !registering;
    const form = el('login');
    el('profile').hidden = form.elements.displayName.disabled = !registering;
    form.elements.displayName.required = registering;
    form.elements.password.autocomplete = registering ? 'new-password' : 'current-password';
    form.querySelector('h2').textContent = form.querySelector('button').textContent =
        registering ? 'Create account' : 'Sign in';
    el('toggle').textContent = registering ? 'Back to sign in' : 'Create an account';
};
el('login').onsubmit = event => {
    event.preventDefault();
    run(async () => {
        const body = Object.fromEntries(new FormData(el('login')));
        token = (await api(registering ? 'register' : 'login', body)).token;
        el('login').reset();
        el('logout').hidden = false;
        const account = await api('account');
        el('auth').hidden = true;
        if (account.role === 'ADMIN') {
            el('admin').hidden = false;
            return;
        }
        el('member').hidden = false;
        el('identity').textContent = account.username;
        el('customer').textContent = 'Customer ID · ' + account.customer_id;
        await refresh();
    });
};

for (const [id, path] of [['redeem', 'redemptions'], ['purchase', 'admin/transactions']]) {
    const form = el(id);
    form.onsubmit = event => {
        event.preventDefault();
        run(async () => {
            const body = Object.fromEntries(new FormData(form));
            if (id === 'redeem') body.points = Number(body.points);
            const fingerprint = JSON.stringify(body);
            if (pending?.fingerprint !== fingerprint) pending = {fingerprint, key: crypto.randomUUID()};
            const result = await api(path, body, pending.key);
            pending = undefined;
            form.reset();
            if (id === 'purchase') return 'Purchase accepted · ' + result.id;
            page = 0;
            try { await refresh(); }
            catch { return 'Redemption succeeded. Refresh or sign in again for your balance.'; }
            return 'Redeemed ' + body.points + ' points.';
        });
    };
}
el('logout').onclick = logout;
el('refresh').onclick = () => run(refresh);
el('prev').onclick = () => run(() => { page--; return refresh(); });
el('next').onclick = () => run(() => { page++; return refresh(); });
el('sort').onchange = el('history').onchange = () => run(() => { page = 0; return refresh(); });
