package wfcloud;

public class InstallPage {
    public static String html(String navHtml) {
        return HTML.replace("{{NAV}}", navHtml);
    }

    static final String HTML = """
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>文凡云 · 安卓安装助手</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#0e1218;color:#e6edf3;font:15px/1.65 "Segoe UI","Microsoft YaHei",sans-serif}
.wrap{max-width:760px;margin:0 auto;padding:24px 16px 60px}
h1{font-size:21px;margin:0 0 6px}
.sub{color:#8b98a9;font-size:13px;margin-bottom:20px}
.card{background:#161d26;border:1px solid #232d3a;border-radius:14px;padding:16px 18px;margin-bottom:14px}
.card h2{font-size:15px;margin:0 0 8px;display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.tag{font-size:11px;color:#7fb2ff;background:#16283c;border:1px solid #23476a;border-radius:99px;padding:2px 8px}
ol{margin:6px 0 4px;padding-left:20px;color:#a9b6c7;font-size:13.5px}
ol li{margin:5px 0}
code{background:#0b0f14;border:1px solid #232d3a;border-radius:6px;padding:2px 6px;color:#9fe0b0;font-size:12.5px}
.btn{display:inline-block;background:#2f7bff;color:#fff;text-decoration:none;padding:11px 18px;border-radius:10px;font-weight:600;font-size:14px}
.btn.ghost{background:#26313f;border:1px solid #33414f;color:#cfe0f0;font-weight:500;margin-left:10px}
.note{color:#6c7a8c;font-size:12.5px;margin-top:8px}
.warn{color:#ffb74d}
</style></head><body>
{{NAV}}
<div class="wrap">
<h1>安卓安装助手</h1>
<div class="sub">国产系统装自签应用会弹“安全验证 / 纯净模式”，需要密码。这里给两条不折腾的路。</div>

<div class="card">
<h2>方式一 · USB 一键安装 <span class="tag">推荐 · 全程不弹密码</span></h2>
<ol>
<li>手机：设置 → 关于手机 → 连点“版本号”7 次，打开开发者选项</li>
<li>设置 → 开发者选项 → 打开“USB 调试”，数据线连电脑</li>
<li>电脑：开始菜单「文凡云 → 一键安装安卓版」，或安装目录里的 <code>安装安卓.bat</code></li>
<li>手机屏幕点一次“允许 USB 调试”，安装自动完成</li>
</ol>
<div class="note">这条路绕过所有厂商安装校验弹窗，只需要点一次“允许”，不需要任何密码。</div>
</div>

<div class="card">
<h2>方式二 · 手机直接装，先把校验关一次</h2>
<ol>
<li><b>华为 / 荣耀（含鸿蒙 4.2）</b>：设置 → 系统和更新 → 纯净模式 → 退出；设置 → 安全 → 更多安全设置 → 外部来源应用下载 → 允许</li>
<li><b>小米 / Redmi / POCO</b>：设置 → 密码与安全 → 系统安全 → 安装未知应用验证 → 关闭；设置 → 应用设置 → 授权管理 → 安装未知应用 → 允许</li>
<li><b>OPPO / 一加 / realme</b>：设置 → 密码与安全 → 系统安全 → 外部来源应用 → 允许</li>
<li><b>vivo / iQOO</b>：设置 → 更多设置 → 权限管理 → 安装未知应用 → 允许</li>
</ol>
<div class="note">鸿蒙 4.2 属于能装 APK 的版本，用 <code>WenFanCloud-android.apk</code>；鸿蒙 5 及以上才用 HAP。</div>
</div>

<div class="card">
<h2>为什么不会报“有风险”</h2>
<div class="note">安装包是 v1 + v2 + v3 三重签名，包名固定 <code>wfcloud.app</code>，不申请无障碍、悬浮窗、短信、通讯录等敏感权限，只用相册读取与前台同步服务。</div>
</div>

<div style="margin-top:18px">
<a class="btn" href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest/download/WenFanCloud-android.apk">下载安卓安装包 (APK)</a>
<a class="btn ghost" href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest">全部版本</a>
</div>
</div></body></html>
""";
}