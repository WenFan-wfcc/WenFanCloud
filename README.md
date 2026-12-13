<p align="center"><img src="docs/icon.png" width="120" alt="WenFanCloud"></p>

# 文凡云 WenFanCloud

局域网家庭云：手机相册/文件自动备份到家里的 Windows 电脑，电脑端可挂载成一个磁盘盘符。
支持 **安卓**、**鸿蒙（HarmonyOS 4.x 及以下直接装 APK；HarmonyOS NEXT 提供源码工程）**。

## 它做什么

| 能力 | 说明 |
| --- | --- |
| 相册自动备份 | 手机在同一 WiFi 下，新增照片/视频自动上传，按 `设备/年-月` 归档 |
| 自动连接服务器 | 打开 App 自动探测电脑 IP；连不上时自动重新搜索，WiFi 重连后自动恢复，换 IP 也不用改配置 |
| 手机文件同步 | App 内可多选文件、或整目录上传，保留原目录结构 |
| 电脑当硬盘 | Windows 端内置 WebDAV 服务，一键 `net use` 挂成盘符（如 `W:`），可读写、可映射为网络位置 |
| 局域网自动发现 | 电脑端 UDP 广播，手机端点"自动发现"即填好 IP 与端口，不用手抄 |
| 零配置存储 | 自动挑选 `D:\WenFanCloud`、`E:\` 或 `%USERPROFILE%\WenFanCloud` 作为存储根 |
| 开机自启 | 安装包默认写入 `HKCU\...\Run`，托盘菜单可开关 |
| 控制台 | 浏览器打开 `http://电脑IP:8787` 查看设备、上传记录、空间占用 |
| 网页云相册 | 任何设备浏览器打开 `/photos`：按月筛选、瀑布网格缩略图、点开看原图、下载、删除 |
| 网页网盘 | `/drive`：像网盘一样浏览、上传、新建文件夹、下载、删除云端文件 |
| 云归档（iCloud 式） | 可选择"只上传 N 个月以前的照片/视频"（默认 12），新照片留在手机，老照片进电脑 |
| 释放手机空间 | 上传成功后标记为"可释放"，App 里一键调系统确认框删除本地副本，云端保留，需要时再从云相册下载回来 |

## 架构

```
┌──────────────────┐   HTTP PUT /api/upload   ┌────────────────────────────┐
│  安卓 / 鸿蒙客户端 │ ───────────────────────► │  Windows 服务端 (Java)      │
│  相册监听 + 定时  │ ◄───── UDP 47823 发现 ─── │  HTTP 8787 + WebDAV /dav    │
└──────────────────┘                          │  存储: Photos/ Files/       │
                                              └───────────┬────────────────┘
                                                          │ net use W: (WebDAV)
                                                  资源管理器中的 W: 盘
```

- 服务端：JDK 内置 `com.sun.net.httpserver`（无第三方依赖，单 jar ~60KB），jpackage 打包自带 JRE。
- 客户端：原生 Java（不依赖 AndroidX），手动 `aapt2 + d8 + apksigner` 构建，APK 仅 70KB。

## 下载安装

