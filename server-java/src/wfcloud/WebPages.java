package wfcloud;

public class WebPages {
    public static final String NAVCSS = """
.nav{display:flex;align-items:center;gap:22px;padding:0 20px;height:56px;background:#121821;border-bottom:1px solid #202935;position:sticky;top:0;z-index:50}
.nav .brand{font-weight:600;font-size:16px;color:#e6edf3}
.nav nav{display:flex;gap:6px}
.nav nav a{padding:7px 14px;border-radius:9px;color:#9aa7b7;font-size:14px;text-decoration:none}
.nav nav a:hover{background:#1b2330;color:#e6edf3}
.nav nav a.on{background:#1f2b3d;color:#7fb2ff}
.nav .who{margin-left:auto;color:#66748a;font-size:12.5px}
""";
    public static final String NAV = """
<header class="nav">
  <div class="brand"><span class="dot"></span>{{NAME}}</div>
  <nav>
    <a href="/" class="{{DASH}}">概览</a>
    <a href="/photos" class="{{PHOTOS}}">相册</a>
    <a href="/drive" class="{{DRIVE}}">文件</a>
    <a href="/settings" class="{{SET}}">设置</a>
  </nav>
  <div class="who">站点 {{IP}}:{{PORT}}</div>
</header>
""";

    public static final String CSS = """
<style>
*{box-sizing:border-box}
body{margin:0;background:#0e1218;color:#e6edf3;font:15px/1.55 "Segoe UI",system-ui,"Microsoft YaHei",sans-serif}
a{color:inherit;text-decoration:none}
.nav{display:flex;align-items:center;gap:22px;padding:0 20px;height:56px;background:#121821;border-bottom:1px solid #202935;position:sticky;top:0;z-index:50}
.brand{font-weight:600;font-size:16px;letter-spacing:.02em}
.dot{display:inline-block;width:8px;height:8px;border-radius:50%;background:#3fbf6f;margin-right:8px;vertical-align:1px}
.nav nav{display:flex;gap:6px}
.nav nav a{padding:7px 14px;border-radius:9px;color:#9aa7b7;font-size:14px}
.nav nav a:hover{background:#1b2330;color:#e6edf3}
.nav nav a.on{background:#1f2b3d;color:#7fb2ff}
.who{margin-left:auto;color:#66748a;font-size:12.5px}
.wrap{max-width:1180px;margin:0 auto;padding:22px 20px 70px}
h1{font-size:20px;margin:0 0 16px}
.muted{color:#6c7a8c}
.card{background:#161d26;border:1px solid #232d3a;border-radius:14px;padding:16px 18px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(158px,1fr));gap:8px}
.cell{position:relative;aspect-ratio:1/1;overflow:hidden;border-radius:10px;background:#111823;cursor:pointer}
.cell img{width:100%;height:100%;object-fit:cover;display:block;transition:transform .25s}
.cell:hover img{transform:scale(1.05)}
.cell .tag{position:absolute;left:6px;bottom:6px;font-size:11px;color:#dfe8f3;background:rgba(0,0,0,.45);padding:1px 6px;border-radius:6px}
.month{display:flex;flex-wrap:wrap;gap:8px;margin-bottom:16px}
.month button{background:#161d26;border:1px solid #232d3a;color:#9aa7b7;padding:6px 13px;border-radius:999px;font-size:13px;cursor:pointer}
.month button.on{background:#2f7bff;border-color:#2f7bff;color:#fff}
.lb{position:fixed;inset:0;background:rgba(6,9,13,.94);display:none;z-index:99;align-items:center;justify-content:center;flex-direction:column}
.lb.on{display:flex}
.lb img{max-width:94vw;max-height:82vh;border-radius:8px}
.lb .bar{display:flex;gap:12px;margin-top:14px}
.lb button,.btn{background:#2f7bff;color:#fff;border:0;border-radius:9px;padding:8px 16px;font-size:13.5px;cursor:pointer}
.btn.gray,.lb button.gray{background:#26313f}
.btn.red,.lb button.red{background:#b4453c}
table{width:100%;border-collapse:collapse;font-size:13.5px}
th,td{text-align:left;padding:9px 10px;border-bottom:1px solid #1e2733}
th{color:#8b98a9;font-weight:500;font-size:12.5px}
tr:hover td{background:#151d27}
.crumb{display:flex;align-items:center;gap:6px;margin-bottom:14px;font-size:13.5px;color:#9aa7b7;flex-wrap:wrap}
.crumb a:hover{color:#7fb2ff}
.tools{display:flex;gap:10px;margin-bottom:14px}
pre{background:#0b0f14;border:1px solid #232d3a;border-radius:10px;padding:12px;overflow:auto;font-size:12.5px;color:#9fe0b0}
.stat{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:14px;margin-bottom:20px}
.stat .k{color:#8b98a9;font-size:12px}
.stat .v{font-size:19px;font-weight:600;margin-top:5px;word-break:break-all}
</style>
""";
}