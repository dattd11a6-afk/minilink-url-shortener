<%@ page contentType="text/html;charset=UTF-8" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Bảng điều khiển — MiniLink</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
  <link href="<%= ctx %>/assets/css/app.css?v=10" rel="stylesheet">
</head>
<body data-ctx="<%= ctx %>">

<nav class="navbar navbar-expand-md ml-navbar sticky-top py-3">
  <div class="container">
    <a class="navbar-brand fw-bold d-flex align-items-center" href="<%= ctx %>/home">
      <span class="ml-brand-dot"></span>MiniLink
    </a>
    <div class="d-flex align-items-center gap-2 flex-wrap">
      <span id="lastUpdatedBadge" class="ml-sync-badge d-none d-lg-inline-block">Tự động làm mới</span>
      <button id="openTagsBtn" type="button" class="btn btn-sm btn-light border px-3 rounded-3">Quản lý thẻ</button>
      <a class="btn btn-sm btn-light border px-3 rounded-3" href="<%= ctx %>/home">+ Tạo liên kết mới</a>
      <button id="refreshBtn" type="button" class="btn btn-sm btn-ml px-3">Làm mới</button>
      <button id="adminTokenBtn" type="button" class="btn btn-sm btn-light border px-3 rounded-3">Token</button>
    </div>
  </div>
</nav>

