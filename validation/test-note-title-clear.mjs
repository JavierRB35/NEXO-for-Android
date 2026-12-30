// El título de una nota se puede borrar entero y escribir otro sin que reaparezca el anterior.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {JSDOM} from 'jsdom';

const app=fs.readFileSync('app/src/main/assets/app.js','utf8');
const start=app.indexOf('function setNoteSaveStatus('),end=app.indexOf('function renderNotesPanel()',start);
assert(start>0&&end>start,'Encontrar el editor de notas');

const {window:w}=new JSDOM('<h2 id="modalTitle"></h2><div id="modalBody"></div>',{url:'https://nexo.local/',runScripts:'outside-only',pretendToBeVisual:true});
const d=w.document,saved=[];
const notes={
  1:{id:1,type:'note',title:'Comprar pan',body:'Comprar pan y leche',noteTitleManual:false},
  2:{id:2,type:'note',title:'Mi título',body:'Comprar pan y leche',noteTitleManual:true}
};
w.state={};
w.$=sel=>d.querySelector(sel);
w.esc=w.escAttr=s=>String(s??'').replace(/[&<>"']/g,c=>'&#'+c.charCodeAt(0)+';');
w.uiIcon=()=>'';
w.parseNative=(raw,fallback)=>{try{return JSON.parse(raw);}catch{return fallback;}};
w.noteSuggestedTitle=text=>String(text||'').trim().split(/\s+/).slice(0,2).join(' ');
w.openModal=(title,html)=>{d.querySelector('#modalTitle').textContent=title;d.querySelector('#modalBody').innerHTML=html;};
w.relatedOwnersSectionHtml=()=>'';
w.bindRelatedOwners=w.updateFloatingActions=w.refreshNotesSurface=w.toast=()=>{};
w.NexoNative={
  getItem:id=>JSON.stringify(notes[id]||{}),
  autosaveNote:raw=>{saved.push(JSON.parse(raw));return true;},
  saveNote:raw=>{saved.push(JSON.parse(raw));return 9;}
};
w.eval(app.slice(start,end));

const title=()=>d.querySelector('#noteTitle'),body=()=>d.querySelector('#noteBody');
const type=(el,value)=>{el.focus();el.value=value;el.dispatchEvent(new w.Event('input',{bubbles:true}));};
/** Borra con el teclado, carácter a carácter, hasta dejar el título vacío. */
const eraseTitle=()=>{
  for(let left=title().value.length;left>0;left--){
    type(title(),title().value.slice(0,-1));
    assert.equal(title().value.length,left-1,'Borrar un carácter no repone el título');
  }
};
const open=id=>{w.localStorage.clear();w.openNoteComposer(id);};

for(const id of [1,2]){
  open(id);eraseTitle();
  type(title(),'O');type(title(),'Otro');
  body().focus();
  assert.equal(title().value,'Otro');
  assert(w.saveNoteEditor());
  assert.deepEqual(saved.at(-1),{id,title:'Otro',body:'Comprar pan y leche',noteTitleManual:true});
}

// Si se deja vacío, Nexo vuelve a proponerlo al salir del campo…
open(2);eraseTitle();body().focus();
assert.equal(title().value,'Comprar pan');
// …y también si se guarda sin salir de él.
open(2);eraseTitle();
assert(w.saveNoteEditor());
assert.deepEqual(saved.at(-1),{id:2,title:'Comprar pan',body:'Comprar pan y leche',noteTitleManual:false});

// Vaciar un título automático y cerrar no es un cambio: no debe preguntar ni dejar borrador.
open(1);eraseTitle();
assert.equal(w.noteHasUnsavedChanges(),false);
assert.equal(w.localStorage.length,0);
// Vaciar uno escrito a mano sí lo es.
open(2);eraseTitle();
assert.equal(w.noteHasUnsavedChanges(),true);

// Pasar por el título sin tocarlo no lo cambia, aunque la propuesta actual sea otra.
notes[3]={id:3,type:'note',title:'Título antiguo',body:'Comprar pan y leche',noteTitleManual:false};
open(3);title().focus();body().focus();
assert.equal(title().value,'Título antiguo');

// En una nota nueva el título sigue proponiéndose al escribir el texto.
open(0);type(body(),'Llamar al fontanero');
assert.equal(title().value,'Llamar al');

console.log('OK: el título de la nota se borra entero, se reescribe y se vuelve a proponer si queda vacío.');
