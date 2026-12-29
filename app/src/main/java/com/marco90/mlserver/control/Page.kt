// Grafica ispirata al pannello di Homedroid (GPL-3.0, https://github.com/sudiptacmd/homedroid).
// Niente simbolo del dollaro: in Kotlin aprirebbe un'interpolazione.
package com.marco90.mlserver.control

const val PAGE = """<!DOCTYPE html>
<html lang="it"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>MlServer</title>
<style>
:root{color-scheme:light dark;--bg:#f4f7f5;--side:#e8efea;--card:#fff;--line:#d5e0d9;--text:#16211b;--muted:#5d6f64;--accent:#1f9d5c;--on:#fff;--warn:#b97d00}
@media(prefers-color-scheme:dark){:root{--bg:#0f1412;--side:#18241d;--card:#161e1a;--line:#2a3830;--text:#e8f1ec;--muted:#92a89b;--accent:#6fdc9a;--on:#08150e;--warn:#f5c04e}}
*{box-sizing:border-box}
body{font-family:system-ui,sans-serif;font-size:14px;margin:0;background:var(--bg);color:var(--text)}
[hidden]{display:none!important}
#app{display:flex;min-height:100vh}
aside{width:220px;flex:none;background:var(--side);border-right:1px solid var(--line);padding:18px 12px;display:flex;flex-direction:column;gap:4px}
aside b{font-size:17px;padding:4px 10px 14px}
aside button{border:1px solid transparent;text-align:left;background:none}
aside button.on{border-color:var(--line);background:var(--card);color:var(--accent)}
main{flex:1;min-width:0;padding:28px;max-width:1100px}
h1{margin:0;font-size:28px}.sub{color:var(--muted);margin:6px 0 20px}
button,a.b,input,select{font:inherit;color:inherit;padding:9px 14px;border-radius:8px;border:1px solid var(--line);background:var(--card);cursor:pointer;text-decoration:none}
button.primary{background:var(--accent);border-color:var(--accent);color:var(--on);font-weight:600}
.bar{display:flex;flex-wrap:wrap;gap:8px;align-items:center;margin-bottom:14px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));gap:14px;margin-bottom:14px}
.card{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:18px;margin-bottom:14px;min-width:0}
.grid .card{margin:0}
.card h2{font-size:14px;margin:0 0 10px}.big{font-size:32px;font-weight:650}
.banner{display:flex;align-items:center;gap:12px;flex-wrap:wrap}.dot{width:8px;height:8px;border-radius:4px;background:var(--accent);flex:none;display:inline-block}
.dot.warn{background:var(--warn)}.dot.off{background:var(--muted)}
.big small{font-size:13px;color:var(--muted);font-weight:400;margin-left:4px}
svg{display:block;width:100%;height:40px;margin:10px 0}
.chip{display:inline-block;background:var(--bg);border-radius:6px;padding:5px 9px;margin:0 8px 4px 0}
.svc{display:flex;align-items:center;gap:12px;padding:8px 0}.svc span:nth-child(2){flex:1}
#tiles{grid-template-columns:repeat(3,1fr)}@media(max-width:900px){#tiles{grid-template-columns:repeat(2,1fr)}}@media(max-width:460px){#tiles{grid-template-columns:1fr}}
.meter{height:6px;border-radius:3px;background:var(--bg);margin:12px 0}.meter i{display:block;height:100%;border-radius:3px;background:var(--accent)}
.muted{color:var(--muted)}
.row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:6px 0}.row span:last-child{text-align:right;overflow-wrap:anywhere}
table{width:100%;border-collapse:collapse;background:var(--card);border:1px solid var(--line)}
td,th{padding:10px 12px;border-bottom:1px solid var(--line);text-align:left}
td.name{cursor:pointer;overflow-wrap:anywhere}td.act{text-align:right;white-space:nowrap}
td button,td a.b{padding:4px 9px;margin-left:4px}
pre{white-space:pre-wrap;overflow-wrap:anywhere}.embed aside,.embed h1,.embed .sub{display:none}.embed main{padding:12px}
#preview{position:fixed;inset:0;background:var(--bg);padding:12px;overflow:auto;z-index:5}#preview img{max-width:100%}#preview iframe{width:100%;height:85vh;border:0;background:#fff}
#screen.full{position:fixed;inset:0;z-index:10;background:#000;display:flex;align-items:center;justify-content:center}#screen.full>.bar,#screen.full>p{display:none}
#screen.full #shot{max-width:100vw!important;max-height:100vh!important;border:0!important;border-radius:0!important}
#fab{position:fixed;left:16px;top:96px;width:52px;height:52px;border-radius:26px;z-index:12;background:var(--accent);color:var(--on);font-size:22px;touch-action:none;opacity:.85}
#fabmenu{position:fixed;left:12px;right:12px;bottom:12px;max-width:560px;max-height:70vh;overflow:auto;margin:0 auto;z-index:11}
button.on{background:var(--accent);border-color:var(--accent);color:var(--on)}
.bars{display:inline-flex;align-items:flex-end;gap:3px;height:22px;flex:none}.bars i{width:5px;border-radius:2px;background:var(--line)}.bars i.on{background:var(--accent)}
.sig{display:flex;align-items:center;gap:14px;padding:6px 0}.sig div{flex:1}.row input[type=range]{flex:1;max-width:420px}
textarea{font:inherit;color:inherit;width:100%;min-height:70px;padding:9px 14px;border-radius:8px;border:1px solid var(--line);background:var(--card)}
.day{padding:6px 11px}
#drop.over{outline:2px dashed var(--accent)}
#login{max-width:340px;margin:18vh auto;padding:0 16px}
@media(max-width:700px){#app{display:block}aside{width:auto;flex-direction:row;flex-wrap:wrap;border-right:0}aside b{width:100%;padding-bottom:4px}main{padding:16px}.hide{display:none}}
</style></head><body>
<form id="login" hidden><h1>MlServer</h1><p>Scrivi la chiave mostrata sul telefono.</p>
<input id="key" autocomplete="off" autocapitalize="none"> <button class="primary">Entra</button><p id="bad"></p></form>
<div id="app" hidden>
<aside><b>MlServer</b>
<button data-v="home" class="on">Panoramica</button><button data-v="info">Dettagli</button>
<button data-v="net">Rete</button><button data-v="files">File</button><button id="photos">Foto e galleria</button><button data-v="server">Server</button><button data-v="camera">Camera</button><button data-v="cmd">Comandi</button><button data-v="sensors">Sensori</button><button data-v="apps">App</button><button data-v="screen">Schermo</button><button data-v="guard">Sorveglianza</button><button id="out">Esci</button></aside>
<main><h1 id="title">Panoramica</h1><p class="sub"><span id="phone"></span> <span id="status"></span></p>
<section id="home"><div class="bar"><button id="ring" class="primary">Fai suonare</button><button id="stop">Ferma</button>
<a class="b" id="map" target="_blank" rel="noreferrer" hidden>Apri la mappa</a></div>
<div class="card banner"><span class="dot" id="sdot"></span><b id="stitle"></b><span class="muted" id="snote"></span></div>
<div class="card" id="signal" hidden></div><div class="grid" id="tiles"></div><h3>Raggiungi questo telefono</h3><div class="card" id="reach"></div>
<h3>Servizi</h3><div class="card" id="services"></div><div id="alerts"></div></section>
<section id="info" hidden></section>
<section id="apps" hidden><div class="bar"><button id="apk" class="primary">Installa un APK</button><input type="file" id="apkfile" accept=".apk" hidden><button id="applist">Aggiorna elenco</button><input id="appsearch" placeholder="Cerca un’app"></div>
<p class="muted" id="appnote"></p><table><tbody id="appbody"></tbody></table><div id="usage"></div></section>
<section id="screen" hidden><div class="bar"><button id="fullon" class="primary">Tutto schermo</button></div><div class="bar"><button data-wake="1" id="wake">Accendi</button><button data-k="back">Indietro</button><button data-k="home">Home</button><button data-k="recents">Recenti</button><button data-k="notifications">Notifiche</button><button data-cmd="screen/fast?on=1">Più fotogrammi</button><button data-cmd="screen/fast?on=0">Normale</button></div>
<div class="bar"><input id="typed" placeholder="Testo da scrivere"><button id="typego">Scrivi nel campo</button></div><p class="muted" id="screennote">Clicca per toccare, trascina per scorrere.</p>
<img id="shot" alt="" draggable="false" style="max-width:100%;max-height:75vh;touch-action:none;border:1px solid var(--line);border-radius:12px" hidden>
<button id="fab" title="Opzioni" hidden>☰</button><div id="fabmenu" class="card" hidden>
<h2>Tasti</h2><div class="bar"><button data-k="back">Indietro</button><button data-k="home">Home</button><button data-k="recents">Recenti</button><button data-k="notifications">Notifiche</button><button data-k="quick">Impostazioni rapide</button><button data-k="power">Menu spegni</button></div>
<h2>Strumenti</h2><div class="bar"><button data-cmd="screen/fast?on=1">Più fotogrammi</button><button data-cmd="screen/fast?on=0">Schermo normale</button><button id="fwake">Accendi schermo</button><button data-k="lock">Blocca</button><button id="ftext">Scrivi testo</button><button id="fsave">Salva schermata</button><button data-cmd="cmd/torch?on=1">Torcia sì</button><button data-cmd="cmd/torch?on=0">Torcia no</button><button data-cmd="ring">Fai suonare</button><button data-cmd="stop">Ferma suono</button></div>
<button id="fulloff" class="primary">Esci da tutto schermo</button></div></section>
<section id="guard" hidden><p class="muted" id="guardnote"></p><div class="card">
<label class="row"><span>Movimento (fotocamera)</span><input type="checkbox" id="gmotion"></label><label class="row"><span>Rumore (microfono)</span><input type="checkbox" id="gnoise"></label>
<div class="row"><span>Sensibilità</span><select id="gsens"><option value="0">Bassa</option><option value="1">Media</option><option value="2">Alta</option></select></div>
<div class="row"><span>Fotocamera</span><select id="gcam"></select></div></div>
<div class="card"><h2>Foto del movimento</h2><img id="gphoto" alt="" style="max-width:100%" hidden><div id="gphotos" class="bar"></div><button id="gclear">Cancella le foto</button></div></section>
<section id="files" hidden>
<div class="bar"><button id="up">Su</button><span id="path"></span><span class="muted" id="free"></span></div>
<div class="bar"><button id="space">Analizza spazio</button><button id="mkdir">Nuova cartella</button><button id="pickDir">Carica cartella</button><button id="pick" class="primary">Carica file</button>
<input type="file" id="file" multiple hidden><input type="file" id="folder" webkitdirectory hidden></div>
<p id="progress"></p><div id="spacebox" class="grid"></div>
<div id="drop"><table><thead><tr><th>Nome</th><th class="hide">Dimensione</th><th class="hide">Modificato</th><th></th></tr></thead><tbody id="list"></tbody></table></div>
<p class="muted">Trascina qui i file per caricarli. Le cartelle si scaricano in zip.</p></section>
<section id="camera" hidden><div class="bar"><select id="cams"></select><button id="watch" class="primary">Guarda</button></div>
<p id="camstate" class="muted"></p><canvas id="view" style="max-width:100%;max-height:75vh;border-radius:12px" hidden></canvas>
<div class="card" id="camtools">
<div class="row"><span>Zoom</span><input type="range" id="zoom" min="1" max="1" step="0.1" value="1"></div>
<div class="row"><span>Esposizione</span><input type="range" id="ev" min="0" max="0" value="0"></div>
<div class="row"><span>Fuoco</span><select id="fmode"><option value="auto">Automatico</option><option value="manual">Manuale</option></select></div>
<div class="row"><span>Lontano ↔ vicino</span><input type="range" id="focus" min="0" max="1" step="0.02" value="0"></div>
<div class="row"><span>Saturazione</span><input type="range" id="sat" min="0" max="2" step="0.05" value="1"></div>
<div class="row"><span>Contrasto</span><input type="range" id="con" min="0.5" max="2" step="0.05" value="1"></div>
<div class="bar"><button id="ctorch">Accendi torcia</button><button id="rot">Ruota</button><button id="reset">Ripristina</button></div></div></section>
<section id="cmd" hidden><p id="cmdstate" class="muted"></p>
<div class="bar"><button id="cring">Fai suonare</button><button id="cstop">Ferma suono</button><button id="vibrate">Vibra</button><button id="torch">Accendi torcia</button><button id="dnd">Non disturbare</button><button id="cwake">Accendi schermo</button><button id="clock">Spegni schermo</button></div>
<div class="grid"><div class="card"><h2>Suoneria</h2><div class="bar"><button data-ringer="normal">Suona</button><button data-ringer="vibrate">Vibra</button><button data-ringer="silent">Muto</button></div><button id="gpolicy" hidden>Apri il permesso sul telefono</button></div>
<div class="card"><h2>Musica</h2><div class="bar"><button data-media="previous">Precedente</button><button id="play" class="primary">Riproduci</button><button data-media="next">Successiva</button></div></div></div>
<div class="card" id="volumes"></div>
<div class="card"><h2>Schermo e luce</h2><p><b id="lux"></b> <span class="muted" id="luxname"></span></p><button id="gwrite" hidden>Apri il permesso sul telefono</button>
<div id="display"><div class="row"><span>Luminosità</span><input type="range" id="bright" min="0" max="100"></div><label class="row"><span>Luminosità automatica</span><input type="checkbox" id="autob"></label>
<div class="row"><span>Lo schermo si spegne dopo</span><select id="timeout"><option value="15">15 secondi</option><option value="30">30 secondi</option><option value="60">1 minuto</option><option value="120">2 minuti</option><option value="300">5 minuti</option><option value="600">10 minuti</option><option value="1800">30 minuti</option></select></div></div></div>
<div class="card"><h2>Appunti e link</h2><textarea id="share" placeholder="Link o testo"></textarea><div class="bar" style="margin-top:8px"><button id="toclip">Manda negli appunti</button><button id="fromclip">Leggi gli appunti del telefono</button><button id="openlink" class="primary">Apri il link</button></div></div>
<div class="card"><h2>Comandi programmati</h2><div id="plans"></div><div class="bar" id="pdays"></div><div class="bar"><input type="time" id="ptime" value="23:00"><select id="pcmd"></select><input type="number" id="pvalue" min="0" max="100" value="50" style="width:90px" hidden><input id="ptext" placeholder="Messaggio" maxlength="200" hidden><button id="padd" class="primary">Aggiungi</button></div></div>
<div class="card"><h2>Messaggio sul telefono</h2><div class="bar"><input id="msg" style="flex:1;min-width:200px" maxlength="500">
<label><input type="checkbox" id="speak"> leggi ad alta voce</label><label><input type="checkbox" id="big"> a tutto schermo</label><button id="send" class="primary">Invia</button></div></div>
<div class="card"><h2>App sul telefono</h2><button id="update">Aggiorna il telefono</button> <span class="muted" id="upstate"></span></div>
<div class="card"><h2>Microfono</h2><button id="listen">Ascolta</button> <span class="muted" id="micstate"></span></div></section>
<section id="sensors" hidden><p class="muted" id="sensnote"></p><div class="grid" id="senslist"></div></section>
<section id="net" hidden><div class="card"><h2>Prove di rete</h2><div class="bar"><input id="host" value="8.8.8.8"><button id="ping">Ping</button><button id="nettest">Test Internet</button><button id="speed">Velocità (circa 10 MB)</button></div><pre id="netresult"></pre></div><div id="netinfo" class="grid"></div><div id="nethistory"></div></section>
<section id="server" hidden><div class="bar"><button id="restart" class="primary">Riavvia il servizio</button><button id="report">Scarica il rapporto</button><span class="muted" id="servernote"></span></div>
<div id="serverinfo" class="grid"></div><div class="card" id="alertset"></div><div id="logs"></div></section>
<div id="preview" hidden><div class="bar"><button id="closepreview">Chiudi</button><b id="previewname"></b></div><div id="previewbody"></div></div>
</main></div>
<script>
var el=function(i){return document.getElementById(i)};
var key='',cwd='';try{key=localStorage.getItem('key')||''}catch(e){}
function cookie(){document.cookie='mlc='+key+';path=/;SameSite=Strict'+(key?'':';max-age=0')}
function save(v){key=v;try{localStorage.setItem('key',v)}catch(e){}cookie()}
function node(tag,text,cls){var n=document.createElement(tag);if(text!=null)n.textContent=text;if(cls)n.className=cls;return n}
function card(title,rows){var c=node('div',null,'card');c.appendChild(node('h2',title));
  rows.forEach(function(r){var d=node('div',null,'row');if(r[1].length<=60)d.appendChild(node('span',r[0],'muted'));d.appendChild(node('span',r[1]));c.appendChild(d)});return c}
function spark(series,fixed){
  var ns='http://www.w3.org/2000/svg',svg=document.createElementNS(ns,'svg');svg.setAttribute('viewBox','0 0 100 40');svg.setAttribute('preserveAspectRatio','none');
  var max=fixed||1;if(!fixed)series.forEach(function(a){a.forEach(function(v){if(v>max)max=v})});
  series.forEach(function(a){if(a.length<2)return;
    var pts=a.map(function(v,i){return (100*i/(a.length-1)).toFixed(1)+','+(39-38*v/max).toFixed(1)}).join(' ');
    var area=document.createElementNS(ns,'polygon');area.setAttribute('points','0,40 '+pts+' 100,40');area.setAttribute('style','fill:var(--accent);opacity:.18');svg.appendChild(area);
    var line=document.createElementNS(ns,'polyline');line.setAttribute('points',pts);line.setAttribute('style','fill:none;stroke:var(--accent);stroke-width:1.5;vector-effect:non-scaling-stroke');svg.appendChild(line)});
  return svg}
function show(on){el('app').hidden=!on;el('login').hidden=on}
function logout(msg){screening++;sensing++;unwatch();unlisten();save('');show(false);el('bad').textContent=msg||''}
function api(method,url,body){return fetch(url,{method:method,headers:{'X-Key':key},body:body}).then(function(r){
  if(r.status===401){logout('Chiave errata');throw new Error('Chiave errata')}
  if(!r.ok)return r.text().then(function(t){throw new Error(t)});
  return r})}
function bars(n){var b=node('span',null,'bars');for(var i=1;i<=4;i++){var x=node('i',null,i<=n?'on':'');x.style.height=(i*25)+'%';b.appendChild(x)}return b}
function sigrow(n,title,note,used){var r=node('div',null,'sig'),d=node('div');r.appendChild(bars(n));d.appendChild(node('b',title));d.appendChild(node('div',note,'muted'));r.appendChild(d);if(used)r.appendChild(node('span','In uso','chip'));return r}
function signal(s){var box=el('signal');box.hidden=!s;box.textContent='';if(!s)return;
  if(s.bars<0)box.appendChild(sigrow(0,'Rete mobile','Nessun segnale o SIM assente'));
  else box.appendChild(sigrow(s.bars,[s.kind,s.operator].filter(Boolean).join(' · '),[s.bars+' tacche su 4',s.dbm?s.dbm+' dBm':'',s.roaming?'roaming':''].filter(Boolean).join(' · '),s.used==='mobile'));
  if(s.wifi)box.appendChild(sigrow(s.wifi.bars,'Wi-Fi'+(s.wifi.name?' · '+s.wifi.name:''),s.wifi.bars+' tacche su 4 · '+s.wifi.dbm+' dBm · '+s.wifi.speed+' Mbit/s',s.used==='wifi'))}
function load(){
  if(!key){show(false);return}
  api('GET','/api/info').then(function(r){return r.json()}).then(function(d){
    show(true);cookie();el('phone').textContent=d.phone;el('status').textContent='· aggiornato alle '+new Date().toLocaleTimeString('it-IT');
    el('tiles').textContent='';
    d.tiles.forEach(function(t){var c=node('div',null,'card');c.appendChild(node('h2',t.title));
      var v=node('div',t.value,'big');v.appendChild(node('small',t.unit));c.appendChild(v);
      if(t.spark){c.appendChild(spark(t.spark,t.max))}else{var m=node('div',null,'meter'),i=node('i');i.style.width=t.percent+'%';if(t.warn)i.style.background='var(--warn)';m.appendChild(i);c.appendChild(m)}
      c.appendChild(node('div',t.note,'muted'));el('tiles').appendChild(c)});
    signal(d.signal);
    el('sdot').className=d.status.ok?'dot':'dot warn';el('stitle').textContent=d.status.title;el('snote').textContent=d.status.note;
    el('reach').textContent='';d.addresses.forEach(function(x){el('reach').appendChild(node('span',x,'chip'))});
    el('reach').appendChild(node('span','Pannello sulla porta '+d.port,'muted'));
    el('services').textContent='';d.services.forEach(function(x){var r=node('div',null,'svc');
      r.appendChild(node('span',null,x.problem?'dot warn':x.on?'dot':'dot off'));r.appendChild(node('span',x.name));r.appendChild(node('span',x.state,'muted'));el('services').appendChild(r)});
    var a=d.alerts.slice().reverse().slice(0,10).map(function(x){return [new Date(x.time).toLocaleString('it-IT'),x.text]});
    el('alerts').textContent='';el('alerts').appendChild(card('Avvisi',a.length?a:[['','Nessun avviso']]));
    el('info').textContent='';el('usage').textContent='';
    d.sections.forEach(function(s){var apps=s.title.indexOf('App')===0||s.title.indexOf('Utilizzo')===0;el(apps?'usage':'info').appendChild(card(s.title,s.rows))});
    el('map').hidden=!d.map;if(d.map)el('map').href=d.map
  }).catch(function(){el('status').textContent='· telefono non raggiungibile'})}
function q(p){return '?path='+encodeURIComponent(p)}
function join(a,b){return a?a+'/'+b:b}
function size(n){var u=['B','KB','MB','GB'],i=0;while(n>=1000&&i<3){n/=1000;i++}return (i?n.toFixed(1):n)+' '+u[i]}
function fail(e){el('progress').textContent=e.message}
function files(){
  api('GET','/api/files'+q(cwd)).then(function(r){return r.json()}).then(function(d){
    el('path').textContent='/'+cwd;el('free').textContent=size(d.free)+' liberi';el('list').textContent='';
    d.entries.forEach(function(f){
      var p=join(cwd,f.name),tr=node('tr'),n=node('td',(f.dir?'📁 ':'📄 ')+f.name,'name'),act=node('td',null,'act');
      if(f.dir)n.onclick=function(){cwd=p;el('progress').textContent='';files()};else n.onclick=function(){preview(p,f)};
      var dl=node('a','Scarica','b');dl.href='/api/files/download'+q(p);act.appendChild(dl);
      var mv=node('button','Rinomina');mv.onclick=function(){var v=prompt('Nuovo nome o percorso',p);
        if(v&&v!==p)api('POST','/api/files/move'+q(p)+'&to='+encodeURIComponent(v)).then(files).catch(fail)};act.appendChild(mv);
      var rm=node('button','Elimina');rm.onclick=function(){if(confirm('Eliminare '+f.name+(f.dir?' e tutto il contenuto':'')+'?'))api('DELETE','/api/files'+q(p)).then(files).catch(fail)};act.appendChild(rm);
      tr.appendChild(n);tr.appendChild(node('td',f.dir?'':size(f.size),'hide'));tr.appendChild(node('td',new Date(f.modified).toLocaleString('it-IT'),'hide'));tr.appendChild(act);el('list').appendChild(tr)})
  }).catch(fail)}
function upload(list){
  var all=Array.prototype.slice.call(list),dir=cwd,done=0;
  function next(){
    if(done>=all.length){el('progress').textContent='Caricati '+done+' file';files();return}
    var f=all[done];el('progress').textContent='Carico '+(done+1)+' di '+all.length+': '+f.name;
    api('PUT','/api/files'+q(join(dir,f.webkitRelativePath||f.name)),f).then(function(){done++;next()}).catch(fail)}
  next()}
var watching=0;
function unwatch(){watching++;setcamtorch(false);el('watch').textContent='Guarda';el('view').hidden=true}
function frame(run){
  if(run!==watching)return;
  if(document.hidden){setTimeout(function(){frame(run)},1000);return}
  api('GET','/api/camera/frame?id='+encodeURIComponent(el('cams').value)+'&zoom='+el('zoom').value+'&ev='+el('ev').value+'&focus='+(el('fmode').value==='manual'?el('focus').value:-1)+'&torch='+(camtorch?1:0)).then(function(r){return r.blob()}).then(createImageBitmap).then(function(pic){
    if(run!==watching)return;draw(pic);el('view').hidden=false;el('camstate').textContent='';setTimeout(function(){frame(run)},20)
  }).catch(function(e){if(run===watching){el('camstate').textContent=e.message;setTimeout(function(){frame(run)},2000)}})}
var turn=0,lenses=[],last=null,camtorch=false;
function setcamtorch(on){camtorch=on;el('ctorch').textContent=on?'Spegni torcia':'Accendi torcia';el('ctorch').className=on?'on':''}
el('ctorch').onclick=function(){setcamtorch(!camtorch)};
function draw(pic){var c=el('view'),side=turn%180!==0;last=pic;c.width=side?pic.height:pic.width;c.height=side?pic.width:pic.height;
  var g=c.getContext('2d');g.translate(c.width/2,c.height/2);g.rotate(turn*Math.PI/180);g.drawImage(pic,-pic.width/2,-pic.height/2);colors()}
function colors(){el('view').style.filter='saturate('+el('sat').value+') contrast('+el('con').value+')'}
function lens(){var l=lenses.filter(function(x){return x.id===el('cams').value})[0]||{};
  el('zoom').max=l.zoom||1;el('zoom').value=1;el('ev').min=l.evMin||0;el('ev').max=l.evMax||0;el('ev').value=0;el('fmode').value='auto';el('focus').value=0;el('fmode').disabled=el('focus').disabled=!l.focus;setcamtorch(false);el('ctorch').hidden=!l.torch}
el('sat').oninput=colors;el('con').oninput=colors;
el('rot').onclick=function(){turn=(turn+90)%360;if(last)draw(last)};
el('reset').onclick=function(){turn=0;el('sat').value=1;el('con').value=1;lens();colors();if(last)draw(last)};
function cameras(){el('camstate').textContent='';
  api('GET','/api/camera/list').then(function(r){return r.json()}).then(function(list){el('cams').textContent='';
    list.forEach(function(c){var o=node('option',c.name);o.value=c.id;el('cams').appendChild(o)});lenses=list;lens()
  }).catch(function(e){el('camstate').textContent=e.message})}
el('watch').onclick=function(){if(el('watch').textContent==='Ferma'){unwatch();return}watching++;el('watch').textContent='Ferma';frame(watching)};
el('cams').onchange=function(){lens();if(el('watch').textContent==='Ferma'){watching++;frame(watching)}};
var audio=null,abort=null,torchOn=false;
function cmdfail(e){el('cmdstate').textContent=e.message}
function post(url){return api('POST',url).then(function(){el('cmdstate').textContent='Fatto';commands()}).catch(cmdfail)}
var music=false,dndOn=false;
function luxname(x){return x<1?'Buio':x<50?'Luce fioca':x<300?'Luce da interni':x<1000?'Stanza luminosa':x<10000?'Luce del giorno':'Sole'}
function extras(s){
  Array.prototype.forEach.call(document.querySelectorAll('[data-ringer]'),function(b){b.className=b.dataset.ringer===s.ringer?'on':''});
  dndOn=s.dnd;el('dnd').className=dndOn?'on':'';el('gpolicy').hidden=s.policy;
  music=s.music;el('play').textContent=music?'Pausa':'Riproduci';
  el('lux').textContent=s.light==null?'':Math.round(s.light)+' lux';el('luxname').textContent=s.light==null?'Il sensore di luce non risponde':luxname(s.light);
  el('gwrite').hidden=s.write;el('display').hidden=!s.write}
function commands(quiet){api('GET','/api/cmd/state').then(function(r){return r.json()}).then(function(s){
  extras(s);if(quiet)return;
  el('bright').value=s.brightness;el('autob').checked=s.autoBrightness;el('timeout').value=s.timeout;
  torchOn=s.torch;el('torch').textContent=torchOn?'Spegni torcia':'Accendi torcia';
  var box=el('volumes');box.textContent='';box.appendChild(node('h2','Volume'));
  s.volumes.forEach(function(v){var row=node('div',null,'row'),input=node('input');input.type='range';input.min=0;input.max=v.max;input.value=v.value;
    input.onchange=function(){post('/api/cmd/volume?stream='+v.id+'&value='+input.value)};
    row.appendChild(node('span',v.name));row.appendChild(input);box.appendChild(row)})}).catch(cmdfail)}
function say(url,body){return api('POST',url,body).then(function(r){return r.text()}).then(function(t){el('cmdstate').textContent=t==='ok'?'Fatto':t;commands()}).catch(cmdfail)}
Array.prototype.forEach.call(document.querySelectorAll('[data-ringer]'),function(b){b.onclick=function(){say('/api/cmd/ringer?mode='+b.dataset.ringer)}});
Array.prototype.forEach.call(document.querySelectorAll('[data-media]'),function(b){b.onclick=function(){say('/api/cmd/media?k='+b.dataset.media)}});
el('play').onclick=function(){say('/api/cmd/media?k='+(music?'pause':'play'))};
el('dnd').onclick=function(){say('/api/cmd/dnd?on='+(dndOn?0:1))};
el('gpolicy').onclick=function(){say('/api/cmd/grant?what=policy')};el('gwrite').onclick=function(){say('/api/cmd/grant?what=write')};
el('cring').onclick=function(){say('/api/ring')};el('cstop').onclick=function(){say('/api/stop')};
el('cwake').onclick=function(){say('/api/screen/wake')};el('clock').onclick=function(){say('/api/screen/key?k=lock')};
el('bright').onchange=function(){say('/api/cmd/brightness?value='+el('bright').value)};
el('autob').onchange=function(){say('/api/cmd/brightness?auto='+(el('autob').checked?1:0))};
el('timeout').onchange=function(){say('/api/cmd/timeout?s='+el('timeout').value)};
el('toclip').onclick=function(){if(el('share').value)say('/api/cmd/clipboard',el('share').value)};
el('fromclip').onclick=function(){el('cmdstate').textContent='Leggo gli appunti…';api('GET','/api/cmd/clipboard').then(function(r){return r.text()}).then(function(t){el('share').value=t;el('cmdstate').textContent='Appunti del telefono letti'}).catch(cmdfail)};
el('openlink').onclick=function(){var t=el('share').value.trim();if(t)say('/api/cmd/open?url='+encodeURIComponent(t))};
var actions=[['Suona','ringer?mode=normal'],['Vibrazione','ringer?mode=vibrate'],['Muto','ringer?mode=silent'],['Non disturbare sì','dnd?on=1'],['Non disturbare no','dnd?on=0'],['Volume musica','volume?stream=music&value='],['Luminosità','brightness?value='],['Musica: riproduci','media?k=play'],['Musica: pausa','media?k=pause'],['Torcia sì','torch?on=1'],['Torcia no','torch?on=0'],['Vibra','vibrate'],['Messaggio a voce','message?speak=1&text=']];
actions.forEach(function(a,i){var o=node('option',a[0]);o.value=i;el('pcmd').appendChild(o)});el('pcmd').value=2;
var days='1234567';
'LMMGVSD'.split('').forEach(function(x,i){var d=String(i+1),b=node('button',x,'day on');b.onclick=function(){days=days.indexOf(d)>=0?days.replace(d,''):(days+d).split('').sort().join('');b.className='day'+(days.indexOf(d)>=0?' on':'')};el('pdays').appendChild(b)});
el('pcmd').onchange=function(){var c=actions[el('pcmd').value][1];el('pvalue').hidden=c.slice(-6)!=='value=';el('ptext').hidden=c.slice(-5)!=='text='};
function daytext(d){return d==='1234567'?'ogni giorno':d==='12345'?'dal lunedì al venerdì':d==='67'?'sabato e domenica':d.split('').map(function(x){return ['lun','mar','mer','gio','ven','sab','dom'][x-1]}).join(', ')}
function plans(){json('/api/cmd/plans').then(function(list){var box=el('plans');box.textContent='';if(!list.length)box.appendChild(node('p','Ancora nessuno. Funzionano finché MlServer è acceso.','muted'));
  list.sort(function(a,b){return a.time<b.time?-1:1}).forEach(function(p){var r=node('div',null,'svc'),i=node('input'),x=node('button','Elimina');i.type='checkbox';i.checked=p.on;
    i.onchange=function(){api('POST','/api/cmd/plans/set?id='+p.id+'&on='+(i.checked?1:0)).then(plans).catch(cmdfail)};
    x.onclick=function(){api('POST','/api/cmd/plans/delete?id='+p.id).then(plans).catch(cmdfail)};
    r.appendChild(node('b',p.time));r.appendChild(node('span',p.name+' · '+daytext(p.days)));r.appendChild(i);r.appendChild(x);box.appendChild(r)})}).catch(cmdfail)}
el('padd').onclick=function(){var a=actions[el('pcmd').value],c=a[1],n=a[0],v=Math.max(0,Math.min(100,+el('pvalue').value||0));if(!days||!el('ptime').value)return;
  if(c.slice(-6)==='value='){n+=' '+v+'%';c+=c.indexOf('volume')===0?Math.round(v*15/100):v}
  if(c.slice(-5)==='text='){var t=el('ptext').value.trim();if(!t)return;n='Messaggio: '+t.slice(0,40);c+=encodeURIComponent(t)}
  api('POST','/api/cmd/plans/add?time='+encodeURIComponent(el('ptime').value)+'&days='+days+'&cmd='+encodeURIComponent(c)+'&name='+encodeURIComponent(n)).then(plans).catch(cmdfail)};
var kinds={5:['Luce','lux'],8:['Prossimità','cm'],6:['Pressione','hPa'],13:['Temperatura dell’aria','°C'],12:['Umidità','%'],1:['Accelerometro','m/s²',1],10:['Accelerazione senza gravità','m/s²',1],4:['Giroscopio','rad/s',1],9:['Gravità','m/s²',1],2:['Campo magnetico','µT',1],11:['Inclinazione','°',2],15:['Rotazione per giochi','°',2],20:['Rotazione geomagnetica','°',2],3:['Orientamento','°'],36:['Angolo della cerniera','°'],19:['Contapassi','passi'],18:['Rilevatore di passi',''],21:['Battito','bpm'],17:['Movimento significativo','']};
var winds=['Nord','Nord-est','Est','Sud-est','Sud','Sud-ovest','Ovest','Nord-ovest'];
function heading(v){var x=v[0],y=v[1],z=v[2],w=v.length>3?v[3]:Math.sqrt(Math.max(0,1-x*x-y*y-z*z));return (Math.atan2(2*x*y-2*z*w,1-2*x*x-2*z*z)*180/Math.PI+360)%360}
function num(x,d){return x.toLocaleString('it-IT',{maximumFractionDigits:d})}
var sensing=0,past={};
function sensors(run){if(run!==sensing)return;if(document.hidden){setTimeout(function(){sensors(run)},1000);return}
  json('/api/sensors').then(function(d){if(run!==sensing)return;el('sensnote').textContent='';var box=el('senslist');box.textContent='';
    d.sensors.sort(function(a,b){return (kinds[a.type]?0:1)-(kinds[b.type]?0:1)}).forEach(function(s){var k=kinds[s.type]||[s.name,''],v=s.values,big='—',sub='',main=null;
      if(s.state==='denied')sub='Serve un permesso in MlServer';else if(s.state==='once')sub='Avvisa una volta sola, senza un valore';else if(!v.length)sub='In attesa di un segnale';
      else if(k[2]===2&&v.length>2){var h=heading(v);big=Math.round(h)%360+'°';sub=winds[Math.floor((h+22.5)/45)%8]}
      else if(k[2]===1){main=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);big=num(main,2);sub='X '+num(v[0],2)+'  Y '+num(v[1],2)+'  Z '+num(v[2],2)}
      else if(kinds[s.type]){main=v[0];big=num(v[0],1);if(s.type===5)sub=luxname(v[0]);if(s.type===6)sub='Altitudine stimata '+Math.round(44330*(1-Math.pow(v[0]/1013.25,1/5.255)))+' m'}
      else{big='';sub=v.slice(0,6).map(function(x){return num(x,2)}).join('  ')}
      var c=node('div',null,'card');c.appendChild(node('h2',k[0]));var b=node('div',big,'big');if(big!=='—'&&k[1]&&k[2]!==2)b.appendChild(node('small',k[1]));c.appendChild(b);
      if(main!==null){var p=past[s.type]=(past[s.type]||[]).concat(main).slice(-60),low=Math.min.apply(null,p);c.appendChild(spark([p.map(function(x){return x-low})],Math.max.apply(null,p)-low||1))}
      c.appendChild(node('div',sub,'muted'));box.appendChild(c)});
    setTimeout(function(){sensors(run)},700)}).catch(function(e){if(run===sensing){el('sensnote').textContent=e.message;setTimeout(function(){sensors(run)},3000)}})}
function upstate(){return api('GET','/api/cmd/update').then(function(r){return r.json()}).then(function(u){
  el('upstate').textContent='Versione '+u.version+'. '+u.message}).catch(function(){el('upstate').textContent='Telefono non raggiungibile: forse si sta riavviando…'})}
el('update').onclick=function(){api('POST','/api/cmd/update').then(function(){var n=0,t=setInterval(function(){upstate();if(++n>60)clearInterval(t)},3000)}).catch(function(e){el('upstate').textContent=e.message})};
function unlisten(){if(abort)abort.abort();abort=null;if(audio)audio.close();audio=null;el('listen').textContent='Ascolta'}
function listen(){
  audio=new (window.AudioContext||window.webkitAudioContext)();abort=new AbortController();
  var ctx=audio,next=0,rest=new Uint8Array(0);el('listen').textContent='Ferma';el('micstate').textContent='';
  fetch('/api/mic',{headers:{'X-Key':key},signal:abort.signal}).then(function(r){
    if(!r.ok)return r.text().then(function(t){throw new Error(t)});
    var reader=r.body.getReader();
    function read(){return reader.read().then(function(x){
      if(x.done||ctx!==audio){if(ctx===audio)unlisten();return}
      var all=new Uint8Array(rest.length+x.value.length);all.set(rest);all.set(x.value,rest.length);
      var n=Math.floor(all.length/2);rest=all.slice(n*2);
      if(n){var buf=ctx.createBuffer(1,n,16000),data=buf.getChannelData(0),view=new DataView(all.buffer);
        for(var i=0;i<n;i++)data[i]=view.getInt16(i*2,true)/32768;
        var src=ctx.createBufferSource();src.buffer=buf;src.connect(ctx.destination);
        if(next<ctx.currentTime||next>ctx.currentTime+1)next=ctx.currentTime+0.1;src.start(next);next+=buf.duration}
      return read()})}
    return read()}).catch(function(e){if(ctx===audio){el('micstate').textContent=e.message;unlisten()}})}
function json(url){return api('GET',url).then(function(r){return r.json()})}
function when(list){return list.slice().reverse().slice(0,40).map(function(x){return [new Date(x.time).toLocaleString('it-IT')+(x.ip?' · '+x.ip:''),x.text]})}
function journal(box,title,list){var rows=when(list);box.appendChild(card(title,rows.length?rows:[['','Ancora niente']]))}
function cards(box,sections){box.textContent='';sections.forEach(function(s){box.appendChild(card(s.title,s.rows))})}
function net(){json('/api/net').then(function(d){cards(el('netinfo'),d.sections);el('nethistory').textContent='';journal(el('nethistory'),'Cronologia disconnessioni',d.history)}).catch(function(e){el('netresult').textContent=e.message})}
function test(url){el('netresult').textContent='Attendi…';api('POST',url).then(function(r){return r.text()}).then(function(t){el('netresult').textContent=t;net()}).catch(function(e){el('netresult').textContent=e.message})}
el('ping').onclick=function(){test('/api/net/ping?host='+encodeURIComponent(el('host').value.trim()))};
el('nettest').onclick=function(){test('/api/net/test')};el('speed').onclick=function(){test('/api/net/speed')};
function server(){json('/api/server').then(function(d){cards(el('serverinfo'),d.sections);
  var box=el('alertset');box.textContent='';box.appendChild(node('h2','Avvisi automatici'));
  d.alerts.forEach(function(a){var row=node('label',null,'row'),input=node('input');input.type='checkbox';input.checked=a.on;
    input.onchange=function(){api('POST','/api/server/alert?id='+a.id+'&on='+(input.checked?1:0)).then(server)};row.appendChild(node('span',a.name));row.appendChild(input);box.appendChild(row)});
  el('logs').textContent='';journal(el('logs'),'Registro eventi',d.events);journal(el('logs'),'Attività e accessi',d.access)}).catch(function(e){el('servernote').textContent=e.message})}
el('restart').onclick=function(){if(confirm('Riavviare il servizio MlServer?'))api('POST','/api/server/restart').then(function(){el('servernote').textContent='Riavvio in corso…';setTimeout(function(){el('servernote').textContent='';server()},5000)}).catch(function(e){el('servernote').textContent=e.message})};
el('report').onclick=function(){api('GET','/api/server/report').then(function(r){return r.blob()}).then(function(b){
  if(document.body.classList.contains('embed'))return b.text().then(function(t){alert(t)});
  var a=node('a');a.href=URL.createObjectURL(b);a.download='rapporto-mlserver.txt';a.click()}).catch(function(e){el('servernote').textContent=e.message})};
el('space').onclick=function(){el('progress').textContent='Analizzo lo spazio…';json('/api/files/space').then(function(d){el('progress').textContent='';cards(el('spacebox'),d)}).catch(fail)};
var types={jpg:'image/jpeg',jpeg:'image/jpeg',png:'image/png',gif:'image/gif',webp:'image/webp',pdf:'application/pdf',txt:'text',md:'text',log:'text',json:'text',csv:'text',xml:'text',ini:'text',conf:'text'};
function preview(path,f){var type=types[f.name.split('.').pop().toLowerCase()];
  if(!type){el('progress').textContent='Anteprima non disponibile per questo file: usa Scarica';return}
  if(f.size>30e6||(type==='text'&&f.size>500000)){el('progress').textContent='File troppo grande per l’anteprima: usa Scarica';return}
  if(type==='application/pdf'&&document.body.classList.contains('embed')){el('progress').textContent='Nell’app il PDF si apre dopo averlo scaricato';return}
  api('GET','/api/files/download'+q(path)).then(function(r){return r.blob()}).then(function(b){
    var box=el('previewbody');box.textContent='';el('previewname').textContent=f.name;el('preview').hidden=false;
    if(type==='text')return b.text().then(function(t){box.appendChild(node('pre',t))});
    var view=node(type==='application/pdf'?'iframe':'img');view.src=URL.createObjectURL(new Blob([b],{type:type}));box.appendChild(view)}).catch(fail)}
el('closepreview').onclick=function(){el('preview').hidden=true;el('previewbody').textContent=''};
var appData=[];
function appnote(e){el('appnote').textContent=e.message||e}
function appact(action,a){api('POST','/api/apps/'+action+'?package='+encodeURIComponent(a.package)).then(function(r){return r.text()}).then(appnote).catch(appnote)}
function drawapps(){var f=el('appsearch').value.toLowerCase(),body=el('appbody');body.textContent='';
  appData.filter(function(a){return a.name.toLowerCase().indexOf(f)>=0}).forEach(function(a){var tr=node('tr'),n=node('td',a.name,'name'),act=node('td',null,'act');
    n.appendChild(node('div',[a.version,a.size,a.cache&&'cache '+a.cache].filter(Boolean).join(' · '),'muted'));
    [['open','Apri',a.launch],['info','Cache e dati',true],['uninstall','Disinstalla',!a.system]].forEach(function(x){if(!x[2])return;var b=node('button',x[1]);b.onclick=function(){appact(x[0],a)};act.appendChild(b)});
    tr.appendChild(n);tr.appendChild(act);body.appendChild(tr)})}
function applist(){json('/api/apps').then(function(d){appData=d.apps;el('appnote').textContent=d.message;drawapps()}).catch(appnote)}
el('applist').onclick=applist;el('appsearch').oninput=drawapps;el('apk').onclick=function(){el('apkfile').click()};
el('apkfile').onchange=function(e){var f=e.target.files[0];e.target.value='';if(!f)return;appnote('Invio dell’APK…');
  api('POST','/api/apps/install',f).then(function(r){return r.text()}).then(appnote).catch(appnote)};
var screening=0;
function screennote(e){el('screennote').textContent=e.message}
function screen(run){if(run!==screening)return;if(document.hidden){setTimeout(function(){screen(run)},1000);return}
  api('GET','/api/screen/frame').then(function(r){return r.blob()}).then(function(b){if(run!==screening)return;var img=el('shot'),old=img.src;img.src=URL.createObjectURL(b);img.hidden=false;
    if(old.indexOf('blob:')===0)URL.revokeObjectURL(old);setTimeout(function(){screen(run)},30)}).catch(function(e){if(run===screening){screennote(e);setTimeout(function(){screen(run)},2000)}})}
function spost(url){api('POST','/api/screen/'+url).catch(screennote)}
Array.prototype.forEach.call(document.querySelectorAll('[data-k]'),function(b){b.onclick=function(){spost('key?k='+b.dataset.k)}});
el('wake').onclick=function(){spost('wake')};el('typego').onclick=function(){spost('text?t='+encodeURIComponent(el('typed').value))};
var down=null;
function point(e){var r=el('shot').getBoundingClientRect();return {x:(e.clientX-r.left)/r.width,y:(e.clientY-r.top)/r.height,t:Date.now()}}
el('shot').onpointerdown=function(e){e.preventDefault();el('shot').setPointerCapture(e.pointerId);down=point(e)};
el('shot').onpointerup=function(e){if(!down)return;var a=down,b=point(e);down=null;
  if(Math.abs(a.x-b.x)+Math.abs(a.y-b.y)<0.03)spost('tap?x='+b.x+'&y='+b.y+(b.t-a.t>600?'&long=1':''));
  else spost('swipe?x1='+a.x+'&y1='+a.y+'&x2='+b.x+'&y2='+b.y+'&ms='+(b.t-a.t))};
function guardnote(e){el('guardnote').textContent=e.message}
function guard(){json('/api/guard').then(function(d){el('gmotion').checked=d.motion;el('gnoise').checked=d.noise;el('gsens').value=d.sens;
  el('gcam').textContent='';d.cameras.forEach(function(c){var o=node('option',c.name);o.value=c.id;el('gcam').appendChild(o)});el('gcam').value=d.camera;
  var box=el('gphotos');box.textContent='';if(!d.photos.length){el('gphoto').hidden=true;box.appendChild(node('span','Ancora niente','muted'))}
  d.photos.forEach(function(id){var b=node('button',new Date(id).toLocaleString('it-IT'));b.onclick=function(){api('GET','/api/guard/photo?id='+id).then(function(r){return r.blob()}).then(function(x){el('gphoto').src=URL.createObjectURL(x);el('gphoto').hidden=false}).catch(guardnote)};box.appendChild(b)})}).catch(guardnote)}
function gset(query){el('guardnote').textContent='';api('POST','/api/guard/set?'+query).then(guard).catch(function(e){guardnote(e);setTimeout(guard,100)})}
el('gmotion').onchange=function(){gset('motion='+(el('gmotion').checked?1:0))};el('gnoise').onchange=function(){gset('noise='+(el('gnoise').checked?1:0))};
el('gsens').onchange=function(){gset('sens='+el('gsens').value)};el('gcam').onchange=function(){gset('cam='+el('gcam').value)};
el('gclear').onclick=function(){api('POST','/api/guard/clear').then(guard).catch(guardnote)};
function full(on){el('screen').classList.toggle('full',on);el('fab').hidden=!on;el('fabmenu').hidden=true;
  try{if(on&&el('screen').requestFullscreen)el('screen').requestFullscreen().catch(function(){});else if(!on&&document.fullscreenElement)document.exitFullscreen()}catch(e){}}
el('fullon').onclick=function(){full(true)};el('fulloff').onclick=function(){full(false)};
document.addEventListener('fullscreenchange',function(){if(!document.fullscreenElement&&el('screen').classList.contains('full'))full(false)});
var fabfrom=null,fabmoved=false;
el('fab').onpointerdown=function(e){el('fab').setPointerCapture(e.pointerId);fabfrom={x:e.clientX-el('fab').offsetLeft,y:e.clientY-el('fab').offsetTop,sx:e.clientX,sy:e.clientY};fabmoved=false};
el('fab').onpointermove=function(e){if(!fabfrom)return;if(Math.abs(e.clientX-fabfrom.sx)+Math.abs(e.clientY-fabfrom.sy)>8)fabmoved=true;if(!fabmoved)return;
  el('fab').style.left=Math.max(0,Math.min(innerWidth-52,e.clientX-fabfrom.x))+'px';el('fab').style.top=Math.max(0,Math.min(innerHeight-52,e.clientY-fabfrom.y))+'px'};
el('fab').onpointerup=function(){fabfrom=null;if(!fabmoved)el('fabmenu').hidden=!el('fabmenu').hidden};
el('fabmenu').addEventListener('click',function(e){if(e.target.tagName==='BUTTON')el('fabmenu').hidden=true});
el('fwake').onclick=function(){spost('wake')};
el('ftext').onclick=function(){var t=prompt('Testo da scrivere (tocca prima il campo)');if(t!==null)spost('text?t='+encodeURIComponent(t))};
el('fsave').onclick=function(){if(!el('shot').src)return;var a=node('a');a.href=el('shot').src;a.download='schermo.jpg';a.click()};
Array.prototype.forEach.call(document.querySelectorAll('[data-cmd]'),function(b){b.onclick=function(){api('POST','/api/'+b.dataset.cmd).then(function(r){return r.text()}).then(function(t){if(t!=='ok')el('screennote').textContent=t}).catch(screennote)}});
function embed(k){document.body.classList.add('embed');save(k);load();document.querySelector('[data-v=files]').click()}
el('torch').onclick=function(){post('/api/cmd/torch?on='+(torchOn?0:1))};
el('vibrate').onclick=function(){post('/api/cmd/vibrate')};
el('send').onclick=function(){var t=el('msg').value.trim();if(!t)return;
  say('/api/cmd/message?speak='+(el('speak').checked?1:0)+'&full='+(el('big').checked?1:0)+'&text='+encodeURIComponent(t));el('msg').value=''};
el('listen').onclick=function(){if(audio)unlisten();else listen()};
var names={home:'Panoramica',info:'Dettagli',net:'Rete',files:'File',server:'Server',camera:'Camera',cmd:'Comandi',sensors:'Sensori',apps:'App',screen:'Schermo',guard:'Sorveglianza'};
Array.prototype.forEach.call(document.querySelectorAll('[data-v]'),function(b){b.onclick=function(){
  Object.keys(names).forEach(function(v){el(v).hidden=v!==b.dataset.v;document.querySelector('[data-v='+v+']').className=v===b.dataset.v?'on':''});
  el('title').textContent=names[b.dataset.v];if(b.dataset.v==='files')files();unwatch();unlisten();if(b.dataset.v==='camera')cameras();if(b.dataset.v==='cmd'){commands();upstate();plans()}sensing++;if(b.dataset.v==='sensors')sensors(sensing);if(b.dataset.v==='net')net();if(b.dataset.v==='server')server();screening++;if(b.dataset.v==='screen')screen(screening);if(b.dataset.v==='apps')applist();if(b.dataset.v==='guard')guard()}});
el('login').onsubmit=function(e){e.preventDefault();save(el('key').value.trim().toLowerCase());el('bad').textContent='';load()};
el('ring').onclick=function(){api('POST','/api/ring')};el('stop').onclick=function(){api('POST','/api/stop')};
el('out').onclick=function(){logout()};
el('photos').onclick=function(){cookie();location.href='/foto/'};
el('up').onclick=function(){cwd=cwd.split('/').slice(0,-1).join('/');files()};
el('mkdir').onclick=function(){var v=prompt('Nome della cartella');if(v)api('POST','/api/files/mkdir'+q(join(cwd,v))).then(files).catch(fail)};
el('pick').onclick=function(){el('file').click()};el('pickDir').onclick=function(){el('folder').click()};
el('file').onchange=el('folder').onchange=function(e){upload(e.target.files);e.target.value=''};
var drop=el('drop');
drop.ondragover=function(e){e.preventDefault();drop.className='over'};drop.ondragleave=function(){drop.className=''};
drop.ondrop=function(e){e.preventDefault();drop.className='';upload(e.dataTransfer.files)};
load();setInterval(load,5000);setInterval(function(){if(key&&!document.hidden&&!el('cmd').hidden&&!el('app').hidden)commands(true)},5000);
</script></body></html>
"""