<main class="container py-4">
  <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2 mb-3">
    <div id="rangeLabel" class="small text-secondary fw-medium">Khoảng thời gian: 7 ngày qua</div>
    <div class="d-flex align-items-center gap-1 flex-wrap">
      <button type="button" class="ml-chip" data-range="24h">24 giờ</button>
      <button type="button" class="ml-chip active" data-range="7d">7 ngày</button>
      <button type="button" class="ml-chip" data-range="30d">30 ngày</button>
      <button type="button" class="ml-chip" data-range="90d">90 ngày</button>
      <button type="button" class="ml-chip" data-range="custom">Tùy chỉnh</button>
    </div>
  </div>
  <div id="customRangeBar" class="ml-card p-3 mb-3 d-none">
    <div class="d-flex flex-wrap align-items-end gap-2">
      <div>
        <label for="startDateInput" class="form-label small text-secondary mb-1">Từ ngày</label>
        <input id="startDateInput" type="date" class="form-control form-control-sm">
      </div>
      <div>
        <label for="endDateInput" class="form-label small text-secondary mb-1">Đến ngày</label>
        <input id="endDateInput" type="date" class="form-control form-control-sm">
      </div>
      <button id="applyCustomRangeBtn" type="button" class="btn btn-sm btn-ml px-3">Áp dụng</button>
    </div>
  </div>

  <!-- 6 KPI Cards -->
  <div class="row g-3 mb-3">
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi ml-clickable active-filter p-3 h-100" data-filter="all"><div class="ml-kpi-label">Tổng liên kết</div><div id="kpiTotalUrls" class="ml-kpi-value">-</div></div></div>
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi ml-clickable p-3 h-100" data-filter="active"><div class="ml-kpi-label">Đang hoạt động</div><div id="kpiActiveUrls" class="ml-kpi-value text-success">-</div></div></div>
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi ml-clickable p-3 h-100" data-filter="inactive"><div class="ml-kpi-label">Đã tắt</div><div id="kpiDisabledUrls" class="ml-kpi-value text-secondary">-</div></div></div>
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi ml-clickable p-3 h-100" data-filter="expired"><div class="ml-kpi-label">Đã hết hạn</div><div id="kpiExpiredUrls" class="ml-kpi-value text-warning">-</div></div></div>
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi p-3 h-100"><div class="ml-kpi-label">Click trong kỳ</div><div id="kpiRangeClicks" class="ml-kpi-value text-primary">-</div></div></div>
    <div class="col-6 col-md-4 col-lg-2"><div class="ml-card ml-kpi p-3 h-100"><div class="ml-kpi-label">Hôm nay</div><div id="kpiToday" class="ml-kpi-value">-</div></div></div>
  </div>

  <!-- Hiệu năng hệ thống (Expand/Collapse phẳng) -->
  <section class="ml-card p-3 px-4 mb-4">
    <button class="ml-collapse-row" type="button" data-bs-toggle="collapse" data-bs-target="#sysPerfPanel"
            aria-expanded="false" aria-controls="sysPerfPanel">
      <div class="d-flex align-items-center gap-2 flex-wrap">
        <span class="fw-semibold small text-dark ml-collapse-label">Hiệu năng hệ thống</span>
        <span class="badge text-bg-light border fw-normal text-secondary">Redis &amp; Ghi log nền</span>
      </div>
      <span class="ml-collapse-arrow" aria-hidden="true">▾</span>
    </button>

    <div class="collapse mt-3 pt-3 border-top" id="sysPerfPanel">
      <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3 mb-2">
        <div class="d-flex align-items-center gap-3 flex-wrap small text-secondary">
          <span>Tỷ lệ trúng đệm: <strong id="cacheRateText" class="text-primary">-</strong></span>
          <span>Trúng: <strong id="cacheHitText">-</strong></span>
          <span>Trượt: <strong id="cacheMissText">-</strong></span>
          <span>Hàng đợi chờ: <strong id="queuePendingText">-</strong></span>
          <span>Luồng đang chạy: <strong id="activeThreadsText">-</strong></span>
          <span>Bị từ chối: <strong id="cacheRejectedText">-</strong></span>
        </div>
        <div class="progress flex-grow-1" style="max-width: 220px; height: 8px;">
          <div id="cacheProgress" class="progress-bar" style="width: 0%; background-color: var(--ml-primary);"></div>
        </div>
      </div>
      <div class="small text-muted">
        Chỉ số lưu trong RAM ứng dụng. Lượt click ghi bất đồng bộ vào MySQL nên có thể trễ vài giây.
      </div>
    </div>
  </section>

  <!-- Biểu đồ -->
  <div class="row g-3 mb-4">
    <div class="col-lg-7">
      <div class="ml-card p-4 h-100">
        <h2 id="dailyChartTitle" class="h6 fw-bold mb-3">Xu hướng lượt click</h2>
        <div style="height: 250px;"><canvas id="dailyChart"></canvas></div>
      </div>
    </div>
    <div class="col-lg-5">
      <div class="ml-card p-4 h-100">
        <h2 class="h6 fw-bold mb-3">Top 5 liên kết nổi bật</h2>
        <div style="height: 250px;"><canvas id="topChart"></canvas></div>
      </div>
    </div>
  </div>

  <!-- Bảng quản lý liên kết -->
  <section id="urlsSection" class="ml-card p-4">
    <div class="d-flex flex-column flex-xl-row justify-content-between align-items-xl-center gap-3 mb-3">
      <div class="d-flex align-items-center gap-2 flex-wrap">
        <h2 class="h6 fw-bold mb-0 me-1">Quản lý liên kết</h2>
        <button type="button" class="ml-chip active" data-filter="all">Tất cả <span id="cntAll" class="ml-chip-count"></span></button>
        <button type="button" class="ml-chip" data-filter="active">Đang hoạt động <span id="cntActive" class="ml-chip-count"></span></button>
        <button type="button" class="ml-chip" data-filter="inactive">Đã tắt <span id="cntInactive" class="ml-chip-count"></span></button>
        <button type="button" class="ml-chip" data-filter="expired">Đã hết hạn <span id="cntExpired" class="ml-chip-count"></span></button>
        <button type="button" class="ml-chip" data-filter="trash">Thùng rác <span id="cntTrash" class="ml-chip-count"></span></button>
      </div>
      <div class="d-flex gap-2 flex-wrap align-items-center">
        <input id="searchInput" type="search" class="form-control form-control-sm rounded-3"
               style="min-width: 210px;" placeholder="Tìm mã ngắn, URL, tiêu đề...">
        <select id="sortSelect" class="form-select form-select-sm rounded-3" style="width: auto;">
          <option value="newest">Mới tạo nhất</option>
          <option value="oldest">Cũ nhất</option>
          <option value="clicks_desc">Click nhiều nhất</option>
          <option value="clicks_asc">Click ít nhất</option>
          <option value="expires_asc">Hết hạn gần nhất</option>
        </select>
        <select id="pageSizeSelect" class="form-select form-select-sm rounded-3" style="width: auto;">
          <option value="10" selected>10 / trang</option>
          <option value="20">20 / trang</option>
          <option value="50">50 / trang</option>
        </select>
        <button id="exportCsvBtn" type="button" class="btn btn-sm btn-outline-primary rounded-3 text-nowrap">Xuất CSV</button>
      </div>
    </div>

    <div id="bulkBar" class="ml-bulk-bar d-none mb-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
      <div class="small fw-semibold text-primary">Đã chọn <span id="selectedCount">0</span> liên kết</div>
      <div id="bulkButtons" class="d-flex gap-1 flex-wrap"></div>
    </div>

    <div class="table-responsive">
      <table class="table mb-0">
        <thead>
          <tr class="small text-secondary">
            <th style="width: 36px;"><input id="selectAllCheckbox" type="checkbox" class="form-check-input" aria-label="Chọn tất cả"></th>
            <th>Liên kết ngắn</th>
            <th>Đường dẫn gốc</th>
            <th>Loại</th>
            <th class="text-end">Click</th>
            <th>Ngày tạo</th>
            <th>Trạng thái</th>
            <th class="text-end">Thao tác</th>
          </tr>
        </thead>
        <tbody id="urlsBody">
          <tr><td colspan="8" class="ml-empty">Đang tải dữ liệu...</td></tr>
        </tbody>
      </table>
    </div>

    <div class="d-flex flex-column flex-sm-row justify-content-between align-items-center gap-2 mt-3 pt-3 border-top">
      <span id="pageInfo" class="small text-secondary">-</span>
      <div id="paginationControls" class="d-flex align-items-center gap-1"></div>
    </div>
  </section>
