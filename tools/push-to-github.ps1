param(
  [Parameter(Mandatory = $true)][string]$Token,
  [string]$Repo = "WenFanCloud",
  [string]$Owner = ""
)
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$api = "https://api.github.com"
$h = @{ Authorization = "Bearer $Token"; Accept = "application/vnd.github+json"; "User-Agent" = "WenFanCloud" }

if (-not $Owner) {
  $me = Invoke-RestMethod -Uri "$api/user" -Headers $h
  $Owner = $me.login
}
Write-Host "账号: $Owner  仓库: $Repo"

try {
  Invoke-RestMethod -Uri "$api/repos/$Owner/$Repo" -Headers $h | Out-Null
  Write-Host "仓库已存在"
} catch {
  Invoke-RestMethod -Uri "$api/user/repos" -Method Post -Headers $h -Body (@{
      name        = $Repo
      description = "文凡云 WanFanCloud - 局域网家庭云：手机相册/文件自动同步到 Windows，电脑端 WebDAV 挂载成磁盘"
      private     = $false
      has_issues  = $true
    } | ConvertTo-Json) | Out-Null
  Write-Host "仓库已创建"
}

Set-Location $root
if (-not (git remote)) { git remote add origin "https://github.com/$Owner/$Repo.git" }
else { git remote set-url origin "https://github.com/$Owner/$Repo.git" }
git branch -M main
git -c credential.helper= -c "http.https://github.com/.extraheader=AUTHORIZATION: basic $([Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("x-access-token:$Token")))" push -u origin main --force
if ($LASTEXITCODE -ne 0) { throw "git push 失败" }

$tag = "v1.0.0"
try { Invoke-RestMethod -Uri "$api/repos/$Owner/$Repo/releases/tags/$tag" -Headers $h | Out-Null }
catch {
  Invoke-RestMethod -Uri "$api/repos/$Owner/$Repo/releases" -Method Post -Headers $h -Body (@{
      tag_name   = $tag
      name       = "文凡云 v1.0.0"
      body       = "Windows 安装包 / 便携版 / 安卓 APK"
      draft      = $false
      prerelease = $false
    } | ConvertTo-Json) | Out-Null
}

foreach ($f in Get-ChildItem "$root\release" -File) {
  Write-Host "上传 $($f.Name) ($([math]::Round($f.Length/1MB,1)) MB)"
  $up = "$api/repos/$Owner/$Repo/releases/tags/$tag/assets?name=$([uri]::EscapeDataString($f.Name))"
  try { Invoke-RestMethod -Uri $up -Method Get -Headers $h | Out-Null; Write-Host "  已存在，跳过"; continue } catch {}
  $bin = [System.IO.File]::ReadAllBytes($f.FullName)
  Invoke-RestMethod -Uri "https://uploads.github.com/repos/$Owner/$Repo/releases/tags/$tag/assets?name=$([uri]::EscapeDataString($f.Name))" `
    -Method Post -Headers @{ Authorization = "Bearer $Token"; "Content-Type" = "application/octet-stream"; "User-Agent" = "WenFanCloud" } -Body $bin | Out-Null
}
Write-Host "完成: https://github.com/$Owner/$Repo/releases/tag/$tag"