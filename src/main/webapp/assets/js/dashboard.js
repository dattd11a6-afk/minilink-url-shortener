const CTX = document.body.dataset.ctx || '';
const AUTO_REFRESH_MS = 10000;
const TOP_COLORS = ['#4f46e5', '#0ea5e9', '#10b981', '#f59e0b', '#ec4899'];

let dailyChart, topChart, detailChart, hourlyChart, searchTimer;
let currentPage = 1;
let pageSize = 10;
let totalPages = 1;
let totalItems = 0;
let statusFilter = 'all';
let currentSort = 'newest';
let currentRange = '7d';
let customStart = '';
let customEnd = '';
let currentRows = [];
let selectedCodes = new Set();
let activeDetail = { code: '', shortUrl: '', originalUrl: '' };
let pendingConfirmAction = null;

const detailModal = new bootstrap.Modal(document.getElementById('detailModal'));
const editModal = new bootstrap.Modal(document.getElementById('editModal'));
const confirmModal = new bootstrap.Modal(document.getElementById('confirmModal'));
const qrModal = new bootstrap.Modal(document.getElementById('qrModal'));
const tagsModal = new bootstrap.Modal(document.getElementById('tagsModal'));

document.querySelectorAll('[data-bs-toggle="tooltip"]').forEach(el => new bootstrap.Tooltip(el));