</main>

<!-- Modal Chi tiết Thống kê (M5) -->
<div class="modal fade" id="detailModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-lg modal-dialog-centered modal-dialog-scrollable">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-header border-bottom-0 pb-0 align-items-start">
        <div class="overflow-hidden me-3">
          <div class="d-flex align-items-center gap-2 flex-wrap mb-1">
            <h5 class="modal-title fw-bold mb-0" id="detailTitle">Chi tiết liên kết</h5>
            <button type="button" id="copyDetailShortBtn" class="ml-btn-action ml-btn-copy">Sao chép link ngắn</button>
            <button type="button" id="copyDetailOrigBtn" class="ml-btn-action ml-btn-detail">Sao chép URL gốc</button>
            <button type="button" id="openQrFromDetailBtn" class="ml-btn-action ml-btn-edit">Mã QR</button>
            <a id="exportClicksCsvLink" href="#" class="ml-btn-action ml-btn-on text-decoration-none">Xuất CSV click</a>
          </div>
          <div class="small text-secondary text-truncate" id="detailOrig" style="max-width: 560px;"></div>
        </div>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
      </div>
      <div class="modal-body pt-3">
        <div class="row g-2 mb-3 text-center">
          <div class="col-6 col-sm"><div class="border rounded-3 p-2"><div class="small text-secondary">Tổng lượt click</div><div id="dTotal" class="fw-bold fs-5">-</div></div></div>
          <div class="col-6 col-sm">
            <div class="border rounded-3 p-2">
              <div class="small text-secondary">
                Lượt duy nhất
                <span class="ml-hint-icon" data-bs-toggle="tooltip" data-bs-title="Ước tính theo địa chỉ IP đã băm (SHA-256), không đại diện tuyệt đối cho số người dùng thực.">?</span>
              </div>
              <div id="dUnique" class="fw-bold fs-5 text-primary">-</div>
            </div>
          </div>
          <div class="col-4 col-sm"><div class="border rounded-3 p-2"><div class="small text-secondary">24 giờ</div><div id="d24h" class="fw-bold fs-5">-</div></div></div>
          <div class="col-4 col-sm"><div class="border rounded-3 p-2"><div class="small text-secondary">7 ngày</div><div id="d7d" class="fw-bold fs-5">-</div></div></div>
          <div class="col-4 col-sm"><div class="border rounded-3 p-2"><div class="small text-secondary">30 ngày</div><div id="d30d" class="fw-bold fs-5">-</div></div></div>
        </div>

        <ul class="nav nav-pills nav-sm gap-1 mb-3" role="tablist">
          <li class="nav-item"><button class="ml-chip active" data-bs-toggle="tab" data-bs-target="#tabDaily" type="button">Theo ngày (30 ngày)</button></li>
          <li class="nav-item"><button class="ml-chip" data-bs-toggle="tab" data-bs-target="#tabHourly" type="button">Theo giờ (24 giờ)</button></li>
        </ul>

        <div class="row g-3 align-items-start mb-3">
          <div class="col-md-7">
            <div class="tab-content">
              <div class="tab-pane fade show active" id="tabDaily">
                <div id="detailChartWrap" style="height: 190px;"><canvas id="detailChart"></canvas></div>
                <div id="detailChartEmpty" class="ml-empty border rounded-3 d-none">Chưa có lượt truy cập nào trong 30 ngày qua.</div>
              </div>
              <div class="tab-pane fade" id="tabHourly">
                <div id="hourlyChartWrap" style="height: 190px;"><canvas id="hourlyChart"></canvas></div>
                <div id="hourlyChartEmpty" class="ml-empty border rounded-3 d-none">Chưa có lượt truy cập nào trong 24 giờ qua.</div>
              </div>
            </div>
          </div>
          <div class="col-md-5">
            <div class="small fw-semibold mb-2">Nguồn truy cập hàng đầu</div>
            <ul id="dReferers" class="list-group list-group-flush small"></ul>
          </div>
        </div>

        <!-- Thiết bị + Expand/Collapse OS & Trình duyệt -->
        <div class="pt-3 border-top">
          <div class="small fw-semibold mb-2">Thiết bị (tối đa 2.000 lượt gần nhất)</div>
          <div id="dDevicesBars" class="row g-2 text-center mb-3"></div>

          <div class="border rounded-3 px-3 py-2">
            <button class="ml-collapse-row" type="button"
                    data-bs-toggle="collapse" data-bs-target="#deviceOsDetailCollapse"
                    aria-expanded="false" aria-controls="deviceOsDetailCollapse">
              <span class="small fw-semibold text-dark ml-collapse-label">Hệ điều hành &amp; Trình duyệt</span>
              <span class="ml-collapse-arrow" aria-hidden="true">▾</span>
            </button>
            <div class="collapse pt-3 mt-2 border-top" id="deviceOsDetailCollapse">
              <div class="row g-3">
                <div class="col-md-6">
                  <div class="small fw-semibold mb-2">Hệ điều hành</div>
                  <div id="dOsBars" class="d-flex flex-column gap-2 small"></div>
                </div>
                <div class="col-md-6">
                  <div class="small fw-semibold mb-2">Trình duyệt</div>
                  <div id="dBrowserBars" class="d-flex flex-column gap-2 small"></div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</div>

