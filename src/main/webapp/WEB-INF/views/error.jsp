<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%
    String ctx = request.getContextPath();
    Integer statusCode = (Integer) request.getAttribute("jakarta.servlet.error.status_code");
    if (statusCode == null) statusCode = response.getStatus();
    if (statusCode == 0) statusCode = 500;

    String title = "Đã xảy ra lỗi";
    String desc = "Yêu cầu không thể hoàn tất. Vui lòng thử lại sau.";
    String badgeClass = "text-bg-danger";

    if (statusCode == 404) {
        title = "Không tìm thấy liên kết";
        desc = "Mã rút gọn này không tồn tại hoặc đã bị xóa khỏi hệ thống.";
        badgeClass = "text-bg-secondary";
    } else if (statusCode == 410) {
        title = "Liên kết đã hết hạn";
        desc = "Liên kết này đã quá thời hạn sử dụng hoặc bị người quản lý tạm tắt.";
        badgeClass = "text-bg-warning";
    }
%>
<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><%= statusCode %> — MiniLink</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
  <link href="<%= ctx %>/assets/css/app.css" rel="stylesheet">
</head>
<body class="d-flex align-items-center min-vh-100">
  <main class="container" style="max-width: 520px;">
    <div class="ml-card p-5 text-center">
      <span class="badge <%= badgeClass %> fs-6 px-3 py-2 mb-3">HTTP <%= statusCode %></span>
      <h1 class="h4 fw-bold mb-2"><%= title %></h1>
      <p class="text-secondary mb-4"><%= desc %></p>
      <div class="d-flex justify-content-center gap-2">
        <a href="<%= ctx %>/home" class="btn btn-ml px-4">Về trang chủ</a>
        <a href="<%= ctx %>/dashboard" class="btn btn-light border px-4 rounded-3">Dashboard</a>
      </div>
    </div>
  </main>
</body>
</html>