// ===== Tiện ích chung =====
function esc(str) {
  return String(str ?? '').replace(/[&<>"']/g, s => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[s]));
}

function formatDateVN(raw) {
  if (!raw) return '';
  const datePart = String(raw).slice(0, 10);
  const p = datePart.split('-');
  return p.length === 3 ? `${p[2]}/${p[1]}/${p[0]}` : datePart;
}

function formatDayMonth(raw) {
  const vn = formatDateVN(raw);
  return vn.length === 10 ? vn.slice(0, 5) : vn;
}

function markUpdated() {
  const badge = document.getElementById('lastUpdatedBadge');
  if (badge) badge.textContent = `Cập nhật lúc ${new Date().toLocaleTimeString('vi-VN', { hour12: false })}`;
}

function showToast(msg, type = 'success') {
  const bg = type === 'danger' ? 'text-bg-danger' : 'text-bg-dark';
  const el = document.createElement('div');
  el.className = `toast align-items-center ${bg} border-0 show`;
  el.innerHTML = `<div class="d-flex"><div class="toast-body">${esc(msg)}</div>
    <button type="button" class="btn-close btn-close-white me-2 m-auto" aria-label="Đóng"></button></div>`;
  el.querySelector('button').onclick = () => el.remove();
  document.getElementById('toastWrap').appendChild(el);
  setTimeout(() => el.remove(), 3000);
}

// ===== Admin Token (tự gửi X-Admin-Token khi đã lưu) =====
function getAdminToken() {
  return localStorage.getItem('ml_admin_token') || '';
}

function updateTokenBtnUI() {
  const btn = document.getElementById('adminTokenBtn');
  if (!btn) return;
  btn.textContent = getAdminToken() ? 'Token ✓' : 'Token';
}

function authFetch(url, options = {}) {
  const token = getAdminToken();
  const headers = Object.assign({}, options.headers || {});
  if (token) headers['X-Admin-Token'] = token;
  return fetch(url, Object.assign({}, options, { headers }));
}
const EYE_OPEN_SVG = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/></svg>`;
const EYE_OFF_SVG = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.88 9.88a3 3 0 1 0 4.24 4.24"/><path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68"/><path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61"/><line x1="2" x2="22" y1="2" y2="22"/></svg>`;

const adminTokenModal = new bootstrap.Modal(document.getElementById('adminTokenModal'));
const adminTokenInput = document.getElementById('adminTokenInput');
const toggleTokenVisBtn = document.getElementById('toggleTokenVisBtn');

let authPromptShown = false;

function resetTokenInputMask() {
  adminTokenInput.type = 'password';
  if (toggleTokenVisBtn) toggleTokenVisBtn.innerHTML = EYE_OPEN_SVG;
}

toggleTokenVisBtn?.addEventListener('click', () => {
    const isHidden = adminTokenInput.type === 'password';
    adminTokenInput.type = isHidden ? 'text':'password';
    toggleTokenVisBtn.innerHTML = isHidden ? EYE_OFF_SVG:EYE_OPEN_SVG;
});
function promptAdminTokenOnce() {
  if (authPromptShown) return;
  authPromptShown = true;
  adminTokenInput.value = getAdminToken();
  resetTokenInputMask();
  adminTokenModal.show();
}

document.getElementById('adminTokenBtn')?.addEventListener('click', () => {
  adminTokenInput.value = getAdminToken();
  resetTokenInputMask();
  adminTokenModal.show();
});

document.getElementById('copyTokenBtn')?.addEventListener('click', () => {
  const val = adminTokenInput.value.trim();
  if (!val) {
    showToast('Chưa có token để sao chép', 'danger');
    return;
  }
  copyText(val, 'Đã sao chép Admin Token!');
});

document.getElementById('adminTokenForm')?.addEventListener('submit', (e) => {
  e.preventDefault();
  const val = adminTokenInput.value.trim();
  if (val) {
    localStorage.setItem('ml_admin_token', val);
    showToast('Đã lưu Admin Token');
  } else {
    localStorage.removeItem('ml_admin_token');
    showToast('Đã xóa Admin Token');
  }
  updateTokenBtnUI();
  resetTokenInputMask();
  adminTokenModal.hide();
  authPromptShown = false;
  syncAll();
});

document.getElementById('clearTokenBtn')?.addEventListener('click', () => {
  adminTokenInput.value = '';
  localStorage.removeItem('ml_admin_token');
  updateTokenBtnUI();
  resetTokenInputMask();
  adminTokenModal.hide();
  showToast('Đã xóa Admin Token');
  syncAll();
});

function openConfirm(title, body, btnLabel, onOk) {
  document.getElementById('confirmTitle').textContent = title;
  document.getElementById('confirmBody').textContent = body;
  document.getElementById('confirmOkBtn').textContent = btnLabel;
  pendingConfirmAction = onOk;
  confirmModal.show();
}

document.getElementById('confirmOkBtn').addEventListener('click', async () => {
  if (!pendingConfirmAction) return;
  const fn = pendingConfirmAction;
  const btn = document.getElementById('confirmOkBtn');
  btn.disabled = true;
  try {
    await fn();
    confirmModal.hide();
  } finally {
    btn.disabled = false;
    pendingConfirmAction = null;
  }
});

function shortUrlFor(code) {
  return `${window.location.origin}${CTX}/s/${code}`;
}

async function copyText(text, msg = 'Đã sao chép liên kết!') {
  try {
    await navigator.clipboard.writeText(text);
    showToast(msg);
  } catch {
    showToast('Không thể sao chép', 'danger');
  }
}

// ===== Tải số liệu Hiệu năng & Bộ đếm =====
async function loadCacheStats() {
  try {
    const res = await authFetch(`${CTX}/api/analytics/cache`);
    if (!res.ok) throw new Error();
    const c = await res.json();
    document.getElementById('cacheRateText').textContent = `${c.hitRate}%`;
    document.getElementById('cacheHitText').textContent = c.hits;
    document.getElementById('cacheMissText').textContent = c.misses;
    document.getElementById('queuePendingText').textContent = c.pendingQueue ?? 0;
    document.getElementById('activeThreadsText').textContent = c.activeThreads ?? 0;
    document.getElementById('cacheRejectedText').textContent = c.rejectedClicks;
    document.getElementById('cacheProgress').style.width = `${Math.min(c.hitRate, 100)}%`;
  } catch {
    document.getElementById('cacheRateText').textContent = '-';
  }
}

async function loadCounts() {
  try {
    const res = await authFetch(`${CTX}/api/analytics/counts`);
    if (!res.ok) throw new Error();
    const c = await res.json();
    document.getElementById('cntAll').textContent = `(${c.all})`;
    document.getElementById('cntActive').textContent = `(${c.active})`;
    document.getElementById('cntInactive').textContent = `(${c.inactive})`;
    document.getElementById('cntExpired').textContent = `(${c.expired})`;
    document.getElementById('cntTrash').textContent = `(${c.trash})`;
  } catch {}
}

// ===== Tải KPI & 2 biểu đồ chính =====
async function loadOverview() {
  try {
    const qs = new URLSearchParams({ range: currentRange });
    if (currentRange === 'custom' && customStart && customEnd) {
      qs.set('start', customStart);
      qs.set('end', customEnd);
    }
    const res = await authFetch(`${CTX}/api/analytics/overview?${qs}`);
    if (res.status === 401) {
      showToast('Thiếu hoặc sai ADMIN_TOKEN - bấm nút Token để nhập', 'danger');
      promptAdminTokenOnce();
      return;
    }
    if (!res.ok) throw new Error();
    const d = await res.json();

    document.getElementById('kpiTotalUrls').textContent = d.totalUrls;
    document.getElementById('kpiActiveUrls').textContent = d.activeUrls;
    document.getElementById('kpiDisabledUrls').textContent = d.disabledUrls;
    document.getElementById('kpiExpiredUrls').textContent = d.expiredUrls;
    document.getElementById('kpiRangeClicks').textContent = d.clicksInRange;
    document.getElementById('kpiToday').textContent = d.clicksToday;
    document.getElementById('rangeLabel').textContent =
      `Khoảng thời gian: ${formatDateVN(d.startDate)} – ${formatDateVN(d.endDate)}`;

    // Lấp đầy các ngày giữa startDate và endDate để biểu đồ luôn liên tục
    const countMap = new Map((d.dailyClicks || []).map(x => [x.date, x.clicks]));
    const dKeys = [], dLabels = [], dVals = [];
    const cur = new Date(`${d.startDate}T00:00:00`);
    const end = new Date(`${d.endDate}T00:00:00`);
    let guard = 0;
    while (cur <= end && guard++ < 366) {
      const y = cur.getFullYear();
      const m = String(cur.getMonth() + 1).padStart(2, '0');
      const day = String(cur.getDate()).padStart(2, '0');
      dKeys.push(`${y}-${m}-${day}`);
      dLabels.push(`${day}/${m}`);
      dVals.push(countMap.get(`${y}-${m}-${day}`) || 0);
      cur.setDate(cur.getDate() + 1);
    }

    // Biểu đồ đường: Xu hướng lượt click
    if (dailyChart) dailyChart.destroy();
    dailyChart = new Chart(document.getElementById('dailyChart'), {
      type: 'line',
      data: {
        labels: dLabels,
        datasets: [{
          label: 'Lượt click',
          data: dVals,
          borderColor: '#4f46e5',
          backgroundColor: 'rgba(79,70,229,0.08)',
          fill: true,
          tension: 0,
          pointRadius: dKeys.length > 35 ? 1 : 3
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: false,
        plugins: {
          legend: {
            display: true,
            position: 'right',
            labels: { boxWidth: 12, usePointStyle: true }
          },
          tooltip: {
            callbacks: {
              title: items => formatDateVN(dKeys[items[0].dataIndex]),
              label: item => `${item.parsed.y} lượt click`
            }
          }
        },
        scales: {
          x: {
            ticks: {
              autoSkip: true,
              maxTicksLimit: dKeys.length > 30 ? 7 : 10,
              maxRotation: 0,
              minRotation: 0
            },
            grid: { display: false }
          },
          y: {
            beginAtZero: true,
            ticks: { precision: 0 },
            title: { display: true, text: 'Lượt click', font: { size: 11 } }
          }
        }
      }
    });

    // Biểu đồ cột: Top 5 URL nổi bật
    const topItems = d.topUrls || [];
    const topLabels = topItems.map(x => `/s/${x.shortCode}`);
    const topColors = topItems.map((_, i) => TOP_COLORS[i % TOP_COLORS.length]);

    if (topChart) topChart.destroy();
    topChart = new Chart(document.getElementById('topChart'), {
      type: 'bar',
      data: {
        labels: topLabels,
        datasets: [{
          label: 'Lượt click',
          data: topItems.map(x => x.clicks),
          backgroundColor: topColors,
          borderRadius: 6,
          maxBarThickness: 44
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: false,
        onClick: (_, elements) => {
          if (elements.length > 0) openDetail(topItems[elements[0].index].shortCode);
        },
        plugins: {
          legend: {
            display: true,
            position: 'right',
            labels: {
              boxWidth: 12,
              generateLabels: (chart) => {
                const ds = chart.data.datasets[0];
                return chart.data.labels.map((label, i) => {
                  const meta = chart.getDatasetMeta(0);
                  const hidden = Boolean(meta.data[i]?.hidden);
                  return {
                    text: label.length > 14 ? label.slice(0, 12) + '…' : label,
                    fillStyle: ds.backgroundColor[i],
                    strokeStyle: ds.backgroundColor[i],
                    hidden,
                    index: i
                  };
                });
              }
            },
            onClick: (_, legendItem, legend) => {
              const chart = legend.chart;
              chart.toggleDataVisibility(legendItem.index);
              chart.update();
            }
          },
          tooltip: {
            callbacks: {
              title: items => topLabels[items[0].dataIndex] || '',
              afterLabel: item => topItems[item.dataIndex]?.originalUrl || ''
            }
          }
        },
        scales: {
          x: {
            ticks: {
              maxRotation: 0,
              minRotation: 0,
              callback: function (value) {
                const label = this.getLabelForValue(value);
                return label.length > 10 ? label.slice(0, 8) + '…' : label;
              }
            },
            grid: { display: false }
          },
          y: {
            beginAtZero: true,
            ticks: { precision: 0 },
            title: { display: true, text: 'Lượt click', font: { size: 11 } }
          }
        }
      }
    });
  } catch {
    showToast('Không tải được thống kê tổng quan', 'danger');
  }
}

// ===== Danh sách & Phân trang =====
async function loadUrls(page = 1) {
  currentPage = Math.max(page, 1);
  const query = document.getElementById('searchInput').value.trim();
  const tbody = document.getElementById('urlsBody');

  try {
    const qs = new URLSearchParams({
      page: currentPage,
      size: pageSize,
      status: statusFilter,
      sort: currentSort,
      q: query
    });
    const res = await authFetch(`${CTX}/api/analytics/urls?${qs}`);
    if (res.status === 401) {
      tbody.innerHTML = `<tr><td colspan="8" class="ml-empty text-danger">Thiếu hoặc sai ADMIN_TOKEN. Bấm nút <strong>Token</strong> trên thanh menu để nhập.</td></tr>`;
      promptAdminTokenOnce();
      return;
    }
    if (!res.ok) throw new Error();
    const data = await res.json();
    currentRows = data.items || [];
    currentPage = data.page;
    totalPages = data.totalPages;
    totalItems = data.totalItems;

    renderUrls();
    updatePagination();
    updateBulkBar();
  } catch {
    tbody.innerHTML = `<tr><td colspan="8" class="ml-empty text-danger">Lỗi tải danh sách liên kết.</td></tr>`;
  }
}

function renderUrls() {
  const tbody = document.getElementById('urlsBody');
  if (!currentRows.length) {
    tbody.innerHTML = `<tr><td colspan="8" class="ml-empty">${statusFilter === 'trash' ? 'Thùng rác đang trống.' : 'Không có liên kết phù hợp.'}</td></tr>`;
    document.getElementById('selectAllCheckbox').checked = false;
    return;
  }

  const inTrash = statusFilter === 'trash';
  tbody.innerHTML = currentRows.map(u => {
    const sUrl = shortUrlFor(u.shortCode);
    const expired = u.expiresAt && new Date(u.expiresAt) <= new Date();
    const checked = selectedCodes.has(u.shortCode) ? 'checked' : '';

    const badge = inTrash
      ? `<span class="badge text-bg-danger">Đã xóa</span>`
      : !u.active
        ? `<span class="badge text-bg-secondary">Đã tắt</span>`
        : expired
          ? `<span class="badge text-bg-warning">Đã hết hạn</span>`
          : `<span class="badge text-bg-success">Đang hoạt động</span>`;

    const actions = inTrash
      ? `<button type="button" class="ml-btn-action ml-btn-on" data-action="restore" data-code="${esc(u.shortCode)}">Khôi phục</button>
         <button type="button" class="ml-btn-action ml-btn-delete" data-action="hard_delete" data-code="${esc(u.shortCode)}">Xóa vĩnh viễn</button>`
      : `<button type="button" class="ml-btn-action ml-btn-copy" data-action="copy" data-url="${esc(sUrl)}">Sao chép</button>
         <button type="button" class="ml-btn-action ml-btn-detail" data-action="detail" data-code="${esc(u.shortCode)}">Chi tiết</button>
         <button type="button" class="ml-btn-action ml-btn-edit" data-action="edit" data-code="${esc(u.shortCode)}">Sửa</button>
         <button type="button" class="ml-btn-action ${u.active ? 'ml-btn-off' : 'ml-btn-on'}" data-action="toggle" data-code="${esc(u.shortCode)}">${u.active ? 'Tắt' : 'Bật'}</button>
         <button type="button" class="ml-btn-action ml-btn-delete" data-action="trash" data-code="${esc(u.shortCode)}">Xóa</button>`;

    return `
      <tr data-code="${esc(u.shortCode)}">
        <td><input type="checkbox" class="form-check-input row-check" data-code="${esc(u.shortCode)}" ${checked} aria-label="Chọn ${esc(u.shortCode)}"></td>
        <td><a class="ml-short-link" href="${esc(sUrl)}" target="_blank" rel="noopener">/s/${esc(u.shortCode)}</a></td>
        <td><div class="ml-truncate small text-secondary" title="${esc(u.originalUrl)}">${esc(u.originalUrl)}</div></td>
        <td><span class="badge text-bg-light border">${u.redirectType}</span></td>
        <td class="text-end fw-semibold">${u.totalClicks}</td>
        <td class="small text-secondary text-nowrap">${formatDateVN(u.createdAt)}</td>
        <td>${badge}</td>
        <td class="text-end text-nowrap d-flex justify-content-end gap-1">${actions}</td>
      </tr>`;
  }).join('');

  document.getElementById('selectAllCheckbox').checked = currentRows.every(u => selectedCodes.has(u.shortCode));
}

function updateBulkBar() {
  const bar = document.getElementById('bulkBar');
  const count = selectedCodes.size;
  if (count === 0) {
    bar.classList.add('d-none');
    return;
  }
  bar.classList.remove('d-none');
  document.getElementById('selectedCount').textContent = count;

  const btns = statusFilter === 'trash'
    ? `<button type="button" class="ml-btn-action ml-btn-on" data-bulk="restore">Khôi phục</button>
       <button type="button" class="ml-btn-action ml-btn-delete" data-bulk="hard_delete">Xóa vĩnh viễn</button>
       <button type="button" class="ml-btn-action ml-btn-copy" data-bulk="csv">Xuất CSV</button>`
    : `<button type="button" class="ml-btn-action ml-btn-on" data-bulk="enable">Bật</button>
       <button type="button" class="ml-btn-action ml-btn-off" data-bulk="disable">Tắt</button>
       <button type="button" class="ml-btn-action ml-btn-delete" data-bulk="trash">Đưa vào thùng rác</button>
       <button type="button" class="ml-btn-action ml-btn-copy" data-bulk="csv">Xuất CSV</button>`;
  document.getElementById('bulkButtons').innerHTML = btns;
}

async function runBulk(action) {
  const codes = Array.from(selectedCodes);
  if (!codes.length) return;

  if (action === 'csv') {
    const selectedRows = currentRows.filter(u => selectedCodes.has(u.shortCode));
    downloadCsv(selectedRows, `minilink-selected-${new Date().toISOString().slice(0, 10)}.csv`);
    return;
  }

  const labelMap = {
    enable: 'Bật',
    disable: 'Tắt',
    trash: 'Đưa vào thùng rác',
    restore: 'Khôi phục',
    hard_delete: 'Xóa vĩnh viễn'
  };

  openConfirm(
    `${labelMap[action]} ${codes.length} liên kết?`,
    action === 'hard_delete' ? 'Dữ liệu và lịch sử click sẽ bị xóa vĩnh viễn.' : 'Thao tác sẽ áp dụng cho toàn bộ liên kết đã chọn.',
    labelMap[action],
    async () => {
      const res = await authFetch(`${CTX}/api/analytics/bulk`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action, codes })
      });
      const data = await res.json();
      if (!res.ok) {
        showToast(data.error || 'Thao tác hàng loạt thất bại', 'danger');
        return;
      }
      selectedCodes.clear();
      showToast(`Đã xử lý ${data.affected}/${data.requested} liên kết`);
      syncAll();
    }
  );
}

function updatePagination() {
  const start = totalItems === 0 ? 0 : (currentPage - 1) * pageSize + 1;
  const end = Math.min(currentPage * pageSize, totalItems);
  document.getElementById('pageInfo').textContent = `Hiển thị ${start}–${end} / ${totalItems} liên kết`;

  const wrap = document.getElementById('paginationControls');
  const pages = [];
  const winStart = Math.max(1, currentPage - 2);
  const winEnd = Math.min(totalPages, currentPage + 2);

  pages.push(`<button type="button" class="ml-page-btn" data-page="${currentPage - 1}" ${currentPage <= 1 ? 'disabled' : ''}>«</button>`);
  for (let p = winStart; p <= winEnd; p++) {
    pages.push(`<button type="button" class="ml-page-btn ${p === currentPage ? 'active' : ''}" data-page="${p}">${p}</button>`);
  }
  pages.push(`<button type="button" class="ml-page-btn" data-page="${currentPage + 1}" ${currentPage >= totalPages ? 'disabled' : ''}>»</button>`);
  wrap.innerHTML = pages.join('');
}

function filterUrls(status) {
  statusFilter = status;
  selectedCodes.clear();
  document.querySelectorAll('[data-filter]').forEach(el => {
    const isMatch = el.dataset.filter === status;
    el.classList.toggle('active-filter', el.classList.contains('ml-card') && isMatch);
    el.classList.toggle('active', el.classList.contains('ml-chip') && isMatch);
  });
  loadUrls(1);
  document.getElementById('urlsSection').scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function syncAll() {
  loadOverview();
  loadCacheStats();
  loadCounts();
  loadUrls(currentPage);
  markUpdated();
}

// ===== Modal Sửa liên kết & Gán thẻ =====
async function openEdit(code) {
  const row = currentRows.find(u => u.shortCode === code);
  if (!row) return;
  document.getElementById('editCurrentCode').value = row.shortCode;
  document.getElementById('editNewCode').value = row.shortCode;
  document.getElementById('editOriginalUrl').value = row.originalUrl;
  document.getElementById('editTitle').value = row.title || '';
  document.getElementById('editRedirectType').value = String(row.redirectType || 302);
  document.getElementById('editExpiresAt').value = row.expiresAt ? String(row.expiresAt).slice(0, 16) : '';
  editModal.show();

  await loadTags();
  let assigned = [];
  try {
    const res = await authFetch(`${CTX}/api/tags?code=${encodeURIComponent(code)}`);
    if (res.ok) assigned = await res.json();
  } catch {}
  const set = new Set(assigned);
  const box = document.getElementById('editTagsList');
  box.innerHTML = allTags.length
    ? allTags.map(t => `
        <label class="form-check form-check-inline border rounded-pill px-3 py-1 m-0 small" style="cursor:pointer;">
          <input class="form-check-input edit-tag-cb me-1" type="checkbox" value="${t.id}" ${set.has(t.id) ? 'checked' : ''}>
          <span>${esc(t.name)}</span>
        </label>`).join('')
    : `<span class="small text-muted">Chưa có thẻ. Bấm "Quản lý thẻ" để tạo mới.</span>`;
}

document.getElementById('editForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const btn = document.getElementById('saveEditBtn');
  btn.disabled = true;

  const payload = {
    currentCode: document.getElementById('editCurrentCode').value,
    newCode: document.getElementById('editNewCode').value.trim(),
    originalUrl: document.getElementById('editOriginalUrl').value.trim(),
    title: document.getElementById('editTitle').value.trim() || null,
    redirectType: parseInt(document.getElementById('editRedirectType').value, 10),
    expiresAt: document.getElementById('editExpiresAt').value || null
  };
  const tagIds = Array.from(document.querySelectorAll('.edit-tag-cb:checked')).map(cb => Number(cb.value));

  try {
    const res = await authFetch(`${CTX}/api/analytics/url`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();
    if (!res.ok) {
      showToast(data.error || 'Cập nhật thất bại', 'danger');
      return;
    }

    // Lưu gán thẻ ngay sau khi đổi alias thành công
    await authFetch(`${CTX}/api/tags/assign`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code: data.shortCode, tagIds })
    });

    editModal.hide();
    showToast(`Đã cập nhật /s/${data.shortCode}`);
    syncAll();
  } catch {
    showToast('Lỗi kết nối tới máy chủ', 'danger');
  } finally {
    btn.disabled = false;
  }
});

// ===== Render Referer + % Thiết bị, Hệ điều hành, Trình duyệt =====
function renderLabelList(elId, items, emptyText) {
  const el = document.getElementById(elId);
  if (!el) return;
  el.innerHTML = (items && items.length)
    ? items.map(r => {
        const label = r.label === 'Direct' ? 'Truy cập trực tiếp' : r.label;
        return `<li class="list-group-item d-flex justify-content-between px-0">
          <span class="text-truncate me-2" title="${esc(label)}">${esc(label)}</span><span class="fw-semibold">${r.count}</span></li>`;
      }).join('')
    : `<li class="list-group-item px-0 text-muted">${emptyText}</li>`;
}

function renderDeviceCards(elId, items) {
  const el = document.getElementById(elId);
  if (!el) return;
  const total = (items || []).reduce((sum, x) => sum + (x.count || 0), 0);
  if (!total) {
    el.innerHTML = `<div class="col-12 small text-muted text-start">Chưa có dữ liệu thiết bị</div>`;
    return;
  }
  el.innerHTML = items.map(x => {
    const pct = Math.round((x.count / total) * 100);
    return `
      <div class="col-4">
        <div class="border rounded-3 p-2 h-100">
          <div class="fw-bold fs-5 text-primary">${pct}%</div>
          <div class="small fw-medium">${esc(x.label)}</div>
          <div class="small text-muted">${x.count} click</div>
        </div>
      </div>`;
  }).join('');
}

function renderPercentBars(elId, items, emptyText) {
  const el = document.getElementById(elId);
  if (!el) return;
  const total = (items || []).reduce((sum, x) => sum + (x.count || 0), 0);
  if (!total) {
    el.innerHTML = `<div class="text-muted">${emptyText}</div>`;
    return;
  }
  el.innerHTML = items.map(x => {
    const pct = Math.round((x.count / total) * 100);
    return `
      <div>
        <div class="d-flex justify-content-between mb-1">
          <span class="text-truncate me-2">${esc(x.label)}</span>
          <span class="fw-semibold text-nowrap">${pct}% (${x.count})</span>
        </div>
        <div class="progress" style="height: 7px;">
          <div class="progress-bar" style="width:${pct}%; background-color:#4f46e5;"></div>
        </div>
      </div>`;
  }).join('');
}

// ===== Modal Chi tiết Thống kê (M5) =====
async function openDetail(code) {
  try {
    const res = await authFetch(`${CTX}/api/analytics/url?code=${encodeURIComponent(code)}`);
    if (!res.ok) throw new Error();
    const d = await res.json();

    activeDetail = { code: d.shortCode, shortUrl: shortUrlFor(d.shortCode), originalUrl: d.originalUrl };

    document.getElementById('detailTitle').textContent = `/s/${d.shortCode}`;
    const origEl = document.getElementById('detailOrig');
    origEl.textContent = d.originalUrl;
    origEl.title = d.originalUrl;

    document.getElementById('dTotal').textContent = d.totalClicks;
    document.getElementById('dUnique').textContent = d.uniqueClicks;
    document.getElementById('d24h').textContent = d.clicks24h;
    document.getElementById('d7d').textContent = d.clicks7d;
    document.getElementById('d30d').textContent = d.clicks30d;

    renderLabelList('dReferers', d.topReferers, 'Chưa có lượt truy cập');
    renderDeviceCards('dDevicesBars', d.devices);
    renderPercentBars('dOsBars', d.operatingSystems, 'Chưa có dữ liệu hệ điều hành');
    renderPercentBars('dBrowserBars', d.browsers, 'Chưa có dữ liệu trình duyệt');

    const daily = d.dailyClicks || [];
    const wrap = document.getElementById('detailChartWrap');
    const empty = document.getElementById('detailChartEmpty');
    if (detailChart) detailChart.destroy();
    if (!daily.length) {
      wrap.classList.add('d-none');
      empty.classList.remove('d-none');
    } else {
      wrap.classList.remove('d-none');
      empty.classList.add('d-none');
      detailChart = new Chart(document.getElementById('detailChart'), {
        type: 'bar',
        data: {
          labels: daily.map(x => formatDayMonth(x.date)),
          datasets: [{
            label: 'Lượt click',
            data: daily.map(x => x.clicks),
            backgroundColor: '#4f46e5',
            borderRadius: 6,
            maxBarThickness: 48
          }]
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          animation: false,
          plugins: {
            legend: { display: false },
            tooltip: {
              callbacks: {
                title: items => formatDateVN(daily[items[0].dataIndex].date),
                label: item => `${item.parsed.y} lượt click`
              }
            }
          },
          scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }
        }
      });
    }

    const hourly = d.hourlyClicks || [];
    const hWrap = document.getElementById('hourlyChartWrap');
    const hEmpty = document.getElementById('hourlyChartEmpty');
    if (hourlyChart) hourlyChart.destroy();
    if (hWrap && hEmpty) {
      if (!hourly.length) {
        hWrap.classList.add('d-none');
        hEmpty.classList.remove('d-none');
      } else {
        hWrap.classList.remove('d-none');
        hEmpty.classList.add('d-none');
        const hMap = new Map(hourly.map(x => [x.hour, x.clicks]));
        const hLabels = [], hVals = [];
        for (let h = 0; h < 24; h++) {
          hLabels.push(`${String(h).padStart(2, '0')}h`);
          hVals.push(hMap.get(h) || 0);
        }
        hourlyChart = new Chart(document.getElementById('hourlyChart'), {
          type: 'bar',
          data: {
            labels: hLabels,
            datasets: [{ label: 'Lượt click', data: hVals, backgroundColor: '#6366f1', borderRadius: 4 }]
          },
          options: {
            responsive: true,
            maintainAspectRatio: false,
            animation: false,
            plugins: { legend: { display: false } },
            scales: {
              x: { ticks: { maxRotation: 0, minRotation: 0, maxTicksLimit: 8 } },
              y: { beginAtZero: true, ticks: { precision: 0 } }
            }
          }
        });
      }
    }

    detailModal.show();
  } catch {
    showToast('Không tải được chi tiết thống kê', 'danger');
  }
}

