package wfcloud;

public class Html {
    public static final String DASH = """
<!doctype html>
<html lang="zh-CN"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="refresh" content="15">
<title>文凡云 · 家庭云控制台</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#0e1218;color:#e6edf3;font:15px/1.6 "Segoe UI",system-ui,"Microsoft YaHei",sans-serif}
.wrap{max-width:1080px;margin:0 auto;padding:28px 20px 60px}
h1{font-size:22px;margin:0 0 4px}
.sub{color:#8b98a9;font-size:13px;margin-bottom:22px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:14px;margin-bottom:22px}
.card{background:#161d26;border:1px solid #232d3a;border-radius:14px;padding:16px 18px}
.card .k{color:#8b98a9;font-size:12px;letter-spacing:.04em}
.card .v{font-size:20px;font-weight:600;margin-top:6px;word-break:break-all}
.sec{background:#161d26;border:1px solid #232d3a;border-radius:14px;padding:6px 18px 16px;margin-bottom:18px}
.sec h2{font-size:15px;color:#a9b6c7;font-weight:600;margin:14px 0 10px}
table{width:100%;border-collapse:collapse;font-size:13.5px}
th,td{text-align:left;padding:8px 10px;border-bottom:1px solid #1e2733}
th{color:#8b98a9;font-weight:500;font-size:12.5px}
tr:last-child td{border-bottom:none}
a{color:#5aa9ff;text-decoration:none}
a:hover{text-decoration:underline}
.muted{color:#6c7a8c}
code{background:#0b0f14;border:1px solid #232d3a;border-radius:6px;padding:1px 6px;font-size:12.5px;color:#9fe0b0}
pre{background:#0b0f14;border:1px solid #232d3a;border-radius:10px;padding:12px 14px;overflow:auto;font-size:12.5px;color:#9fe0b0;margin:8px 0}
.dot{display:inline-block;width:7px;height:7px;border-radius:50%;background:#3fbf6f;margin-right:6px}
{{NAVCSS}}
</style></head><body>{{NAV}}<div class="wrap">
<h1><span class="dot"></span>{{NAME}}</h1>
<div class="sub">家庭云 · 局域网自动同步 v{{VER}} · 服务运行中</div>
<div class="grid">
  <div class="card"><div class="k">访问地址</div><div class="v">http://{{IP}}:{{PORT}}</div></div>
  <div class="card"><div class="k">存储目录</div><div class="v" style="font-size:13px">{{ROOT}}</div></div>
  <div class="card"><div class="k">文件 / 已用空间</div><div class="v">{{FILES}} / {{SIZE}}</div></div>
</div>
<div class="sec"><h2>已连接的设备</h2>
<table><tr><th>设备</th><th>平台</th><th>IP</th><th>上传数量</th><th>流量</th></tr>{{DEVS}}</table></div>
<div class="sec"><h2>最近上传</h2>
<table><tr><th>文件</th><th>来源设备</th><th>大小</th><th>时间</th></tr>{{RECENT}}</table></div>
<div class="sec"><h2>把服务器挂载成 Windows 磁盘</h2>
<pre>net use {{DRIVE}} {{DAV}} /user:{{USER}} 你的密码 /persistent:yes</pre>
<div class="muted" style="font-size:12.5px">也可以在托盘图标菜单里点“挂载为磁盘”，会自动配置 WebClient 服务并挂载。</div></div>
</div></body></html>
""";
}