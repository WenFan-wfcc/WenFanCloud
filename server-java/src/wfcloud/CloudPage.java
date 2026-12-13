package wfcloud;

public class CloudPage {
    static final String HTML = """
<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>文凡云 · 局域网入口</title>
<style>
:root{--bg:#0b1220;--card:#131c2e;--line:#22304a;--txt:#e8eefc;--dim:#8ba0c4;--acc:#3b82f6;--ok:#22c55e;--bad:#ef4444}
*{box-sizing:border-box}body{margin:0;background:radial-gradient(1200px 600px at 50% -10%,#16243d,#0b1220);color:var(--txt);font:15px/1.65 -apple-system,"PingFang SC","Microsoft YaHei",sans-serif;padding:22px}
.wrap{max-width:720px;margin:0 auto}h1{font-size:26px;margin:6px 0 2px}.sub{color:var(--dim);font-size:13px;margin-bottom:18px}
.card{background:var(--card);border:1px solid var(--line);border-radius:16px;padding:16px 18px;margin:14px 0}
.st{display:flex;align-items:center;gap:10px;font-weight:600}
.dot{width:10px;height:10px;border-radius:50%;background:var(--bad);box-shadow:0 0 0 4px rgba(239,68,68,.15)}
.dot.on{background:var(--ok);box-shadow:0 0 0 4px rgba(34,197,94,.15)}
.mono{font-family:ui-monospace,Consolas,monospace;color:var(--dim);font-size:13px;word-break:break-all}
.btn{display:inline-block;padding:11px 16px;border-radius:11px;background:var(--acc);color:#fff;text-decoration:none;font-weight:600;margin:6px 8px 0 0}
.btn.g{background:#1f2c44;border:1px solid var(--line);color:var(--txt)}
.list a{display:flex;justify-content:space-between;align-items:center;padding:11px 0;border-bottom:1px solid var(--line);color:var(--txt);text-decoration:none}
.list a:last-child{border:0}.list span.k{color:var(--dim);font-size:13px}
ul{padding-left:20px;margin:8px 0}li{margin:4px 0;color:var(--dim)}
code{background:#0d1626;border:1px solid var(--line);border-radius:6px;padding:1px 6px;font-size:13px}
</style></head><body><div class="wrap">
<h1>文凡云</h1>
<div class="sub">家庭云 · 局域网自动连接入口</div>

<div class="card">
  <div class="st"><span class="dot" id="dot"></span><span id="title">正在扫描局域网里的文凡云服务器…</span></div>
  <div class="mono" id="addr">端口范围 47880–47899 / 8787，逐个探测中…</div>
  <div id="links" style="margin-top:8px"></div>
</div>

<div class="card">
  <div class="st" style="margin-bottom:6px">安装包</div>
  <div class="list">
    <a href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest/download/WenFanCloud-Setup-1.3.0.exe"><b>Windows 服务端</b><span class="k">Setup.exe · 装完开机自启</span></a>
    <a href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest/download/WenFanCloud-android.apk"><b>安卓客户端</b><span class="k">APK · 鸿蒙 4.2 也用这个</span></a>
    <a href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest/download/WenFanCloud-harmony-signed.hap"><b>鸿蒙 NEXT 客户端</b><span class="k">HAP · 5.0/6.0 及以上</span></a>
    <a href="/bugs"><b>问题反馈</b><span class="k">报 Bug / 看日志 / 处理进度</span></a>
    <a href="/install"><b>装不上 / 要输密码？</b><span class="k">安卓安装助手 · 纯净模式与安装验证关闭指引</span></a>
    <a href="https://github.com/WenFan-wfcc/WenFanCloud/releases/latest"><b>全部版本</b><span class="k">Portable / jar / 历史版本</span></a>
  </div>
</div>

<div class="card">
  <div class="st" style="margin-bottom:6px">安装时免输密码（一次性设置）</div>
  <ul>
    <li>华为 / 荣耀：设置 → 系统和更新 → 纯净模式 → 退出纯净模式；再在「应用启动管理」允许安装未知应用。</li>
    <li>小米 / Redmi：设置 → 隐私保护 → 特殊权限 → 安装未知应用 → 选浏览器/文件管理 → 允许。MIUI 首次会提示 10 秒，点「仍然安装」。</li>
    <li>OPPO / 一加 / realme：设置 → 安全 → 安装外部来源应用 → 允许；关掉「安装前安全扫描」。</li>
    <li>vivo / iQOO：设置 → 更多设置 → 权限管理 → 安装未知应用 → 允许；关掉「安装验证」。</li>
    <li>做完一次后，以后升级安装不会再问密码；系统安全检测本身无法被 App 绕过，只能这样放行一次。</li>
  </ul>
</div>

<div class="card">
  <div class="st" style="margin-bottom:6px">怎么用</div>
  <ul>
    <li>家里那台 Windows 装好服务端，托盘图标常驻后台，开机自动启动。</li>
    <li>手机连同一个 WiFi，客户端点「自动发现」；找不到就手填 <code>电脑IP:47880</code>。</li>
    <li>端口被占用时服务端会自动换一个没人用的端口并写回配置，不会撞车。</li>
  </ul>
</div>
</div>
<script>
const host = location.hostname;
const ports = [];
for (let p = 47880; p <= 47899; p++) ports.push(p);
ports.push(8787);
const dot=document.getElementById('dot'), title=document.getElementById('title'), addr=document.getElementById('addr'), links=document.getElementById('links');
function probe(port){
  return new Promise(res=>{
    const ctl = new AbortController(); const t = setTimeout(()=>{ctl.abort();res(null)}, 800);
    fetch(`${location.protocol}//${host}:${port}/api/ping`, {signal: ctl.signal, cache:'no-store'})
      .then(r=>r.ok?r.json():null).then(j=>{clearTimeout(t);res(j?{port,json:j}:null)}).catch(()=>{clearTimeout(t);res(null)});
  });
}
(async ()=>{
  const found = await Promise.all(ports.map(probe));
  const hit = found.find(Boolean);
  if(hit){
    const url = `${location.protocol}//${host}:${hit.port}`;
    dot.classList.add('on');
    title.textContent = `已连接：${hit.json.name||'文凡云'}（端口 ${hit.port}）`;
    addr.textContent = url;
    links.innerHTML = `<a class="btn" href="${url}/drive">打开网盘</a><a class="btn" href="${url}/photos">打开相册</a><a class="btn g" href="${url}/">管理台</a>`;
  } else {
    title.textContent = '没找到服务器';
    addr.textContent = `确认那台 Windows 上的文凡云正在运行，且手机/这台设备和它在同一个局域网。也可以直接访问 http://电脑IP:47880`;
  }
})();
</script></body></html>
""";
}