// ===== Xuất CSV =====
function downloadCsv(rows, filename) {
  if (!rows.length) {
    showToast('Không có dữ liệu để xuất CSV', 'danger');
    return;
  }
  const csvCell = v => `"${String(v ?? '').replace(/"/g, '""')}"`;
  const header = ['short_code', 'short_url', 'original_url', 'title', 'redirect_type', 'total_clicks', 'active', 'created_at', 'expires_at'];
  const lines = [header.join(',')];
  rows.forEach(u => {
    lines.push([
      u.shortCode, shortUrlFor(u.shortCode), u.originalUrl, u.title || '',
      u.redirectType, u.totalClicks, u.active, formatDateVN(u.createdAt), formatDateVN(u.expiresAt)
    ].map(csvCell).join(','));
  });
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  a.click();
  URL.revokeObjectURL(a.href);
  showToast(`Đã xuất ${rows.length} dòng ra CSV!`);
}

async function exportCsv() {
  try {
    const query = document.getElementById('searchInput').value.trim();
    const qs = new URLSearchParams({ page: 1, size: 500, status: statusFilter, sort: currentSort, q: query });
    const res = await authFetch(`${CTX}/api/analytics/urls?${qs}`);
    if (!res.ok) throw new Error();
    const data = await res.json();
    downloadCsv(data.items || [], `minilink-urls-${new Date().toISOString().slice(0, 10)}.csv`);
  } catch {
    showToast('Xuất CSV thất bại', 'danger');
  }
}

