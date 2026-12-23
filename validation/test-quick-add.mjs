// Panel «Añadir a Nexo» y bloque «Después» de Inicio, con la interfaz real sobre un puente nativo simulado.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {JSDOM, VirtualConsole} from 'jsdom';

const assets=process.cwd()+'/app/src/main/assets/';
const read=file=>fs.readFileSync(assets+file,'utf8');
const errors=[],saved=[],confirms=[];let accept=true;
const virtualConsole=new VirtualConsole();
virtualConsole.on('jsdomError',e=>errors.push(e.message));
const {window:w}=new JSDOM(read('index.html'),{runScripts:'outside-only',pretendToBeVisual:true,url:'https://nexo.local/',virtualConsole});
await new Promise(resolve=>w.document.readyState==='complete'?resolve():w.addEventListener('load',resolve,{once:true}));
w.scrollTo=()=>{};w.HTMLElement.prototype.scrollIntoView=()=>{};
w.requestAnimationFrame=cb=>{cb(Date.now());return 1;};
w.confirm=text=>{confirms.push(text);return accept;};
w.addEventListener('error',e=>errors.push(String(e.error?.stack||e.message)));

const noon=new Date();noon.setHours(12,0,0,0);
const event=(id,title,extra={})=>({id,title,type:'event',category:'Trabajo',status:'pending',hasTime:false,allDay:true,dueAt:noon.getTime(),...extra});
const found={
  'Dentista el 29 con Ana':{type:'event',title:'Dentista',category:'Mi salud',dueDate:'2030-01-29',dueTime:'10:00',hasTime:true},
  'Comprar pan':{type:'task',title:'Comprar pan',category:'Compras'},
  'Reunión':{type:'event',title:'Reunión',category:'Trabajo'},
  'Tomar jarabe':{type:'medication',title:'Tomar jarabe',category:'Mi salud'}
};
const classify=text=>JSON.stringify({type:'note',title:text,category:'Otro',dueDate:'',dueTime:'',warnings:[],reminderLeadMinutes:[],recurrence:'none',...(found[text]||{})});
const native={
  getAppVersion:()=>'3.8.4',getDisplayMode:()=>'comfortable',getStartScreen:()=>'today',
  getHomeDashboard:()=>JSON.stringify({upcoming:[],today:[event(1,'Vacaciones'),event(2,'Llamar',{type:'task'}),event(3,'Enviado',{type:'task',status:'done'})],
    overdueTasks:[],undatedTasks:[],medicationToday:[]}),
  getPeople:()=>JSON.stringify([{id:4,name:'Ana'},{id:5,name:'Mariana'}]),
  classify,classifyAppointment:classify,canScheduleExactAlarms:()=>true,
  saveCapture:json=>{saved.push(['item',JSON.parse(json)]);return '{"ok":true,"id":9}';},
  saveNote:json=>{saved.push(['note',JSON.parse(json)]);return 8;}
};
const objects=/^(getBackup|getMore|getLastParking|getToday|getUpdate|getAbout|getRecordingStatus|getTranscription|getHeader|getCommunication|getNexoFamiliaCloud|getNexoFamiliaImport|getInputHub|getMedicationMessageS|getJournalDailyPick|getCategoryAlert|getStartupWeather|getFamilyStyle|parse|interpret)/;
w.NexoNative=new Proxy(native,{get:(target,key)=>target[key]||(()=>{
  const name=String(key);
  return /Count$|^getPreferred|^getNextOcc/.test(name)?0:objects.test(name)?'{}':name.startsWith('get')?'[]':false;
})});
// Un solo ámbito, como en la app: los módulos comparten las funciones de app.js.
w.eval(['navigation.js','app.js','home-today.js','notes-view.js','quick-add.js'].map(read).join('\n;')+'\n;window.__state=state;init();');
const $=selector=>w.document.querySelector(selector),all=selector=>[...w.document.querySelectorAll(selector)];
const values=()=>Object.fromEntries(all('.quick-add-row').map(row=>[row.dataset.quickField,row.querySelector('.quick-add-value').textContent]));
const type=text=>{$('#quickAddText').value=text;$('#quickAddText').dispatchEvent(new w.Event('input'));};
const closed=()=>$('#modal').classList.contains('hidden');
const open=()=>{$('#calendarAddFab').click();assert(!closed(),'El + de Inicio abre el panel');};

$('[data-nav="today"]').click();
assert.deepEqual(all('.nx-row--agenda strong').map(e=>e.textContent).filter(t=>/Vacaciones|Llamar|Enviado/.test(t)),['Vacaciones','Llamar'],'«Después» no repite lo ya hecho');
assert.equal(all('.bottom-nav .nav-item').length,6,'Se conservan los seis botones');

open();type('Dentista el 29 con Ana');
let v=values();
assert.equal(v.title,'Dentista');assert.match(v.when,/29 ene, 10:00/);assert.equal(v.people,'Ana','Reconoce a Ana y no a Mariana');
$('[data-quick-edit="title"]').click();$('#quickTitle').value='Revisión';$('#quickTitle').dispatchEvent(new w.Event('input'));
type('Dentista el 29 con Ana');
assert.equal(values().title,'Revisión','Lo corregido a mano no se sobrescribe al seguir escribiendo');
$('#quickAddSave').click();
assert(closed()&&w.__state.screen==='today','Guardar deja en Inicio');
assert.equal(saved[0][1].title,'Revisión');assert.equal(saved[0][1].type,'event');assert.deepEqual(saved[0][1].participantIds,[4]);

open();type('Comprar pan');
assert.equal($('[data-quick-type="task"]').getAttribute('aria-pressed'),'true');
$('#quickAddSave').click();assert.equal(saved[1][1].type,'task');assert.equal(saved[1][1].dueAt,0,'Una tarea puede no tener fecha');

open();type('Ideas para el salón');$('#quickAddSave').click();
assert.equal(saved[2][0],'note');assert.equal(saved[2][1].body,'Ideas para el salón');

open();type('Reunión');$('#quickAddSave').click();
assert.equal(saved.length,3,'Una cita sin día no se guarda');assert($('#quickDate'),'Pide el día');
accept=false;$('#modalClose').click();assert(!closed(),'Avisa antes de perder lo escrito');
accept=true;$('#modalClose').click();assert(closed()&&confirms.length===2);assert.equal($('#captureText').value,'');

open();type('Tomar jarabe');assert($('[data-quick-medication]'),'La medicación se ofrece en su propio apartado');
type('Dentista el 29 con Ana');$('#quickAddMore').click();
assert.equal(w.__state.screen,'save');assert.equal($('#captureTitle').value,'Dentista');assert.equal($('#captureDate').value,'2030-01-29');
assert.deepEqual(errors,[]);
console.log('OK: panel «Añadir a Nexo» e Inicio');
process.exit(0);