`release/` 目录 / [GitHub Releases](https://github.com/WenFan-wfcc/WenFanCloud/releases)：

| 文件 | 用途 |
| --- | --- |
| `WenFanCloud-Setup-1.1.0.exe` | Windows 安装包（需管理员确认，含防火墙放行、桌面快捷方式、卸载程序） |
| `WenFanCloud-android.apk` | 安卓 / 鸿蒙 4.x 手机客户端（v1.1.0，含云相册与云归档） |
| `WenFanCloud-Portable-1.1.0.zip` | 便携版，解压双击 `WenFanCloud.exe` 即用 |
| `wenfancloud.jar` | 只有 JRE 时可直接 `java -jar wenfancloud.jar --console` |

直接下载（GitHub Releases 附件）：

- 安装包 → https://github.com/WenFan-wfcc/WenFanCloud/releases/latest
- 手机端 → [release/WenFanCloud-android.apk](https://github.com/WenFan-wfcc/WenFanCloud/raw/main/release/WenFanCloud-android.apk)
- 便携版 → [release/WenFanCloud-Portable-1.1.0.zip](https://github.com/WenFan-wfcc/WenFanCloud/raw/main/release/WenFanCloud-Portable-1.1.0.zip)

## 三步用起来

1. **电脑**：装好后托盘出现蓝色云图标，服务自动在 `http://本机IP:8787` 启动（首次运行桌面通知会显示地址）。
2. **手机**：安装 APK → 打开即自动连上（日志里显示"自动连接 192.168.x.x:8787"）→ 打开「自动备份相册」开关。电脑换 IP、重启、手机重连 WiFi 都会自动重新发现，不用手填。
3. **挂盘**：托盘右键 → `挂载为磁盘 W:`（首次会请求管理员权限，用于开启 Windows WebClient 与 BasicAuth）。之后"此电脑"里就有 `W:` 盘，直接拖文件进去就同步到手机可见的共享目录。

> 挂盘的手工等价命令（管理员 CMD）：
> ```
> net use W: http://127.0.0.1:8787/dav /user:admin wfcloud /persistent:yes
> ```

## 存储结构

```
D:\WenFanCloud\
├─ Photos\<设备名>\2026-12\IMG_20261212_101500.jpg
├─ Files\<设备名>\Documents\报告.pdf
└─ .wfcloud\            # 配置、日志
```

配置文件：`%USERPROFILE%\WenFanCloudData\config.properties`

```properties
server.name=文凡云
server.port=8787
auth.user=admin
auth.pass=wfcloud      # 挂盘/WebDAV 用的密码，改完重启生效
storage.root=D:\WenFanCloud
mount.drive=W
mount.auto=false
```

## 云归档：像 iCloud"优化存储"那样用

1. 电脑端开着即可，不用任何额外设置。
2. 手机 App 在「云归档」里填 **只备份多少个月以前的照片**（默认 12，填 0 表示全部备份）。新照片留在手机，满足条件的老照片才上传到电脑。
3. 勾选 **上传成功后记录为"可释放"**，点「立即同步」跑一次。
4. 点 **释放已备份空间** → 系统弹出确认框 → 确认后这些本地照片被删除，云端（电脑）保留原件，手机立刻腾出空间。
5. 想看老照片：App 里点 **云相册**（按月筛选、缩略图网格），点开任意一张可「下载到手机」或「云端删除」；用电脑或别的设备则浏览器打开 `http://电脑IP:8787/photos`。

上传、缩略图、网盘、删除、新建目录都用同一套 HTTP + WebDAV 接口，所以安卓、鸿蒙、Windows 挂盘、浏览器都能看到同一份数据。

## HTTP 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/ping?dev=&plat=` | 探活，顺带登记设备 |
| PUT | `/api/upload?dev=&cat=photo|file&path=&mtime=` | 裸流上传，`cat=photo` 按年月归档，`cat=file` 保目录 |
| GET | `/api/list?dir=` | 列目录 JSON |
| GET | `/api/stats` | 服务信息、设备、占用 |
| GET | `/api/recent` | 最近上传 |
| GET | `/api/months` | 云端相册的月份列表 |
| GET | `/api/photos?month=&offset=&limit=` | 分页取照片（含大小、时间、设备） |
| GET | `/thumb?w=&p=` | 缩略图（带 EXIF 方向纠正，7 天缓存） |
| GET/POST | `/api/delete?path=` | 删除云端文件或目录（限制在存储根内） |
| GET | `/api/mkdir?dir=` | 新建文件夹 |
| GET | `/files/<相对路径>` | 下载/预览 |
| GET | `/photos` `/drive` | 网页版云相册 / 网盘 |
| PROPFIND/PUT/MKCOL/MOVE/COPY/DELETE/LOCK | `/dav/*` | WebDAV（Basic 认证） |

## 自己构建

```powershell
# 服务端（需要 JDK 17+）
server-java\build.ps1 -Nsis "路径\makensis.exe"

# 安卓 APK（需要 android.jar + build-tools，脚本内 SDK 路径可改）
android\build.ps1 -Sdk "路径\android-sdk"

# 鸿蒙：用 DevEco Studio 打开 harmony\ 目录，登录华为账号自动签名后 Build > Build Hap(s)
```

## 已知限制

- **鸿蒙 NEXT（HarmonyOS 5/6）不能直接装 APK**。`harmony/` 是完整 ArkTS 源码工程，但 `.hap` 必须用你自己华为开发者账号的证书 + Provisioning Profile 签名，任何第三方都无法代签，所以这一步只能在 DevEco Studio 里点一次 Build。
- 局域网内为 **HTTP 明文**，仅在可信家庭网络使用；不要把 8787 端口映射到公网。
- Windows 挂盘依赖系统 WebClient 服务；若挂载后盘符显示"无法访问"，重启一次资源管理器或重新执行挂载。
- `net use` 走的是 WebDAV 重定向器，单文件极大（>4GB）时速度不如 SMB，属正常现象。

## 上传到 GitHub

本目录已是初始化好的 git 仓库（2 次提交，`release/` 已忽略）。二选一：

```powershell
# 方式 A：用脚本一键建库 + 推送 + 建 Release 传安装包
tools\push-to-github.ps1 -Token ghp_你的token

# 方式 B：手动
git remote add origin https://github.com/你的账号/WenFanCloud.git
git branch -M main
git push -u origin main
```

## License

MIT