// Chặn điều hướng mặc định để gửi kèm X-Admin-Token khi tải CSV lịch sử click
document.getElementById('exportClicksCsvLink')?.addEventListener('click', async (e) => {
  e.preventDefault();
  if (!activeDetail.code) return;
  try {
    const res = await authFetch(`${CTX}/api/analytics/url-clicks?code=${encodeURIComponent(activeDetail.code)}`);
    if (!res.ok) throw new Error();
    const blob = await res.blob();
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `minilink-clicks-${activeDetail.code}.csv`;
    a.click();
    URL.revokeObjectURL(a.href);
    showToast('Đã xuất lịch sử click!');
  } catch {
    showToast('Xuất CSV lịch sử click thất bại', 'danger');
  }
});

// ===== M6: QR Code & Quản lý Thẻ =====
let activeQrCode = '';
let allTags = [];

function updateQrLinks() {
  if (!activeQrCode) return;
  const fg = document.getElementById('qrFgInput').value.replace('#', '');
  const bg = document.getElementById('qrBgInput').value.replace('#', '');
  const size = document.getElementById('qrSizeSelect').value;
  const base = `${CTX}/api/qr?code=${encodeURIComponent(activeQrCode)}&size=${size}&fg=${fg}&bg=${bg}`;
  document.getElementById('qrPreviewImg').src = `${base}&format=png`;
  document.getElementById('qrDownloadPng').href = `${base}&format=png&download=true`;
  document.getElementById('qrDownloadSvg').href = `${base}&format=svg&download=true`;
}

