$ErrorActionPreference = "Stop"
$git = "C:\Program Files\Git\cmd\git.exe"
$repo = "5yggx87wns-lgtm/WenFanCloud"
$in = "protocol=https`nhost=github.com`n`n"
$out = $in | & $git credential fill 2>&1
$pw = ($out | Select-String '^password=').ToString() -replace '^password=', ''
$h = @{ Authorization = "Bearer $pw"; Accept = "application/vnd.github+json"; "User-Agent" = "WenFanCloud" }

$body = @'
## 文凡云 WenFanCloud v1.1.0

家庭云：手机相册/文件自动备份到家里的 Windows 电脑，电脑可挂成磁盘，任何设备浏览器都能看照片。

### 这版新增（iCloud 化）
- **网页云相册** `/photos`：按月筛选、缩略图网格、点开看原图、下载、删除
- **网页网盘** `/drive`：上传、新建文件夹、下载、删除，像网盘一样管文件
- **缩略图引擎**：带 EXIF 方向纠正，7 天浏览器缓存，滚动懒加载
- **云归档**：只上传 N 个月以前的照片（默认 12，可改，0=全部）
- **释放手机空间**：上传成功后标记"可释放"，一键调系统确认框删本地副本，云端保留，需要时从云相册下载回来
- **App 云相册**：手机里直接浏览云端照片、下载回手机相册、云端删除
- 顶部导航统一（控制台 / 云相册 / 网盘）

### 下载
| 文件 | 用途 |
| --- | --- |
| `WenFanCloud-Setup-1.1.0.exe` | Windows 安装包（自动放行防火墙 8787/TCP、47823/UDP，带桌面快捷方式与卸载） |
| `WenFanCloud-android.apk` | 安卓 5.0+ / 鸿蒙 4.x 及以下客户端 |
| `WenFanCloud-Portable-1.1.0.zip` | 便携版，解压双击 `WenFanCloud.exe` |
| `wenfancloud.jar` | 已有 JRE 时 `java -jar wenfancloud.jar` |

### 三步用起来
1. 电脑装 Setup，托盘出蓝色云图标，服务在 `http://本机IP:8787`
2. 手机装 APK，打开自动发现并连接电脑（同一 WiFi），打开「自动备份相册」
3. 托盘右键「挂载为磁盘 W:」→ 此电脑里多出 W 盘

鸿蒙 NEXT（纯血鸿蒙）需自行用华为开发者证书签名 `harmony/` 工程，源码已在仓库里。
'@

$rel = @{ tag_name = "v1.1.0"; target_commitish = "main"; name = "文凡云 WenFanCloud v1.1.0"; body = $body; draft = $false; prerelease = $false } | ConvertTo-Json -Depth 5
try {
    $r = Invoke-RestMethod -Uri "https://api.github.com/repos/$repo/releases" -Method Post -Headers $h -Body ([Text.Encoding]::UTF8.GetBytes($rel))
    "release created id=$($r.id) url=$($r.html_url)"
} catch {
    "CREATE_FAIL " + $_.Exception.Message
    $sr = New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())
    $sr.ReadToEnd()
    exit 1
}

$root = "C:\Users\Administrator\Doubao\chats\2026-12-12\new-chat\wenfan-cloud\release"
$files = @("WenFanCloud-Setup-1.1.0.exe", "WenFanCloud-android.apk", "WenFanCloud-Portable-1.1.0.zip", "wenfancloud.jar")
foreach ($f in $files) {
    $path = Join-Path $root $f
    $up = "https://uploads.github.com/repos/$repo/releases/$($r.id)/assets?name=$f"
    try {
        $a = Invoke-RestMethod -Uri $up -Method Post -Headers $h -ContentType "application/octet-stream" -InFile $path -TimeoutSec 900
        "uploaded $f -> $($a.size) bytes"
    } catch {
        "UPLOAD_FAIL $f " + $_.Exception.Message
    }
}