// Adjuntos de notas y eventos: nada escrito ni adjuntado se pierde, y nada se borra sin preguntar.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {JSDOM} from 'jsdom';

const read=name=>fs.readFileSync('app/src/main/assets/'+name,'utf8');
const app=read('app.js'),start=app.indexOf('function setNoteSaveStatus('),end=app.indexOf('function renderNotesPanel()',start);
assert(start>0&&end>start,'Encontrar el editor de notas');
const before=app.match(/saveNoteBeforeAttaching\(\)\{([\s\S]*?)\n  \},/)[1];

const {window:w}=new JSDOM('<h2 id="modalTitle"></h2><div id="modalBody"></div><div id="confirmModal" class="hidden"></div>',{url:'https://nexo.local/',runScripts:'outside-only',pretendToBeVisual:true});
const d=w.document,calls=[],saved=[],toasts=[],opened=[];
let rows={},confirmation=null,saveWorks=true,nextId=9;
w.state={};
w.$=sel=>d.querySelector(sel);
w.esc=w.escAttr=s=>String(s??'').replace(/[&<>"']/g,c=>'&#'+c.charCodeAt(0)+';');
w.uiIcon=()=>'';w.fmtDate=()=>'hoy';
w.parseNative=(raw,fallback)=>{try{return typeof raw==='string'?JSON.parse(raw):raw??fallback;}catch{return fallback;}};
w.noteSuggestedTitle=text=>String(text||'').trim().split(/\s+/).slice(0,2).join(' ');
w.openModal=(title,html)=>{d.querySelector('#modalTitle').textContent=title;d.querySelector('#modalBody').innerHTML=html;};
w.closeModal=()=>{d.querySelector('#modalBody').innerHTML='';w.state.noteEditor=null;};
w.openItem=id=>opened.push(id);
w.relatedOwnersSectionHtml=()=>'';
w.toast=message=>toasts.push(message);
w.confirmGeneric=(title,text,action)=>{confirmation={title,text,action};};
w.bindRelatedOwners=w.updateFloatingActions=w.refreshNotesSurface=()=>{};
w.NexoNative={
  getItem:()=>'{}',
  autosaveNote:()=>saveWorks,
  saveNote:raw=>{if(!saveWorks)return 0;saved.push(JSON.parse(raw));return nextId;},
  getAttachments:owner=>JSON.stringify(rows[owner]||[]),
  addAttachments:(owner,source)=>calls.push(['add',owner,source]),
  openAttachment:id=>calls.push(['open',id]),shareAttachment:id=>calls.push(['share',id]),exportAttachment:id=>calls.push(['export',id]),
  removeAttachment:id=>{for(const key in rows)rows[key]=rows[key].filter(row=>row.id!==id);return true;},
  claimDraftAttachments:id=>{rows[id]=[...(rows[id]||[]),...(rows[-1]||[])];delete rows[-1];return true;},
  discardDraftAttachments:()=>{delete rows[-1];}
};
w.eval(app.slice(start,end));
w.eval('window.NexoUI={saveNoteBeforeAttaching(){'+before+'}};');
w.eval(read('attachments.js'));

const photo=id=>({id,name:'Foto '+id+'.jpg',photo:true,available:true,size:1000,url:'file:///f'+id+'.jpg',createdAt:1});
const file=(id,name)=>({id,name,photo:false,available:true,size:250000,url:'file:///x',createdAt:1});
const $=sel=>d.querySelector(sel),click=sel=>{assert($(sel),'Falta '+sel);$(sel).click();};
const add=source=>{click('[data-attachment-add]');click('#attachmentSheet [data-choice="'+source+'"]');};
const changed=result=>w.NexoAttachments.changed(JSON.stringify(result));
const reset=()=>{rows={};calls.length=saved.length=toasts.length=opened.length=0;confirmation=null;saveWorks=true;w.localStorage.clear();w.closeModal();};

// Con texto escrito, la nota se guarda antes de abrir la cámara y la foto va a esa nota.
reset();w.openNoteComposer();
$('#noteTitle').value='Caldera';$('#noteBody').value='Pierde presión';
add('camera');
assert.equal(saved.length,1);assert.equal(saved[0].body,'Pierde presión');
assert.deepEqual(calls,[['add',9,'camera']]);
assert($('[data-attachment-add]').disabled,'No se puede pulsar dos veces mientras se añade');
rows[9]=[photo(1)];changed({owner:9,added:1});
assert.equal(d.querySelectorAll('[data-attachment-photo]').length,1);
assert(!$('[data-attachment-add]').disabled);
assert.equal($('#noteBody').value,'Pierde presión');

// Si no se puede guardar, no se abre la cámara: Android podría cerrar Nexo y perder el texto.
reset();saveWorks=false;w.openNoteComposer();$('#noteBody').value='Texto';
add('camera');
assert.deepEqual(calls,[]);assert.match(toasts.at(-1),/No se pudo guardar la nota/);
assert.equal($('#noteBody').value,'Texto');

// Nota nueva que empieza por la foto: hay cambios sin guardar y, al guardar, pasa a la nota con un título.
reset();w.openNoteComposer();
assert(!w.noteHasUnsavedChanges());
add('gallery');assert.deepEqual(calls,[['add',-1,'gallery']]);assert.equal(saved.length,0);
rows[-1]=[photo(1),photo(2)];changed({owner:-1,added:2});
assert.equal(toasts.at(-1),'2 adjuntos guardados');
assert(w.noteHasUnsavedChanges(),'Cerrar con fotos sin guardar debe preguntar');
assert(w.saveNoteEditor());
assert.match(saved[0].title,/^Fotos del \d+ de /);
assert.equal(rows[9].length,2);assert(!rows[-1]);
assert.equal($('[data-attachments]').dataset.attachments,'9');
assert(!w.noteHasUnsavedChanges());

// Los adjuntos de una nota interrumpida siguen ahí al abrir otra nota nueva; descartar los borra.
reset();rows[-1]=[photo(1)];w.openNoteComposer();
assert.equal(d.querySelectorAll('[data-attachment-photo]').length,1);
assert(w.noteHasUnsavedChanges());
w.showNoteUnsavedGuard();click('[data-note-close-discard]');
assert(!rows[-1]);

// Cancelar la cámara no deja el botón bloqueado; un error se explica.
reset();w.openNoteComposer();add('camera');changed({owner:-1,added:0,error:''});
assert(!$('[data-attachment-add]').disabled);assert.equal(toasts.length,0);
changed({owner:-1,added:0,error:'Ocupa más de 25 MB'});assert.equal(toasts.at(-1),'Ocupa más de 25 MB');

// Android recreó Nexo con la cámara abierta: se vuelve al evento.
reset();rows[5]=[photo(1)];changed({owner:5,added:1,reopen:true});
assert.deepEqual(opened,[5]);

// Los nombres de archivo no se interpretan como HTML.
reset();rows[5]=[file(3,'<img src=x onerror=alert(1)>.pdf')];
$('#modalBody').innerHTML=w.NexoAttachments.sectionHtml(5,'Se ven en todas las repeticiones.');
assert.equal(d.querySelectorAll('.attachments img').length,0);
assert.match($('.attachments').textContent,/244 KB/);assert.match($('.attachments').textContent,/todas las repeticiones/);
click('[data-attachment-open]');assert.deepEqual(calls.at(-1),['open',3]);

// Quitar siempre pregunta. Atrás cierra primero lo que está encima.
click('[data-attachment-more]');click('#attachmentSheet [data-choice="remove"]');
assert.equal(rows[5].length,1,'Nada se borra sin confirmar');
confirmation.action();assert.equal(rows[5].length,0);
rows[5]=[photo(1),photo(2)];
$('#modalBody').innerHTML=w.NexoAttachments.sectionHtml(5);
click('[data-attachment-photo="2"]');
assert.equal($('.photo-viewer header b').textContent,'Foto 2 de 2');
click('[data-viewer-share]');assert.deepEqual(calls.at(-1),['share',2]);
click('[data-viewer-remove]');assert.equal(rows[5].length,2);
confirmation.action();
assert.equal($('.photo-viewer header b').textContent,'Foto 1 de 1');
assert(w.NexoAttachments.handleBack());assert(!$('.photo-viewer'));
click('[data-attachment-add]');assert(w.NexoAttachments.handleBack());assert(!$('#attachmentSheet'));
assert(!w.NexoAttachments.handleBack());

console.log('Adjuntos: texto a salvo, fotos sin nota, confirmación, visor y Atrás OK');