function openQrModal(code) {
  activeQrCode = code;
  document.getElementById('qrShortUrlText').textContent = shortUrlFor(code);
  updateQrLinks();
  qrModal.show();
}

async function loadTags() {
  try {
    const res = await authFetch(`${CTX}/api/tags`);
    if (!res.ok) throw new Error();
    allTags = await res.json();
    const list = document.getElementById('tagsManageList');
    if (list) {
      list.innerHTML = allTags.length
        ? allTags.map(t => `
            <li class="list-group-item d-flex justify-content-between align-items-center px-0">
              <div class="d-flex align-items-center gap-2">
                <span style="width:12px;height:12px;border-radius:999px;background:${esc(t.color)};display:inline-block;"></span>
                <span class="fw-medium">${esc(t.name)}</span>
                <span class="text-muted">(${t.urlCount} link)</span>
              </div>
              <button type="button" class="ml-btn-action ml-btn-delete" data-del-tag="${t.id}">Xóa</button>
            </li>`).join('')
        : `<li class="list-group-item px-0 text-muted text-center">Chưa có thẻ nào</li>`;
    }
  } catch {}
}

// ===== Gắn sự kiện =====
document.getElementById('copyDetailShortBtn').addEventListener('click', () => copyText(activeDetail.shortUrl, 'Đã sao chép liên kết ngắn!'));
document.getElementById('copyDetailOrigBtn').addEventListener('click', () => copyText(activeDetail.originalUrl, 'Đã sao chép URL gốc!'));
document.getElementById('qrFgInput').addEventListener('input', updateQrLinks);
document.getElementById('qrBgInput').addEventListener('input', updateQrLinks);
document.getElementById('qrSizeSelect').addEventListener('change', updateQrLinks);
document.getElementById('qrCopyUrlBtn').addEventListener('click', () => copyText(shortUrlFor(activeQrCode)));
document.getElementById('openQrFromDetailBtn').addEventListener('click', () => {
  const code = document.getElementById('detailTitle').textContent.replace('/s/', '');
  detailModal.hide();
  openQrModal(code);
});

