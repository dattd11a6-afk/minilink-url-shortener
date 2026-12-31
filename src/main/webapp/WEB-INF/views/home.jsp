<%@ page contentType="text/html;charset=UTF-8" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>MiniLink — Rút gọn liên kết &amp; Thống kê</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
  <link href="<%= ctx %>/assets/css/app.css?v=4" rel="stylesheet">
</head>
<body data-ctx="<%= ctx %>">

<nav class="navbar navbar-expand-md ml-navbar sticky-top py-3">
  <div class="container">
    <a class="navbar-brand fw-bold d-flex align-items-center" href="<%= ctx %>/home">
      <span class="ml-brand-dot"></span>MiniLink
    </a>
    <a class="btn btn-sm btn-light border px-3 rounded-3" href="<%= ctx %>/dashboard">Bảng điều khiển</a>
  </div>
</nav>

<main class="container py-5" style="max-width: 820px;">
  <section class="text-center mb-4">
    <h1 class="fw-bold display-6 mb-2" style="letter-spacing:-0.025em;">Rút gọn liên kết. Đo lường hiệu quả.</h1>
    <p class="text-secondary mb-0">Tạo đường dẫn ngắn nhanh chóng, hỗ trợ bộ nhớ đệm Redis và thống kê lượt truy cập bất đồng bộ.</p>
  </section>

  <section class="ml-card p-4 p-md-5 mb-4">
    <form id="shortenForm" novalidate>
      <div class="input-group input-group-lg mb-3">
        <input id="originalUrl" type="url" class="form-control rounded-start-3"
               placeholder="Dán đường dẫn dài bắt đầu bằng https://..." aria-label="Đường dẫn gốc" required>
        <button id="submitBtn" type="submit" class="btn btn-ml px-4 rounded-end-3">
          <span class="btn-label">Rút gọn ngay</span>
          <span class="spinner-border spinner-border-sm ms-2 d-none" role="status" aria-hidden="true"></span>
        </button>
      </div>

      <div class="d-flex flex-wrap justify-content-between align-items-center gap-2">
        <button class="btn btn-link btn-sm text-decoration-none text-secondary p-0" type="button"
                data-bs-toggle="collapse" data-bs-target="#advancedOpts">
          + Tùy chọn nâng cao (Bí danh, Hạn dùng, Chuyển hướng)
        </button>
        <small class="text-muted">Mặc định: Chuyển hướng tạm thời (302)</small>
      </div>

      <div class="collapse mt-3" id="advancedOpts">
        <div class="row g-3 pt-2 border-top">
          <div class="col-md-4">
            <label for="customAlias" class="form-label small text-secondary">Bí danh tùy chỉnh</label>
            <input id="customAlias" type="text" class="form-control" placeholder="vd: tai-lieu-java">
          </div>
          <div class="col-md-4">
            <label for="title" class="form-label small text-secondary">Tiêu đề (tùy chọn)</label>
            <input id="title" type="text" class="form-control" placeholder="Tài liệu học tập">
          </div>
          <div class="col-md-4">
            <label for="redirectType" class="form-label small text-secondary">Loại chuyển hướng</label>
            <select id="redirectType" class="form-select">
              <option value="302" selected>302 – Tạm thời (đếm chuẩn)</option>
              <option value="301">301 – Vĩnh viễn</option>
            </select>
          </div>
          <div class="col-md-6">
            <label for="expiresAt" class="form-label small text-secondary">Thời điểm hết hạn (tùy chọn)</label>
            <input id="expiresAt" type="datetime-local" class="form-control">
          </div>
        </div>
      </div>
    </form>

    <div id="resultBox" class="alert alert-light border rounded-4 mt-4 mb-0 d-none">
      <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3">
        <div class="overflow-hidden">
          <div class="small text-secondary mb-1">Liên kết rút gọn của bạn</div>
          <a id="resultLink" href="#" target="_blank" rel="noopener" class="ml-short-link fs-5"></a>
          <div id="resultMeta" class="small text-muted text-truncate mt-1"></div>
        </div>
        <div class="d-flex gap-2 flex-shrink-0">
          <button id="copyResultBtn" type="button" class="btn btn-ml btn-sm px-3">Sao chép</button>

          <a id="openResultBtn" href="#" target="_blank" rel="noopener" class="btn btn-outline-secondary btn-sm px-3 rounded-3">Mở thử</a>
        </div>
      </div>
    </div>
  </section>

  <section class="ml-card p-4">
    <div class="d-flex justify-content-between align-items-center mb-3">
      <h2 class="h6 fw-bold mb-0">Liên kết vừa tạo</h2>
      <a href="<%= ctx %>/dashboard" class="small text-decoration-none">Xem tất cả →</a>
    </div>
    <div class="table-responsive">
      <table class="table mb-0">
        <thead>
          <tr class="small text-secondary">
            <th>Liên kết ngắn</th>
            <th>Đường dẫn gốc</th>
            <th class="text-end">Lượt click</th>
            <th class="text-end">Thao tác</th>
          </tr>
        </thead>
        <tbody id="recentBody">
          <tr><td colspan="4" class="ml-empty">Đang tải dữ liệu...</td></tr>
        </tbody>
      </table>
    </div>
  </section>
</main>

<div id="toastWrap" class="ml-toast-wrap" aria-live="polite"></div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
<script src="<%= ctx %>/assets/js/home.js?v=6"></script>
</body>
</html>