<!-- Modal Chỉnh sửa liên kết + Gán thẻ -->
<div class="modal fade" id="editModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-dialog-centered">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-header border-bottom-0 pb-0">
        <h5 class="modal-title fw-bold">Chỉnh sửa liên kết</h5>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
      </div>
      <form id="editForm" class="modal-body pt-3">
        <input type="hidden" id="editCurrentCode">
        <div class="mb-3">
          <label for="editNewCode" class="form-label small text-secondary">Tên mã rút gọn (/s/...)</label>
          <input id="editNewCode" type="text" class="form-control" required placeholder="3-20 ký tự: chữ, số, _, -">
        </div>
        <div class="mb-3">
          <label for="editOriginalUrl" class="form-label small text-secondary">URL đích</label>
          <input id="editOriginalUrl" type="url" class="form-control" required placeholder="https://...">
        </div>
        <div class="mb-3">
          <label for="editTitle" class="form-label small text-secondary">Tiêu đề (tùy chọn)</label>
          <input id="editTitle" type="text" class="form-control">
        </div>
        <div class="row g-2 mb-3">
          <div class="col-6">
            <label for="editRedirectType" class="form-label small text-secondary">Chuyển hướng</label>
            <select id="editRedirectType" class="form-select">
              <option value="302">302 – Tạm thời</option>
              <option value="301">301 – Vĩnh viễn</option>
            </select>
          </div>
          <div class="col-6">
            <label for="editExpiresAt" class="form-label small text-secondary">Hết hạn (để trống = không hạn)</label>
            <input id="editExpiresAt" type="datetime-local" class="form-control">
          </div>
        </div>
        <div class="mb-3">
          <div class="form-label small text-secondary mb-1">Gán thẻ / thư mục</div>
          <div id="editTagsList" class="d-flex flex-wrap gap-2"></div>
        </div>
        <div class="d-flex justify-content-end gap-2">
          <button type="button" class="btn btn-sm btn-light border px-3 rounded-3" data-bs-dismiss="modal">Hủy</button>
          <button id="saveEditBtn" type="submit" class="btn btn-sm btn-ml px-3">Lưu thay đổi</button>
        </div>
      </form>
    </div>
  </div>
</div>

