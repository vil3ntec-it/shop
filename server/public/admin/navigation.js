'use strict';

const NAV_GROUPS = [
  ['فروش و مشتری', ['sale', 'orders', 'storefront', 'delivery', 'debtors', 'promos', 'sales', 'receipts', 'chat']],
  ['کالا و خرید', ['products', 'stock', 'purchasing']],
  ['پول و گزارش', ['expenses', 'reports']],
  ['حساب من', ['admin', 'team', 'devices', 'subscription', 'support', 'whats_new', 'app']],
];
const NAV_STATE = { available: 'نمایش داده می‌شود', disabled: 'موقتاً غیرفعال', hidden: 'پنهان برای همه' };

async function loadNavigation() {
  const box = $('navigation-groups');
  const status = $('navigation-status');
  box.replaceChildren();
  status.textContent = 'در حال دریافت وضعیت بخش‌ها…';
  try {
    const { sections, canEdit } = await call('GET', '/admin/flags/navigation');
    const byId = new Map(sections.map((section) => [section.key.split('.').at(-1), section]));
    status.textContent = canEdit ? '' : 'تغییر نمایش بخش‌ها در اختیار مدیر ارشد است.';
    for (const [title, ids] of NAV_GROUPS) {
      const group = el('section', 'nav-preview-group');
      group.appendChild(el('h3', null, title));
      const card = el('div', 'nav-preview-card');
      for (const id of ids) {
        const section = byId.get(id);
        if (section) card.appendChild(navigationRow(section, canEdit, status));
      }
      group.appendChild(card);
      box.appendChild(group);
    }
  } catch (err) {
    msg(status, err.message, 'bad');
  }
}

function navigationRow(section, canEdit, status) {
  const row = el('div', 'nav-preview-row');
  const label = el('div', 'nav-preview-label');
  label.appendChild(el('strong', null, section.label));
  const state = el('span', 'muted');
  label.appendChild(state);
  row.appendChild(label);

  const button = el('button', 'btn btn-sm btn-ghost');
  button.type = 'button';
  button.disabled = !canEdit;
  const render = () => {
    const hidden = section.state === 'hidden';
    state.textContent = NAV_STATE[section.state];
    button.textContent = hidden ? 'نمایش' : 'پنهان کن';
    button.setAttribute('aria-label', `${button.textContent} «${section.label}»`);
    row.classList.toggle('nav-preview-hidden', hidden);
  };

  button.onclick = async () => {
    const hidden = section.state === 'hidden';
    const reason = `${hidden ? 'نمایش دوباره' : 'پنهان‌کردن'} «${section.label}» از پنل نمایش بخش‌ها`;
    button.disabled = true;
    try {
      const body = { scope: 'all', key: section.key, reason };
      if (hidden) {
        const restored = await call('DELETE', '/admin/flags', { ...body, restoreNavigation: true });
        section.state = restored.state || 'available';
      } else {
        await call('PUT', '/admin/flags', { ...body, value: 'hidden' });
        section.state = 'hidden';
      }
      render();
      msg(status, `وضعیت «${section.label}» ذخیره شد.`, 'ok');
    } catch (err) {
      msg(status, err.message, 'bad');
    } finally {
      button.disabled = false;
    }
  };
  render();
  if (canEdit) row.appendChild(button);
  return row;
}
