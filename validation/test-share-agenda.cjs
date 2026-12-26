#!/usr/bin/env node
'use strict';
/* Compartir agenda: menús, avisos y textos de cada estado, y las garantías que no se ven en pantalla. */
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'..'),read=f=>fs.readFileSync(path.join(root,f),'utf8');
const main='app/src/main/',java=main+'java/com/jruiz/nexo/';

// Android
const manifest=read(main+'AndroidManifest.xml'),db=read(java+'data/DatabaseHelper.java'),store=read(java+'share/ShareStore.java');
assert.match(manifest,/\.share\.ShareJob"\s+android:permission="android\.permission\.BIND_JOB_SERVICE"/);
assert.doesNotMatch(manifest,/permission\.CAMERA/,'El QR se lee sin permiso de cámara');
assert.match(read('app/proguard-rules.pro'),/-keep public class com\.jruiz\.nexo\.share\.ShareJob/);
assert.match(db,/DB_VERSION = 35;/,'Compartir no cambia el esquema: las copias siguen siendo compatibles');
assert.doesNotMatch(store,/CREATE TABLE (?!IF NOT EXISTS)/);
assert.doesNotMatch(store,/secret/i,'El secreto del móvil no se guarda en la base de datos ni viaja en la copia');
const bridge=read(java+'MainActivity.java'),share=read(main+'assets/share.js'),html=read(main+'assets/index.html');
const used=[...new Set([...share.matchAll(/NexoNative\.(\w+)\(/g),...share.matchAll(/native\(\)\?\.(\w+)\?/g)].map(m=>m[1]))];
assert.ok(used.length>=11);
for(const name of used)assert.match(bridge,new RegExp('@JavascriptInterface public \\w+ '+name+'\\('),'Falta en el puente: '+name);
assert.ok(html.indexOf('src="app.js"')<html.indexOf('src="share.js"'));
assert.match(html,/data-settings-accordion="share"/);
const schema=read('server/compartir/schema.sql');
assert.equal((schema.match(/enable row level security/g)||[]).length,(schema.match(/create table nexo\./g)||[]).length);

// Interfaz
let status={},info={};
const elements={},toasts=[],calls=[];
const context={
  window:{addEventListener(){}},document:{activeElement:null,querySelector:()=>null},state:{screen:'today'},
  NexoNative:{getShareStatus:()=>JSON.stringify(status),getShareInfo:(...a)=>{calls.push(a);return JSON.stringify(info);}},
  parseNative:(raw,fallback)=>{try{return JSON.parse(raw);}catch(_){return fallback;}},
  esc:v=>String(v??'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;'),
  $:s=>elements[s]||null,toast:(...a)=>toasts.push(a[0]),fmtTime:()=>'10:15',fmtDate:()=>'hoy',refreshed:0
};
context.escAttr=context.esc;context.refreshCurrent=()=>{context.refreshed++;};
vm.createContext(context);
vm.runInContext(share,context);
const ui=context.window.NexoShare;
elements['#shareSettings']={innerHTML:'',querySelector:()=>null,querySelectorAll:()=>[]};
const settings=s=>{status=s;ui.render(true);return elements['#shareSettings'].innerHTML;};

status={linked:false};info={};
assert.match(ui.menuHtml(1,0,false),/Compartir con otro Nexo/);
status={linked:true,partner:'<b>Ana</b>',name:'Luis'};
for(const markup of [ui.menuHtml(1,0,false),ui.menuHtml(1,5,true),settings(status)]){
  assert.match(markup,/&lt;b&gt;Ana/);assert.doesNotMatch(markup,/<b>Ana/,'El nombre recibido nunca se interpreta como HTML');
}
assert.match(ui.menuHtml(1,5,true),/data-share-partner="one"/);
assert.doesNotMatch(ui.menuHtml(1,0,false),/data-share-partner="one"/);
info={scope:'all'};
assert.match(ui.menuHtml(1,0,false),/Dejar de compartir/);
assert.match(ui.bannerHtml({id:1}),/Compartida con/);
assert.match(ui.deleteHint({id:1}),/También se borrará/);
info={from:'Ana'};
assert.match(ui.bannerHtml({seriesId:7,recurring:true,occurrenceAt:9}),/Compartida por Ana/);
assert.deepEqual(calls.at(-1),[7,9]);
assert.doesNotMatch(ui.menuHtml(1,0,false),/data-share-(stop|partner)/,'Lo recibido no se vuelve a compartir');
assert.match(ui.deleteHint({id:1}),/Solo se quitará de tu Nexo; Ana la conserva/);
info={};
assert.equal(ui.bannerHtml({id:1}),'');assert.equal(ui.deleteHint({id:1}),'');

assert.match(settings({name:'Luis'}),/Mostrar mi QR[\s\S]*Leer un QR[\s\S]*Escribir un código/);
const waiting=settings({name:'Luis',code:'048291',codeUntil:1,qr:'M0 0h1v1h-1z',qrSize:29});
assert.match(waiting,/048 291/);assert.match(waiting,/viewBox="0 0 29 29"/);
assert.match(settings({recoverable:true,partner:'Ana'}),/¿Este móvil sustituye al anterior\?/);
assert.match(settings({linked:true,partner:'Ana',name:'Luis',offline:true}),/Sin conexión/);

ui.changed({notices:[]});assert.equal(context.refreshed,0,'Sin novedades no se repinta la pantalla');
ui.changed({notices:[{kind:'added',text:'Ana ha compartido una cita: Cena'}]});
assert.equal(context.refreshed,1);assert.equal(toasts.at(-1),'Ana ha compartido una cita: Cena');
ui.result({action:'join',error:'code'});assert.match(toasts.at(-1),/caducado/);

// Solo las recibidas llevan la rayita del calendario.
assert.match(read(main+'assets/app.js'),/item\.shareFrom\?' calendar-item--received':''/);
assert.match(read(main+'assets/calendar-views.js'),/i\.shareFrom\?'<span class="calendar-item--received"/);
console.log('OK: compartir agenda, estados, textos, puente y copias compatibles');
