# 鸿蒙 NEXT（纯血鸿蒙）打包签名说明

> 现状：本工程已在本机（DevEco Studio 26.0.1 / API 26）**编译、自动签名、安装到模拟器并跑通**。
> - 签名配置：`DevEco Studio → Project Structure → 签名配置 → 自动生成签名文件`（需先连一台设备，否则会报
>   「缺少设备导致无法新建 profile 文件」）。
> - 本机已用 **HarmonyOS 7.0.0(26.0.1) 模拟器 WenFanPhone**（`I:\HuaweiEmulator`）完成自动签名，
>   产物 `release\WenFanCloud-harmony-emulator-debug.hap`（375KB）。
> - ⚠ 这份签名 Profile 绑定的是**模拟器 UDID**，只能装在模拟器上；要装你自己的手机，需插线或
>   无线调试连上手机后再点一次自动签名（会重新生成绑定你手机 UDID 的 Profile）。
> - 未签名版本仍在 `release\WenFanCloud-harmony-unsigned.hap`。
>
> **HarmonyOS 4.2 及以下（含 EMUI、老鸿蒙）不能装 `.hap`**——它们是 AOSP 兼容层，只认 APK，
> 用 `release\WenFanCloud-android.apk`。`.hap` 只在 HarmonyOS NEXT（5.0/6.0）上运行。

包名已固定为 **`win.mcwfcc.wenfancloud`**（改包名会导致已签名的证书/Profile 失效，别乱改）。

## 为什么不能直接给你 .hap

`.hap` 必须用**你自己的华为开发者证书**签名才装得上，任何人（包括我）都无法代签。分两条路，任选一条。

---

## 路线 A：用 DevEco Studio 自动签名（最省事，推荐）

1. 用已登录的华为账号在下载中心下载 Windows 版 DevEco Studio（约 2.2GB，需登录）：
   https://developer.huawei.com/consumer/cn/deveco-studio/
2. 安装后打开本目录 `harmony/`（File → Open）。
3. 右上角 **Sign In**，用刚做好的华为账号登录。
4. 菜单 **File → Project Structure → Project → Signing Configs**，勾选 **Automatically generate signature**，等它自动申请证书与 Profile。
5. **Build → Build Hap(s)/APP(s) → Build Hap(s)**，产物在：
   `entry/build/default/outputs/default/entry-default-signed.hap`
6. 手机开开发者模式 + USB 调试，`hdc install entry-default-signed.hap`，或直接点运行。

> 首次自动签名会要求填一个"调试设备"的 UDID，命令：
> `hdc shell bm get --udid`

### 没有真机怎么办：本机模拟器方案（已实测）

1. DevEco 主界面右上角设备下拉 → **设备管理器**（或 `工具 → 设备管理器`），首次会弹两份许可，勾选同意。
2. 右下 **编辑** 把「本地模拟器位置」改成 `I:\HuaweiEmulator`（默认在 `%LOCALAPPDATA%\Huawei\Emulator`，吃 C 盘）。
3. **新建模拟器** → 选 `Huawei_Phone / HarmonyOS 7.0.0(26.0.1)` → 「本地镜像位置」也改成 `I:\HuaweiEmulator`
   → 下一步会下载系统镜像（约 2GB，实测 70MB/s）→ 装完填名字（如 `WenFanPhone`）→ 完成 → 点绿色 ▶ 启动。
4. `hdc list targets` 出现 `127.0.0.1:5555` 即已在线。此时再进 Project Structure → 签名配置，
   自动签名会直接成功（`C:\Users\<你>\.ohos\config\default_harmony_*.p12/.cer/.p7b`，别名 `debugKey`）。
5. 命令行出包 + 装机：
   ```powershell
   .\build-hap.ps1 -DevEco "I:\DevEco Studio"
   hdc -t 127.0.0.1:5555 install -r ..\release\WenFanCloud-harmony-emulator-debug.hap
   hdc -t 127.0.0.1:5555 shell aa start -a EntryAbility -b win.mcwfcc.wenfancloud
   ```
   截图：`hdc shell snapshot_display -f /data/local/tmp/s.jpeg` + `hdc file recv`。

> 模拟器坑：它是 NAT 网络，**UDP 广播出不去**，所以 App 里「自动发现」在模拟器上永远找不到服务器（真机 WiFi 正常）；
> 模拟器里请直接填宿主机 IP（`ping 宿主IP` 可通，`10.0.2.2` 不一定可用），再点「测试连接」。

## 路线 B：给我签名材料，我用命令行出包

在 [AppGallery Connect](https://developer.huawei.com/consumer/cn/service/josp/agc/index.html) 里：

1. 我的项目 → 新建项目 → 新建应用，包名填 `win.mcwfcc.wenfancloud`，平台选 HarmonyOS。
2. 证书、APP ID 和 Profile → 证书 → 新建证书（调试证书即可），下载 `.cer`，并保管好同时生成的 `.p12` 与密码。
3. 同上页面 → Profile → 新建 Profile（调试），绑定上面那个证书，**必须勾选你的手机 UDID**，下载 `.p7b`。

然后把三样东西放好并告诉我路径：

```
harmony/signing/wenfan.p12        # 密钥库
harmony/signing/wenfan.cer        # 证书
harmony/signing/wenfan.p7b        # Profile
```

我写进 `build-profile.json5` 的 `signingConfigs` 后，用 `harmony\build-hap.ps1` 直接出
`release\WenFanCloud-harmony.hap`（同时会打 `.app`）。

## 命令行构建（两种路线都适用）

```powershell
# DevEco Studio 默认装在 C:\Program Files\Huawei\DevEco Studio
.\build-hap.ps1
```

脚本会：设好 `DEVECO_SDK_HOME` → `hvigorw --mode module -p product=default -p buildMode=release assembleHap` → 把 hap 复制到 `release\`。

## 注意

- HarmonyOS 4.x 及以下（老鸿蒙、EMUI）**不用这个工程**，直接装 `release\WenFanCloud-android.apk`。
- 签名证书和 Profile 有有效期（调试证书 1 年），过期需重新生成。
- 上传 AGC 商店需要 release 证书 + 正式 Profile，调试包只能自己装。