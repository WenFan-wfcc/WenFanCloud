package wfcloud;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Bugs {
    static Path dir() {
        return Paths.get(System.getProperty("user.home"), "WenFanCloudData", "bugs");
    }

    static Map<String, String> meta(String body) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : body.split("\r?\n")) {
            int i = line.indexOf('=');
            if (i <= 0) break;
            String k = line.substring(0, i).trim();
            if (!k.matches("[a-zA-Z]{2,6}")) break;
            m.put(k, line.substring(i + 1).trim());
        }
        return m;
    }

    static String autoCat(String t) {
        t = t == null ? "" : t;
        if (t.matches("(?s).*(Exception|崩溃|闪退|crash|FC).*")) return "崩溃";
        if (t.matches("(?s).*(连接|ping|超时|connect|timeout|服务器).*")) return "连接";
        if (t.matches("(?s).*(上传|同步|备份|upload|sync).*")) return "同步";
        if (t.matches("(?s).*(安装|签名|纯净模式|权限).*")) return "安装";
        return "其他";
    }

    public static String save(String body, String ip) throws IOException {
        Files.createDirectories(dir());
        Map<String, String> m = meta(body);
        String id = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                + "-" + (100 + new Random().nextInt(899));
        String txt = "time=" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n"
                + "status=open\n"
                + "dev=" + m.getOrDefault("dev", "unknown") + "\n"
                + "ver=" + m.getOrDefault("ver", "-") + "\n"
                + "os=" + m.getOrDefault("os", "-") + "\n"
                + "cat=" + m.getOrDefault("cat", autoCat(body)) + "\n"
                + "ip=" + (ip == null ? "-" : ip) + "\n"
                + "---\n" + body;
        Files.writeString(dir().resolve(id + ".txt"), txt, StandardCharsets.UTF_8);
        Log.write("bug " + id);
        return id;
    }

    public static String listJson() throws IOException {
        StringBuilder sb = new StringBuilder("[");
        List<Path> fs = new ArrayList<>();
        if (Files.isDirectory(dir())) {
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir(), "*.txt")) {
                for (Path p : ds) fs.add(p);
            }
        }
        fs.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        boolean first = true;
        for (Path p : fs) {
            String txt = Files.readString(p, StandardCharsets.UTF_8);
            String[] parts = txt.split("\n---\n", 2);
            Map<String, String> m = new LinkedHashMap<>();
            for (String line : parts[0].split("\n")) {
                int i = line.indexOf('=');
                if (i > 0) m.put(line.substring(0, i), line.substring(i + 1));
            }
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"id\":\"").append(Util.json(p.getFileName().toString().replace(".txt", ""))).append('"')
                    .append(",\"time\":\"").append(Util.json(m.getOrDefault("time", ""))).append('"')
                    .append(",\"status\":\"").append(Util.json(m.getOrDefault("status", "open"))).append('"')
                    .append(",\"dev\":\"").append(Util.json(m.getOrDefault("dev", ""))).append('"')
                    .append(",\"ver\":\"").append(Util.json(m.getOrDefault("ver", ""))).append('"')
                    .append(",\"os\":\"").append(Util.json(m.getOrDefault("os", ""))).append('"')
                    .append(",\"cat\":\"").append(Util.json(m.getOrDefault("cat", ""))).append('"')
                    .append(",\"ip\":\"").append(Util.json(m.getOrDefault("ip", ""))).append('"')
                    .append(",\"text\":\"").append(Util.json(parts.length > 1 ? parts[1] : "")).append("\"}");
        }
        return sb.append(']').toString();
    }

    public static void setStatus(String id, String st) throws IOException {
        Path p = dir().resolve(id.replaceAll("[^0-9a-zA-Z\\-]", "") + ".txt");
        if (!Files.exists(p)) return;
        Files.writeString(p, Files.readString(p, StandardCharsets.UTF_8)
                .replaceFirst("(?m)^status=.*$", "status=" + st), StandardCharsets.UTF_8);
    }

    public static void submit(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (body.length() > 200000) body = body.substring(0, 200000);
        String ip = ex.getRemoteAddress() == null ? "-" : ex.getRemoteAddress().getAddress().getHostAddress();
        String id = save(body, ip);
        ApiHandler.json(ex, "{\"ok\":true,\"id\":\"" + Util.json(id) + "\"}");
    }

    public static void list(HttpExchange ex) throws IOException {
        ApiHandler.json(ex, listJson());
    }

    public static void status(HttpExchange ex) throws IOException {
        String q = ex.getRequestURI().getQuery();
        String id = "", st = "open";
        for (String kv : (q == null ? "" : q).split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) continue;
            String k = kv.substring(0, i), v = Util.urlDec(kv.substring(i + 1));
            if (k.equals("id")) id = v;
            if (k.equals("st")) st = v;
        }
        if (!st.matches("open|fixed|ignored")) st = "open";
        setStatus(id, st);
        list(ex);
    }

    public static String html(String navHtml) {
        return HTML.replace("{{NAV}}", navHtml);
    }

    static final String HTML = """
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>文凡云 · 问题反馈</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#0e1218;color:#e6edf3;font:15px/1.6 "Segoe UI","Microsoft YaHei",sans-serif}
.wrap{max-width:900px;margin:0 auto;padding:22px 16px 60px}
h1{font-size:20px;margin:0 0 4px}
.sub{color:#8b98a9;font-size:13px;margin-bottom:16px}
.bar{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px}
.tab{padding:6px 14px;border-radius:99px;background:#161d26;border:1px solid #232d3a;color:#9aa7b7;font-size:13px;cursor:pointer}
.tab.on{background:#1f2b3d;border-color:#2f7bff;color:#7fb2ff}
.card{background:#161d26;border:1px solid #232d3a;border-radius:12px;padding:13px 15px;margin-bottom:10px}
.row{display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:center}
.tag{font-size:11px;padding:2px 8px;border-radius:99px;border:1px solid}
.open{color:#ffb74d;border-color:#5a4520;background:#2a2113}
.fixed{color:#3ddc84;border-color:#1e4a33;background:#12251b}
.ignored{color:#8b98a9;border-color:#2b3947;background:#161c24}
pre{white-space:pre-wrap;word-break:break-all;background:#0b0f14;border:1px solid #232d3a;border-radius:8px;padding:10px;font-size:12px;color:#9fe0b0;max-height:220px;overflow:auto;margin:8px 0 0}
button{background:#26313f;border:1px solid #33414f;color:#cfe0f0;border-radius:8px;padding:5px 10px;font-size:12px;cursor:pointer}
button:hover{border-color:#2f7bff}
textarea{width:100%;min-height:100px;background:#0b0f14;border:1px solid #232d3a;border-radius:10px;color:#e6edf3;padding:10px;font:13px/1.5 inherit}
input{background:#0b0f14;border:1px solid #232d3a;border-radius:10px;color:#e6edf3;padding:9px 10px;font-size:13px;width:100%}
.send{background:#2f7bff;border-color:#2f7bff;color:#fff;padding:9px 18px;font-weight:600}
.muted{color:#6c7a8c;font-size:12px}
</style></head><body>
{{NAV}}
<div class="wrap">
<h1>问题反馈</h1>
<div class="sub">提交后自动存到电脑上，按崩溃 / 连接 / 同步 / 安装自动归类。安卓端在 App 里点「报 Bug」也能一键上传。</div>
<div class="card">
<b>手动提交</b>
<div style="margin-top:8px"><input id="dev" placeholder="设备/机型（选填）"></div>
<div style="margin-top:8px"><textarea id="txt" placeholder="出了什么问题？什么时候、点了什么、看到什么现象"></textarea></div>
<div style="margin-top:10px;display:flex;gap:10px;align-items:center"><button class="send" onclick="send()">提交</button><span id="msg" class="muted"></span></div>
</div>
<div class="bar">
<div class="tab on" data-f="open">待处理</div>
<div class="tab" data-f="fixed">已修复</div>
<div class="tab" data-f="ignored">已忽略</div>
<div class="tab" data-f="all">全部</div>
</div>
<div id="list"></div>
</div>
<script>
var filter='open';
document.querySelectorAll('.tab').forEach(function(t){t.onclick=function(){
  document.querySelectorAll('.tab').forEach(function(x){x.classList.remove('on')});
  t.classList.add('on');filter=t.dataset.f;load();};});
function esc(s){return (s||'').replace(/[<>&]/g,function(c){return {'<':'&lt;','>':'&gt;','&':'&amp;'}[c];});}
function load(){fetch('/api/bugs').then(function(r){return r.json()}).then(function(a){
  var box=document.getElementById('list');box.innerHTML='';var n=0;
  a.forEach(function(b){
    if(filter!=='all'&&b.status!==filter)return;n++;
    var d=document.createElement('div');d.className='card';
    var label=b.status==='open'?'待处理':(b.status==='fixed'?'已修复':'已忽略');
    d.innerHTML='<div class="row"><div><b>'+esc(b.cat)+'</b> <span class="muted">'+esc(b.dev)+' · '+esc(b.ver)+' · '+esc(b.os)+' · '+esc(b.ip)+'</span></div>'
      +'<span class="tag '+b.status+'">'+label+'</span></div>'
      +'<div class="muted" style="margin-top:4px">'+esc(b.time)+' · 编号 '+esc(b.id)+'</div>'
      +'<pre>'+esc(b.text)+'</pre>'
      +'<div style="margin-top:8px;display:flex;gap:8px;flex-wrap:wrap">'
      +'<button onclick="st(\\''+b.id+'\\',\\'open\\')">待处理</button>'
      +'<button onclick="st(\\''+b.id+'\\',\\'fixed\\')">标记已修复</button>'
      +'<button onclick="st(\\''+b.id+'\\',\\'ignored\\')">忽略</button>'
      +'<button onclick="navigator.clipboard&&navigator.clipboard.writeText(\\''+b.id+'\\')">复制编号</button></div>';
    box.appendChild(d);
  });
  if(!n)box.innerHTML='<div class="card muted">这个分类下没有问题。</div>';
});}
function st(id,s){fetch('/api/bug/status?id='+id+'&st='+s,{method:'POST'}).then(load);}
function send(){
  var t=document.getElementById('txt').value.trim();
  var m=document.getElementById('msg');
  if(!t){m.textContent='先写点内容';return;}
  var dev=document.getElementById('dev').value.trim()||navigator.userAgent.slice(0,60);
  var body='dev='+dev+'\\nos='+navigator.platform+'\\nver=web\\n---\\n'+t;
  fetch('/api/bug',{method:'POST',headers:{'Content-Type':'text/plain;charset=utf-8'},body:body})
   .then(function(r){return r.json()}).then(function(j){
     m.textContent='已提交，编号 '+j.id;document.getElementById('txt').value='';load();})
   .catch(function(){m.textContent='提交失败，确认服务端在跑';});
}
load();
</script></body></html>
""";
}