<!-- Modal Mã QR (M6.1) -->
<div class="modal fade" id="qrModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-dialog-centered">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-header border-bottom-0 pb-0">
        <div>
          <h5 class="modal-title fw-bold mb-0">Mã QR cho liên kết</h5>
          <div id="qrShortUrlText" class="small text-secondary mt-1"></div>
        </div>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
      </div>
      <div class="modal-body text-center pt-3">
        <div class="p-3 border rounded-4 d-inline-block bg-white mb-3">
          <img id="qrPreviewImg" src="" alt="Mã QR" width="220" height="220" style="display:block;">
        </div>
        <div class="row g-2 mb-3 text-start">
          <div class="col-4">
            <label for="qrFgInput" class="form-label small text-secondary mb-1">Màu mã</label>
            <input id="qrFgInput" type="color" class="form-control form-control-color w-100" value="#0f172a">
          </div>
          <div class="col-4">
            <label for="qrBgInput" class="form-label small text-secondary mb-1">Màu nền</label>
            <input id="qrBgInput" type="color" class="form-control form-control-color w-100" value="#ffffff">
          </div>
          <div class="col-4">
            <label for="qrSizeSelect" class="form-label small text-secondary mb-1">Kích thước</label>
            <select id="qrSizeSelect" class="form-select form-select-sm">
              <option value="240">240 px</option>
              <option value="320" selected>320 px</option>
              <option value="512">512 px</option>
              <option value="720">720 px</option>
            </select>
          </div>
        </div>
        <div class="d-flex justify-content-center gap-2 flex-wrap">
          <button id="qrCopyUrlBtn" type="button" class="btn btn-sm btn-light border px-3 rounded-3">Sao chép link</button>
          <a id="qrDownloadPng" href="#" class="btn btn-sm btn-ml px-3">Tải PNG</a>
          <a id="qrDownloadSvg" href="#" class="btn btn-sm btn-outline-primary px-3 rounded-3">Tải SVG</a>
        </div>
      </div>
    </div>
  </div>
</div>

<!-- Modal Quản lý Tags (M6.2) -->
<div class="modal fade" id="tagsModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-dialog-centered">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-header border-bottom-0 pb-0">
        <h5 class="modal-title fw-bold">Quản lý thẻ &amp; thư mục</h5>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
      </div>
      <div class="modal-body pt-3">
        <form id="createTagForm" class="d-flex gap-2 mb-3">
          <input id="newTagName" type="text" class="form-control form-control-sm" placeholder="Tên thẻ mới (vd: TikTok, Học tập)..." maxlength="50" required>
          <input id="newTagColor" type="color" class="form-control form-control-color form-control-sm" value="#4f46e5" style="width: 44px;">
          <button type="submit" class="btn btn-sm btn-ml px-3 text-nowrap">Thêm</button>
        </form>
        <ul id="tagsManageList" class="list-group list-group-flush small"></ul>
      </div>
    </div>
  </div>
</div>

<!-- Modal Xác nhận -->
<div class="modal fade" id="confirmModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-sm modal-dialog-centered">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-body p-4 text-center">
        <div id="confirmTitle" class="mb-2 fw-bold fs-6">Xác nhận</div>
        <p id="confirmBody" class="small text-secondary mb-4"></p>
        <div class="d-flex justify-content-center gap-2">
          <button type="button" class="btn btn-sm btn-light border px-3 rounded-3" data-bs-dismiss="modal">Hủy</button>
          <button type="button" id="confirmOkBtn" class="btn btn-sm btn-danger px-3 rounded-3">Đồng ý</button>
        </div>
      </div>
    </div>
  </div>
</div>

<!-- Modal nhập & xem Admin Token -->
<div class="modal fade" id="adminTokenModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-sm modal-dialog-centered">
    <div class="modal-content rounded-4 border-0 shadow">
      <div class="modal-header border-bottom-0 pb-0">
        <h5 class="modal-title fw-bold fs-6">Xác thực Admin Token</h5>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
      </div>
      <form id="adminTokenForm" class="modal-body pt-3">
        <label for="adminTokenInput" class="form-label small text-secondary">
          Nhập mã truy cập quản trị để mở khóa các chức năng thống kê và quản lý liên kết.
        </label>
        <div class="input-group input-group-sm mb-3">
          <input id="adminTokenInput" type="password" class="form-control"
                 placeholder="Dán token bí mật..." autocomplete="off">
          <button id="toggleTokenVisBtn" type="button" class="btn btn-outline-secondary"
                            aria-label="Hiện/ẩn token" title="Hiện/ẩn token">
                      <!-- Mắt mở (mặc định đang ẩn mật khẩu) -->
                      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/>
                        <circle cx="12" cy="12" r="3"/>
                      </svg>
                    </button>
          <button id="copyTokenBtn" type="button" class="btn btn-outline-secondary" title="Sao chép">Copy</button>
        </div>
        <div class="d-flex justify-content-end gap-2">
          <button type="button" id="clearTokenBtn" class="btn btn-sm btn-light border px-3 rounded-3">Xóa</button>
          <button type="submit" class="btn btn-sm btn-ml px-3">Lưu token</button>
        </div>
      </form>
    </div>
  </div>
</div>

<div id="toastWrap" class="ml-toast-wrap" aria-live="polite"></div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.3/dist/chart.umd.min.js"></script>
<script src="<%= ctx %>/assets/js/dashboard.js?v=13"></script>
</body>
</html>