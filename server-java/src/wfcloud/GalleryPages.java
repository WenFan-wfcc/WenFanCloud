package wfcloud;

public class GalleryPages {
    public static final String PHOTOS = """
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>相册 · {{NAME}}</title>
{{CSS}}
</head><body>
{{NAV}}
<div class="wrap">
  <h1>相册 <span class="muted" id="cnt" style="font-size:13px;font-weight:400"></span></h1>
  <div class="month" id="months"></div>
  <div class="grid" id="grid"></div>
  <p class="muted" id="more" style="text-align:center;padding:20px 0">向下滚动加载更多</p>
</div>
<div class="lb" id="lb">
  <img id="bigimg" alt="">
  <div class="bar">
    <button onclick="dl()">下载原图</button>
    <button class="red" onclick="rm()">删除</button>
    <button class="gray" onclick="closeLb()">关闭</button>
  </div>
  <div class="muted" id="meta" style="margin-top:8px;font-size:12.5px"></div>
</div>
<script>
var st={month:'',offset:0,limit:60,done:false,cur:null};
function esc(s){return String(s).replace(/[&<>"]/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]})}
function url(p){return '/files/'+p.split('/').map(encodeURIComponent).join('/')}
function thumb(p){return '/thumb?w=360&p='+encodeURIComponent(p)}
function loadMonths(){
  fetch('/api/months').then(function(r){return r.json()}).then(function(d){
    var box=document.getElementById('months');
    var html='<button class="on" data-m="">全部</button>';
    (d.months||[]).forEach(function(m){html+='<button data-m="'+m+'">'+m+'</button>'});
    box.innerHTML=html;
    box.querySelectorAll('button').forEach(function(b){
      b.onclick=function(){
        box.querySelectorAll('button').forEach(function(x){x.classList.remove('on')});
        b.classList.add('on'); st.month=b.dataset.m; reset();
      };
    });
    reset();
  });
}
function reset(){st.offset=0;st.done=false;document.getElementById('grid').innerHTML='';load();}
function load(){
  if(st.done)return;
  fetch('/api/photos?month='+encodeURIComponent(st.month)+'&offset='+st.offset+'&limit='+st.limit)
   .then(function(r){return r.json()}).then(function(d){
    var g=document.getElementById('grid');
    if(!d.items||d.items.length===0){st.done=true;document.getElementById('more').textContent='没有更多了';}
    (d.items||[]).forEach(function(it){
      var c=document.createElement('div');
      c.className='cell';
      c.innerHTML='<img loading="lazy" src="'+thumb(it.path)+'" alt=""><span class="tag">'+esc(it.dev)+'</span>';
      c.onclick=function(){openLb(it)};
      g.appendChild(c);
    });
    st.offset+=st.limit;
    document.getElementById('cnt').textContent='共 '+(d.total||0)+' 张';
  });
}
function openLb(it){
  st.cur=it;
  document.getElementById('bigimg').src=url(it.path);
  document.getElementById('meta').textContent=it.name+' · '+it.sizeText+' · '+new Date(it.mtime).toLocaleString();
  document.getElementById('lb').classList.add('on');
}
function closeLb(){document.getElementById('lb').classList.remove('on')}
function dl(){
  if(!st.cur)return;
  var a=document.createElement('a');
  a.href=url(st.cur.path); a.download=st.cur.name;
  document.body.appendChild(a); a.click(); a.remove();
}
function rm(){
  if(!st.cur||!confirm('确定删除这张照片？'))return;
  fetch('/api/delete?path='+encodeURIComponent(st.cur.path),{method:'POST'})
   .then(function(r){return r.json()}).then(function(d){
     if(d.ok){closeLb();reset();}else{alert('删除失败：'+(d.error||''));}
   });
}
window.addEventListener('scroll',function(){
  if(window.innerHeight+window.scrollY>document.body.offsetHeight-400)load();
});
document.addEventListener('keydown',function(e){if(e.key==='Escape')closeLb()});
loadMonths();
</script></body></html>
""";

    public static final String DRIVE = """
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>文件 · {{NAME}}</title>
{{CSS}}
</head><body>
{{NAV}}
<div class="wrap">
  <h1>文件</h1>
  <div class="crumb">{{CRUMB}}</div>
  <div class="tools">
    <button class="btn" onclick="document.getElementById('f').click()">上传文件</button>
    <button class="btn gray" onclick="mkdir()">新建文件夹</button>
    <input type="file" id="f" multiple style="display:none">
    <span class="muted" id="tip" style="align-self:center;font-size:13px"></span>
  </div>
  <div class="card" style="padding:6px 12px">
    <table><thead><tr><th>名称</th><th>大小</th><th>修改时间</th><th style="width:120px">操作</th></tr></thead>
    <tbody>{{ROWS}}</tbody></table>
  </div>
</div>
<script>
var dir={{DIR}};
function enc(p){return p.split('/').map(encodeURIComponent).join('/')}
function dl(name){
  var a=document.createElement('a');
  a.href='/files/'+enc(dir?dir+'/'+name:name); a.download=name;
  document.body.appendChild(a); a.click(); a.remove();
}
function rm(name,isDir){
  if(!confirm('删除 '+name+' ？'))return;
  var p=dir?dir+'/'+name:name;
  fetch('/api/delete?path='+encodeURIComponent(p),{method:'POST'})
    .then(function(r){return r.json()}).then(function(d){if(d.ok)location.reload();else alert('删除失败：'+(d.error||''))});
}
function mkdir(){
  var n=prompt('文件夹名称');
  if(!n)return;
  var p=dir?dir+'/'+n:n;
  fetch('/api/mkdir?dir='+encodeURIComponent(p),{method:'POST'})
    .then(function(r){return r.json()}).then(function(d){if(d.ok)location.reload();else alert('创建失败：'+(d.error||''))});
}
document.getElementById('f').addEventListener('change',function(e){
  var files=Array.prototype.slice.call(e.target.files);
  var tip=document.getElementById('tip');
  var i=0;
  function next(){
    if(i>=files.length){tip.textContent='上传完成';setTimeout(function(){location.reload()},600);return;}
    var f=files[i++];
    var p=dir?dir+'/'+f.name:f.name;
    tip.textContent='正在上传 '+(i)+'/'+files.length+' · '+f.name;
    fetch('/api/upload?cat=file&dev=web&path='+encodeURIComponent(p),{method:'PUT',body:f})
      .then(function(){next()}).catch(function(){tip.textContent='上传失败：'+f.name});
  }
  next();
});
</script></body></html>
""";
}