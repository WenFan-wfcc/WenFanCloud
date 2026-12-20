package wfcloud;

import java.nio.file.*;
import java.util.*;

public class SettingsPage {
    public static String html(Config cfg, String navHtml) {
        StringBuilder drives = new StringBuilder();
        for (Path r : FileSystems.getDefault().getRootDirectories()) {
            String p = r.toString();
            long free = 0, total = 0;
            try {
                java.io.File f = r.toFile();
                free = f.getUsableSpace();
                total = f.getTotalSpace();
            } catch (Exception ignored) {}
            if (total == 0) continue;
            String label = p.replace("\\", "");
            drives.append("<button class=\"dv\" onclick=\"pick('").append(Util.html(p.replace("\\", "\\\\"))).append("')\">")
                    .append(label).append("<span>").append(Util.human(free)).append(" 可用 / ")
                    .append(Util.human(total)).append("</span></button>");
        }
        return PAGE.replace("{{ROOT}}", Util.html(cfg.root))
                .replace("{{PORT}}", String.valueOf(cfg.port))
                .replace("{{DRIVES}}", drives.toString())
                .replace("{{NAV}}", navHtml)
                .replace("{{NAVCSS}}", WebPages.NAVCSS);
    }

    static final String PAGE = """
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>文凡云 · 设置</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#0b0f14;color:#e6edf3;font:15px/1.6 -apple-system,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif}
.wrap{max-width:820px;margin:0 auto;padding:26px 16px 60px}
h1{font-size:21px;margin:0 0 4px}
.sub{color:#8b98a9;font-size:13px;margin-bottom:18px}
.card{background:#141a22;border:1px solid #1f2733;border-radius:14px;padding:16px 18px;margin-bottom:14px}
.card h2{font-size:14px;margin:0 0 10px;color:#cfe0f0}
.cur{background:#0d131a;border:1px solid #22303f;border-radius:10px;padding:10px 12px;font-family:Consolas,monospace;font-size:13px;color:#9be7c4;word-break:break-all}
input[type=text]{width:100%;background:#0d131a;border:1px solid #22303f;border-radius:10px;color:#e6edf3;padding:10px 12px;font-size:14px;margin-top:10px}
.dv{background:#1b2430;border:1px solid #2b3947;color:#cfe0f0;border-radius:10px;padding:8px 14px;margin:6px 8px 0 0;font-size:13px;cursor:pointer;text-align:left}
.dv span{display:block;color:#8b98a9;font-size:11px;margin-top:2px}
.dv:hover{border-color:#2f81f7}
.btn{background:#2f81f7;border:0;color:#fff;border-radius:10px;padding:10px 20px;font-size:14px;font-weight:600;cursor:pointer;margin-top:14px}
.btn.g{background:#1b2430;border:1px solid #2b3947;color:#cfe0f0;font-weight:500;margin-left:8px}
label.chk{display:flex;gap:8px;align-items:flex-start;margin-top:12px;color:#a9b6c7;font-size:13px;cursor:pointer}
.msg{margin-top:12px;font-size:13px}
.ok{color:#3ddc84}.err{color:#ff6b6b}
.muted{color:#8b98a9;font-size:12px;margin-top:8px}
</style></head><body><div class="wrap">
{{NAV}}
<h1>设置</h1>
<div class="sub">数据保存位置可以随时换盘，换完手机上不用改任何东西。</div>

<div class="card">
<h2>当前保存位置</h2>
<div class="cur">{{ROOT}}</div>
<div class="muted">当前服务端口 {{PORT}}（端口在 config.properties 里改，或用 --port N 启动）</div>
</div>

<div class="card">
<h2>改成别的磁盘目录</h2>
<div id="drives">{{DRIVES}}</div>
<input type="text" id="path" placeholder="例如 E:\\WenFanCloud 或 M:\\家里云相册">
<label class="chk"><input type="checkbox" id="move"> 把已有的照片和文件一起搬过去（文件多时会比较慢，中途别关程序）</label>
<button class="btn" onclick="save()">保存并生效</button>
<button class="btn g" onclick="location.href='/'">返回控制台</button>
<div id="msg" class="msg"></div>
<div class="muted">只改目录不搬文件的话，旧的文件夹会原样留在原盘，可以之后自己删。</div>
</div>
</div>
<script>
function pick(p){var i=document.getElementById('path');i.value=p.replace(/\\\\$/,'')+'\\\\WenFanCloud';i.focus();}
function save(){
  var root=document.getElementById('path').value.trim();
  var mv=document.getElementById('move').checked?1:0;
  var m=document.getElementById('msg');
  if(!root){m.className='msg err';m.textContent='先选一个盘或填一个目录';return;}
  m.className='msg';m.textContent='正在保存…';
  fetch('/api/settings',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},
    body:'root='+encodeURIComponent(root)+'&move='+mv})
  .then(function(r){return r.json()}).then(function(j){
    if(j.ok){m.className='msg ok';m.textContent=j.msg||'已切换';setTimeout(function(){location.reload()},1200);}
    else{m.className='msg err';m.textContent=j.err||'失败';}
  }).catch(function(e){m.className='msg err';m.textContent='请求失败：'+e;});
}
</script></body></html>
""";
}