document.getElementById('openTagsBtn').addEventListener('click', async () => {
  await loadTags();
  tagsModal.show();
});

document.getElementById('createTagForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const name = document.getElementById('newTagName').value.trim();
  const color = document.getElementById('newTagColor').value;
  if (!name) return;
  const res = await authFetch(`${CTX}/api/tags`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name, color })
  });
  const data = await res.json();
  if (!res.ok) { showToast(data.error || 'Tạo thẻ thất bại', 'danger'); return; }
  document.getElementById('newTagName').value = '';
  showToast(`Đã tạo thẻ "${name}"`);
  loadTags();
});

document.getElementById('tagsManageList').addEventListener('click', async (e) => {
  const btn = e.target.closest('button[data-del-tag]');
  if (!btn) return;
  const res = await authFetch(`${CTX}/api/tags?id=${btn.dataset.delTag}`, { method: 'DELETE' });
  if (res.ok) { showToast('Đã xóa thẻ'); loadTags(); }
  else showToast('Xóa thẻ thất bại', 'danger');
});

document.getElementById('selectAllCheckbox').addEventListener('change', (e) => {
  if (e.target.checked) currentRows.forEach(u => selectedCodes.add(u.shortCode));
  else currentRows.forEach(u => selectedCodes.delete(u.shortCode));
  renderUrls();
  updateBulkBar();
});

