param(
    [string]$BaseUrl = "http://localhost:8080/minilink",
    [switch]$TestRateLimit
)

$ErrorActionPreference = "Stop"
$passed = 0
$failed = 0

function Check($Name, $Condition, $Detail = "") {
    if ($Condition) {
        Write-Host "[PASS] $Name" -ForegroundColor Green
        $script:passed++
    } else {
        Write-Host "[FAIL] $Name $Detail" -ForegroundColor Red
        $script:failed++
    }
}

function Get-HttpCode($Url, $Method = "GET") {
    return (curl.exe -s -o NUL -w "%{http_code}" -X $Method $Url).Trim()
}

# 1. Health check
$health = (curl.exe -s "$BaseUrl/health")
Check "GET /health (DB & Redis)" ($health -match "DB: OK") $health

# 2. Tạo link mới
$alias = "auto-" + (Get-Random -Maximum 999999)
$renamed = "$alias-v2"
$createBody = @{
    originalUrl  = "https://example.com/minilink-test"
    customAlias  = $alias
    title        = "Auto Test Link"
    redirectType = 302
} | ConvertTo-Json -Compress

$created = Invoke-RestMethod -Uri "$BaseUrl/api/urls" -Method Post -ContentType "application/json; charset=UTF-8" -Body $createBody
Check "POST /api/urls" ($created.shortCode -eq $alias) ($created | ConvertTo-Json -Compress)

# 3. Redirect 302 (Miss -> Hit)
$c1 = Get-HttpCode "$BaseUrl/s/$alias"
$c2 = Get-HttpCode "$BaseUrl/s/$alias"
Check "GET /s/$alias returns 302" ($c1 -eq "302" -and $c2 -eq "302") "got $c1, $c2"

# 4. Sửa URL đích & đổi alias (kiểm tra cache invalidation)
$editBody = @{
    currentCode  = $alias
    newCode      = $renamed
    originalUrl  = "https://example.com/updated-target"
    title        = "Updated Auto Test"
    redirectType = 302
    expiresAt    = $null
} | ConvertTo-Json -Compress

$edited = Invoke-RestMethod -Uri "$BaseUrl/api/analytics/url" -Method Put -ContentType "application/json; charset=UTF-8" -Body $editBody
Check "PUT /api/analytics/url (rename alias)" ($edited.shortCode -eq $renamed)
Check "Old alias returns 404" ((Get-HttpCode "$BaseUrl/s/$alias") -eq "404")
Check "New alias returns 302" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "302")

# 5. Toggle Tắt (410) -> Bật lại (302)
Invoke-RestMethod -Uri "$BaseUrl/api/analytics/toggle?code=$renamed" -Method Post | Out-Null
Check "Disabled link returns 410" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "410")
Invoke-RestMethod -Uri "$BaseUrl/api/analytics/toggle?code=$renamed" -Method Post | Out-Null
Check "Re-enabled link returns 302" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "302")

# 6. Analytics APIs
$overview = Invoke-RestMethod -Uri "$BaseUrl/api/analytics/overview?range=7d"
$counts   = Invoke-RestMethod -Uri "$BaseUrl/api/analytics/counts"
$detail   = Invoke-RestMethod -Uri "$BaseUrl/api/analytics/url?code=$renamed"
Check "GET /api/analytics/overview" ($null -ne $overview.totalUrls)
Check "GET /api/analytics/counts" ($null -ne $counts.active)
Check "GET /api/analytics/url" ($detail.shortCode -eq $renamed)

# 7. QR Code PNG & SVG
$qrPng = Get-HttpCode "$BaseUrl/api/qr?code=$renamed&size=320&format=png"
$qrSvg = Get-HttpCode "$BaseUrl/api/qr?code=$renamed&size=320&format=svg"
Check "GET /api/qr PNG & SVG" ($qrPng -eq "200" -and $qrSvg -eq "200") "png=$qrPng svg=$qrSvg"

# 8. Tags: Tạo -> Gán -> Xóa
$tagName = "tag-" + (Get-Random -Maximum 999999)
$tag = Invoke-RestMethod -Uri "$BaseUrl/api/tags" -Method Post -ContentType "application/json; charset=UTF-8" -Body (@{ name = $tagName; color = "#4f46e5" } | ConvertTo-Json -Compress)
Invoke-RestMethod -Uri "$BaseUrl/api/tags/assign" -Method Put -ContentType "application/json; charset=UTF-8" -Body (@{ code = $renamed; tagIds = @($tag.id) } | ConvertTo-Json -Compress) | Out-Null
$assigned = Invoke-RestMethod -Uri "$BaseUrl/api/tags?code=$renamed"
Check "Tags create & assign" ($assigned -contains $tag.id)
Invoke-RestMethod -Uri "$BaseUrl/api/tags?id=$($tag.id)" -Method Delete | Out-Null

# 9. Soft delete -> Restore -> Hard delete (dọn dữ liệu test)
Invoke-RestMethod -Uri "$BaseUrl/api/analytics/urls?code=$renamed" -Method Delete | Out-Null
Check "Soft deleted link returns 404" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "404")
Invoke-RestMethod -Uri "$BaseUrl/api/analytics/restore?code=$renamed" -Method Post | Out-Null
Check "Restored link returns 302" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "302")
Invoke-RestMethod -Uri "$BaseUrl/api/analytics/urls?code=$renamed&permanent=true" -Method Delete | Out-Null
Check "Hard deleted link returns 404" ((Get-HttpCode "$BaseUrl/s/$renamed") -eq "404")

# 10. (Tùy chọn) Test Rate Limit 429
if ($TestRateLimit) {
    $got429 = $false
    1..12 | ForEach-Object {
        $code = curl.exe -s -o NUL -w "%{http_code}" -X POST "$BaseUrl/api/urls" `
            -H "Content-Type: application/json" `
            -d '{\"originalUrl\":\"https://example.com/rl-test\"}'
        if ($code.Trim() -eq "429") { $got429 = $true }
    }
    Check "Rate limit returns HTTP 429" $got429
}

Write-Host "`nKet qua: $passed PASS / $failed FAIL" -ForegroundColor Cyan
if ($failed -gt 0) { exit 1 }