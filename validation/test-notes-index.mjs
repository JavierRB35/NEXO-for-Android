import assert from 'node:assert/strict';
import fs from 'node:fs';
import {JSDOM} from 'jsdom';

const root=new URL('../app/src/main/',import.meta.url);
const read=file=>fs.readFileSync(new URL(file,root),'utf8');
const {window:w}=new JSDOM('<h1 id="panelTitle"></h1><p id="panelSubtitle"></p><div id="panelAction"></div><div id="panelContent"></div>',{url:'https://nexo.local/',runScripts:'outside-only'});
const d=w.document,$=s=>d.querySelector(s),all=s=>[...d.querySelectorAll(s)];
const day=86400000,now=Date.now();
let notes=[];const opened=[];
w.$=$;w.esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));w.escAttr=w.esc;
w.uiIcon=n=>`<svg data-icon="${n}"></svg>`;w.parseNative=raw=>JSON.parse(raw);w.toast=()=>{};w.openNoteReader=id=>opened.push(id);
w.NexoNative={getNotes:()=>JSON.stringify(notes)};
const source=read('assets/notes-view.js');w.eval(source);
const note=(id,title,extra={})=>({id,type:'note',title,body:'',tags:'',favorite:false,createdAt:now-400*day,updatedAt:now-id*day*40,...extra});
const index=()=>all('.notes-index-list span').map(e=>e.textContent),rows=()=>all('.notes-row strong').map(e=>e.textContent);
const search=text=>{$('#notesSearch').value=text;$('#notesSearch').dispatchEvent(new w.Event('input'));};

w.NexoNotes.render();
assert(!$('.notes-index')&&$('.empty-state'),'Sin notas no hay índice');

notes=[note(1,'Zapatos'),note(2,'Árbol',{body:'Comprar <b>luces</b> para el SALÓN de casa',tags:'Casa, casa'}),note(3,'menú',{favorite:true,tags:'Familia'}),note(4,'2 ideas')];
w.NexoNotes.render();
assert.deepEqual(index(),['2 ideas','Árbol','menú','Zapatos'],'Índice alfabético en español');
assert.deepEqual(all('.notes-index-list i').map(e=>e.textContent),['#','A','M','Z']);
assert.deepEqual(rows(),['menú','Zapatos','Árbol','2 ideas'],'Fijadas primero y después por última edición');
assert.deepEqual(all('.notes-chip span').map(e=>e.textContent),['Todas','Fijadas','Casa','Familia']);
all('.notes-index-list button')[1].click();
assert.deepEqual(opened,[2],'El índice abre la nota');

search('salon');
assert.deepEqual(rows(),['Árbol'],'Busca en el texto sin importar tildes ni mayúsculas');
assert.equal($('.notes-row mark').textContent,'SALÓN');
assert(!$('.notes-index'),'El índice se oculta al buscar');
assert(!$('.notes-row b b'),'El texto de la nota no se interpreta como HTML');
search('<b>');assert.equal($('.notes-row mark').textContent,'<b>');
search('nada');assert($('.empty-state'));
$('#notesClear').click();assert.equal(rows().length,4);

$('[data-notes-filter="Casa"]').click();
assert.deepEqual(index(),['Árbol'],'El índice sigue al filtro');
notes[1].tags='';w.NexoNotes.render();
assert.equal(rows().length,4,'Un filtro que ya no existe no deja la lista vacía');

$('[data-notes-index-toggle]').click();
assert($('#notesIndexBody').hidden);
$('#notesSort').click();assert.deepEqual(rows(),['menú','2 ideas','Árbol','Zapatos']);
w.eval(source);w.NexoNotes.render();
assert($('#notesIndexBody').hidden&&$('#notesSort').textContent==='Orden: A-Z','Recuerda índice contraído y orden');
$('[data-notes-index-toggle]').click();

notes=Array.from({length:60},(_,i)=>note(i+1,'ABCDEF'[i%6]+' nota '+i));
w.NexoNotes.render();
assert.equal(index().length,16,'Con muchas notas el índice no obliga a hacer scroll');
$('[data-notes-letter="C"]').click();assert.equal(index().length,10);assert(index().every(t=>t.startsWith('C')));
$('[data-notes-letter="C"]').click();$('[data-notes-index-all]').click();assert.equal(index().length,60,'Todas las notas tienen enlace');

// Fijar o etiquetar no puede alterar la fecha de edición ni subir el esquema.
const db=read('java/com/jruiz/nexo/data/DatabaseHelper.java');
const auto=db.slice(db.indexOf('public boolean autosaveNote('),db.indexOf('public JSONArray getTasks('));
assert(auto.includes('if (in.has("title") || in.has("body")) v.put("updated_at"'));
assert(auto.includes('v.put("favorite"')&&auto.includes('v.put("tags"'));

// El círculo del día usa una sola medida para ancho y alto.
const shell=read('assets/nexo-shell.css');
const circle=shell.slice(shell.indexOf('.day-heading .day-number {'),shell.indexOf('}',shell.indexOf('.day-heading .day-number {')));
for(const side of ['width','min-width','max-width','height','min-height','max-height'])assert(circle.includes(side+':var(--day-circle)'),side);

console.log('OK: índice, búsqueda, filtros, orden y filas de Notas; círculo del día sin deformar');
