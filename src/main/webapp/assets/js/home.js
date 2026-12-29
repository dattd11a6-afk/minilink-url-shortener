const CTX = document.body.dataset.ctx || '';

function esc(str) {
  return String(str ?? '').replace(/[&<>"']/g, s => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[s]));
}

function showToast(msg, type = 'success') {
  const bg = type === 'danger' ? 'text-bg-danger' : 'text-bg-dark';
  const el = document.createElement('div');
  el.className = `toast align-items-center ${bg} border-0 show`;
  el.setAttribute('role', 'status');
  el.innerHTML = `<div class="d-flex"><div class="toast-body">${esc(msg)}</div>
    <button type="button" class="btn-close btn-close-white me-2 m-auto" aria-label="Đóng"></button></div>`;
  el.querySelector('button').onclick = () => el.remove();
  document.getElementById('toastWrap').appendChild(el);
  setTimeout(() => el.remove(), 3200);
}

async function copyText(text, label = 'Đã sao chép liên kết!') {
  try {
    await navigator.clipboard.writeText(text);
    showToast(label);
  } catch {
    showToast('Không thể sao chép tự động', 'danger');
  }
}

function shortUrlFor(code) {
  return `${window.location.origin}${CTX}/s/${code}`;
}

async function loadRecent() {
  const tbody = document.getElementById('recentBody');
  if (!tbody) return;

  try {
    const res = await fetch(`${CTX}/api/analytics/urls?page=1&size=5`);
    if (!res.ok) throw new Error();
    const data = await res.json();
    const rows = Array.isArray(data) ? data : (data.items || []);

    if (!rows.length) {
      tbody.innerHTML = `<tr><td colspan="4" class="ml-empty">Chưa có liên kết nào. Hãy tạo liên kết đầu tiên phía trên!</td></tr>`;
      return;
    }

    tbody.innerHTML = rows.map(u => {
      const sUrl = shortUrlFor(u.shortCode);
      return `
        <tr data-code="${esc(u.shortCode)}">
          <td><a class="ml-short-link" href="${esc(sUrl)}" target="_blank" rel="noopener">/s/${esc(u.shortCode)}</a></td>
          <td><div class="ml-truncate small text-secondary" title="${esc(u.originalUrl)}">${esc(u.originalUrl)}</div></td>
          <td class="text-end fw-semibold">${u.totalClicks}</td>
          <td class="text-end">
            <button type="button" class="ml-btn-action ml-btn-copy" data-copy="${esc(sUrl)}">Sao chép</button>
          </td>
        </tr>`;
    }).join('');
  } catch {
    tbody.innerHTML = `<tr><td colspan="4" class="ml-empty text-danger">Không tải được danh sách liên kết.</td></tr>`;
  }
}

const recentBody = document.getElementById('recentBody');
if (recentBody) {
  recentBody.addEventListener('click', (e) => {
    const copyBtn = e.target.closest('button[data-copy]');
    if (copyBtn) {
      e.stopPropagation();
      copyText(copyBtn.dataset.copy);
      return;
    }
    if (e.target.closest('a')) return;
    const row = e.target.closest('tr[data-code]');
    if (row) window.location.href = `${CTX}/dashboard?detail=${encodeURIComponent(row.dataset.code)}`;
  });
}

const shortenForm = document.getElementById('shortenForm');
if (shortenForm) {
  shortenForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = document.getElementById('submitBtn');
    const spinner = btn.querySelector('.spinner-border');
    const label = btn.querySelector('.btn-label');

    const payload = {
      originalUrl: document.getElementById('originalUrl').value.trim(),
      customAlias: document.getElementById('customAlias').value.trim() || null,
      title: document.getElementById('title').value.trim() || null,
      redirectType: parseInt(document.getElementById('redirectType').value, 10),
      expiresAt: document.getElementById('expiresAt').value || null
    };

    if (!payload.originalUrl) {
      showToast('Vui lòng nhập đường dẫn gốc', 'danger');
      return;
    }

    btn.disabled = true;
    spinner.classList.remove('d-none');
    label.textContent = 'Đang tạo...';

    try {
      const res = await fetch(`${CTX}/api/urls`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      const data = await res.json();
      if (!res.ok) {
        showToast(data.error || 'Tạo liên kết thất bại', 'danger');
        return;
      }

      const box = document.getElementById('resultBox');
      const link = document.getElementById('resultLink');
      link.href = data.shortUrl;
      link.textContent = data.shortUrl;
      document.getElementById('openResultBtn').href = data.shortUrl;
      document.getElementById('resultMeta').textContent = `Gốc: ${data.originalUrl} · HTTP ${data.redirectType}`;
      document.getElementById('copyResultBtn').onclick = () => copyText(data.shortUrl);
      box.classList.remove('d-none');

      shortenForm.reset();
      showToast('Tạo liên kết thành công!');
      loadRecent();
    } catch {
      showToast('Lỗi kết nối tới máy chủ', 'danger');
    } finally {
      btn.disabled = false;
      spinner.classList.add('d-none');
      label.textContent = 'Rút gọn ngay';
    }
  });
}

loadRecent();