document.getElementById('bulkButtons').addEventListener('click', (e) => {
  const btn = e.target.closest('button[data-bulk]');
  if (btn) runBulk(btn.dataset.bulk);
});

document.getElementById('urlsBody').addEventListener('click', async (e) => {
  const cb = e.target.closest('input.row-check');
  if (cb) {
    e.stopPropagation();
    if (cb.checked) selectedCodes.add(cb.dataset.code);
    else selectedCodes.delete(cb.dataset.code);
    updateBulkBar();
    return;
  }

  const btn = e.target.closest('button[data-action]');
  if (btn) {
    e.stopPropagation();
    const action = btn.dataset.action;
    const code = btn.dataset.code;
    if (action === 'copy') copyText(btn.dataset.url);
    else if (action === 'detail') openDetail(code);
    else if (action === 'edit') openEdit(code);
    else if (action === 'toggle') {
      const res = await authFetch(`${CTX}/api/analytics/toggle?code=${encodeURIComponent(code)}`, { method: 'POST' });
      if (res.ok) { showToast(`Đã cập nhật /s/${code}`); syncAll(); }
      else showToast('Không thể cập nhật trạng thái', 'danger');
    } else if (action === 'restore') {
      const res = await authFetch(`${CTX}/api/analytics/restore?code=${encodeURIComponent(code)}`, { method: 'POST' });
      if (res.ok) { showToast(`Đã khôi phục /s/${code}`); syncAll(); }
      else showToast('Khôi phục thất bại', 'danger');
    } else if (action === 'trash') {
      openConfirm('Chuyển vào thùng rác?', `/s/${code} sẽ tạm ngừng hoạt động và có thể khôi phục trong Thùng rác.`, 'Chuyển vào thùng rác', async () => {
        const res = await authFetch(`${CTX}/api/analytics/urls?code=${encodeURIComponent(code)}`, { method: 'DELETE' });
        if (res.ok) { selectedCodes.delete(code); showToast(`Đã chuyển /s/${code} vào thùng rác`); syncAll(); }
        else showToast('Xóa mềm thất bại', 'danger');
      });
    } else if (action === 'hard_delete') {
      openConfirm('Xóa vĩnh viễn?', `/s/${code} và toàn bộ lịch sử click sẽ mất vĩnh viễn.`, 'Xóa vĩnh viễn', async () => {
        const res = await authFetch(`${CTX}/api/analytics/urls?code=${encodeURIComponent(code)}&permanent=true`, { method: 'DELETE' });
        if (res.ok) { selectedCodes.delete(code); showToast(`Đã xóa vĩnh viễn /s/${code}`); syncAll(); }
        else showToast('Xóa vĩnh viễn thất bại', 'danger');
      });
    }
    return;
  }

  if (e.target.closest('a')) return;
  const row = e.target.closest('tr[data-code]');
  if (row) openDetail(row.dataset.code);
});

document.querySelectorAll('[data-range]').forEach(btn => {
  btn.addEventListener('click', () => {
    const r = btn.dataset.range;
    document.querySelectorAll('[data-range]').forEach(el => el.classList.toggle('active', el === btn));
    document.getElementById('customRangeBar').classList.toggle('d-none', r !== 'custom');
    currentRange = r;
    if (r !== 'custom') loadOverview();
  });
});

document.getElementById('applyCustomRangeBtn').addEventListener('click', () => {
  customStart = document.getElementById('startDateInput').value;
  customEnd = document.getElementById('endDateInput').value;
  if (!customStart || !customEnd) {
    showToast('Vui lòng chọn đủ ngày bắt đầu và kết thúc', 'danger');
    return;
  }
  loadOverview();
});

document.querySelectorAll('[data-filter]').forEach(el => {
  el.addEventListener('click', () => filterUrls(el.dataset.filter));
});

document.getElementById('sortSelect').addEventListener('change', (e) => {
  currentSort = e.target.value;
  loadUrls(1);
});

document.getElementById('pageSizeSelect').addEventListener('change', (e) => {
  pageSize = parseInt(e.target.value, 10) || 10;
  loadUrls(1);
});

document.getElementById('paginationControls').addEventListener('click', (e) => {
  const btn = e.target.closest('button[data-page]');
  if (btn && !btn.disabled) loadUrls(parseInt(btn.dataset.page, 10));
});

document.getElementById('searchInput').addEventListener('input', () => {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(() => loadUrls(1), 300);
});

document.getElementById('exportCsvBtn').addEventListener('click', exportCsv);
document.getElementById('refreshBtn').addEventListener('click', () => {
  syncAll();
  showToast('Đã làm mới số liệu');
});

// Tự đồng bộ khi quay lại tab hoặc mỗi 10s
document.addEventListener('visibilitychange', () => {
  if (!document.hidden) syncAll();
});
window.addEventListener('focus', syncAll);
setInterval(() => {
  if (!document.hidden) syncAll();
}, AUTO_REFRESH_MS);

// Khởi chạy lần đầu
updateTokenBtnUI();
syncAll();
loadTags();

const detailParam = new URLSearchParams(window.location.search).get('detail');
if (detailParam) {
  openDetail(detailParam);
}