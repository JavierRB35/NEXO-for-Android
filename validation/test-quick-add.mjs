// Panel «Añadir a Nexo» y bloque «Después» de Inicio, con la interfaz real sobre un puente nativo simulado.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {JSDOM, VirtualConsole} from 'jsdom';

const assets=process.cwd()+'/app/src/main/assets/';
const read=file=>fs.readFileSync(assets+file,'utf8');
const errors=[],saved=[],confirms=[];let accept=true,canSave=true;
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
  'Dentista a las 10':{type:'event',title:'Dentista',category:'Mi salud',dueDate:'2026-01-01',dueTime:'10:00',hasTime:true,temporalSource:'día inferido por hora'},
  'Reunión':{type:'event',title:'Reunión',category:'Trabajo'},
  'Tomar jarabe':{type:'medication',title:'Tomar jarabe',category:'Mi salud'}
};
const classify=text=>JSON.stringify({type:'note',title:text,category:'Otro',dueDate:'',dueTime:'',warnings:[],reminderLeadMinutes:[],recurrence:'none',...(found[text]||{})});
const records=[{id:20,type:'note',title:'Reunión',body:'Llevar presupuesto'},{id:21,type:'note',title:'Tomar jarabe',body:''},{id:23,type:'document',title:'Dentista el 29 con Ana'}];
const links=[];let canLink=true;
const native={
  getAppVersion:()=>'3.12.1',getDisplayMode:()=>'comfortable',getStartScreen:()=>'today',
  getHomeDashboard:()=>JSON.stringify({upcoming:[],today:[event(1,'Vacaciones'),event(2,'Llamar',{type:'task'}),event(3,'Enviado',{type:'task',status:'done'})],
    overdueTasks:[],undatedTasks:[],medicationToday:[]}),
  getPeople:()=>JSON.stringify([{id:4,name:'Ana'},{id:5,name:'Mariana'}]),
  classify,classifyAppointment:classify,canScheduleExactAlarms:()=>true,
  getCategoryAlertDefaults:()=>'{"Mi salud":[60,1440]}',
  saveCapture:json=>{if(!canSave)return '{"ok":false,"error":"fallo simulado"}';saved.push(['item',JSON.parse(json)]);return '{"ok":true,"id":9}';},
  getItem:id=>JSON.stringify(records.find(record=>record.id===id)||{}),getNotes:()=>JSON.stringify([records[0]]),
  getList:id=>JSON.stringify(id===22?{id:22,title:'Maleta',kind:'Viaje'}:{}),
  linkRelatedResource:(owner,kind,id)=>{links.push([owner,kind,id]);return JSON.stringify({ok:canLink});},
  getRelatedOwners:(kind,id)=>JSON.stringify(links.filter(link=>link[1]===kind&&link[2]===id).map(link=>({id:link[0],type:'event',title:'Evento'}))),
  saveNote:json=>{saved.push(['note',JSON.parse(json)]);return 8;}
};
const objects=/^(getBackup|getMore|getLastParking|getToday|getUpdate|getAbout|getRecordingStatus|getTranscription|getHeader|getCommunication|getNexoFamiliaCloud|getNexoFamiliaImport|getInputHub|getMedicationMessageS|getJournalDailyPick|getCategoryAlert|getStartupWeather|getFamilyStyle|parse|interpret)/;
w.NexoNative=new Proxy(native,{get:(target,key)=>target[key]||(()=>{
  const name=String(key);
  return /Count$|^getPreferred|^getNextOcc/.test(name)?0:objects.test(name)?'{}':name.startsWith('get')?'[]':false;
})});
// Un solo ámbito, como en la app: los módulos comparten las funciones de app.js.
w.eval(['navigation.js','app.js','home-today.js','time-grid.js','calendar-views.js','notes-view.js','quick-add.js'].map(read).join('\n;')+'\n\n;window.__state=state;window.__slot=prepareTimeGridAppointment;window.__voice=applyAppointmentVoice;window.__note=openNoteReader;window.__list=openList;window.__document=openDocumentDetail;init();');
const $=selector=>w.document.querySelector(selector),all=selector=>[...w.document.querySelectorAll(selector)];
const values=()=>Object.fromEntries(all('.quick-add-row').map(row=>[row.dataset.quickField,row.querySelector('.quick-add-value').textContent]));
const type=text=>{$('#quickAddText').value=text;$('#quickAddText').dispatchEvent(new w.Event('input'));};
const closed=()=>$('#modal').classList.contains('hidden');
const open=()=>{$('#calendarAddFab').click();assert(!closed(),'El + abre el panel');};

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

// Calendario: el día elegido manda cuando la frase no dice otro.
const local=ms=>new Date(ms).toLocaleString('sv-SE',{timeZone:'Europe/Madrid'}).slice(0,16);
const calendar=()=>{$('[data-nav="calendar"]').click();w.__state.calendarSelected='2030-03-14';};
calendar();open();
assert.match(values().when,/14 mar, todo el día/,'Enseña el día antes de escribir');
$('#modalClose').click();assert(closed()&&confirms.length===2,'Sin escribir nada se cierra sin preguntar');
calendar();open();type('Dentista a las 10');canSave=false;$('#quickAddSave').click();
assert(!closed(),'Si no se puede guardar, el panel conserva lo escrito');
canSave=true;$('#quickAddSave').click();
let last=saved.at(-1)[1];
assert.equal(local(last.dueAt),'2030-03-14 10:00');assert.equal(last.category,'Mi salud');assert.deepEqual(last.reminderLeadMinutes,[60,1440],'Avisos de la categoría');
assert.equal(w.__state.screen,'calendar');assert.equal(w.__state.calendarSelected,'2030-03-14');
calendar();open();type('Dentista el 29 con Ana');$('#quickAddSave').click();
assert.equal(local(saved.at(-1)[1].dueAt),'2030-01-29 10:00','Si la frase dice otro día, vale ese');
assert.equal(w.__state.calendarSelected,'2030-01-29','El calendario va al día guardado');
calendar();open();type('Comprar pan');$('#quickAddSave').click();
last=saved.at(-1)[1];assert.equal(last.type,'task');assert.equal(last.hasTime,false);assert.equal(local(last.dueAt).slice(0,10),'2030-03-14');
calendar();w.__slot('2030-03-14',1380,1440);
assert.match(values().when,/14 mar, 23:00 a 00:00/);type('Dentista a las 10');$('#quickAddSave').click();
last=saved.at(-1)[1];assert.equal(local(last.dueAt),'2030-03-14 23:00','La franja pulsada manda');assert.equal(local(last.endAt),'2030-03-15 00:00');
calendar();w.__voice('Yoga','2030-03-14');
assert.equal($('[data-quick-type="event"]').getAttribute('aria-pressed'),'true','En el calendario lo dictado es una cita');
$('[data-quick-edit="title"]').click();$('#quickTitle').value='Yoga suave';$('#quickTitle').dispatchEvent(new w.Event('input'));
$('#quickAddVoice').click();w.NexoUI.onManagedVoiceSegment('con Ana');w.NexoUI.onManagedVoiceStopped();
v=values();assert.equal(v.title,'Yoga suave','Dictar más no pierde lo corregido');assert.equal(v.people,'Ana');assert.match(v.when,/14 mar/);
$('#modalClose').click();

// Agenda: el + abre el mismo panel.
$('[data-panel="appointments"]').click();open();assert.equal($('#modalTitle').textContent,'Añadir a Nexo');$('#modalClose').click();
assert(closed());

// Crear un evento desde una nota, una lista o un documento: solo falta el día y queda asociado.
const tick=()=>new Promise(resolve=>setTimeout(resolve,5)),day=value=>{$('#quickDate').value=value;$('#quickDate').dispatchEvent(new w.Event('change'));};
const total=saved.length,asked=confirms.length;
$('[data-nav="notes"], [data-panel="notes"]').click();
w.__note(20);$('#noteReaderEvent').click();
assert.equal($('#modalTitle').textContent,'Crear evento');assert.equal(values().title,'Reunión');
assert.match($('.quick-add-link').textContent,/Nota asociada al evento\s*Reunión/);assert(!$('[data-quick-type]'),'Siempre es un evento');
assert($('#quickDate'),'Pide directamente el día');
$('#modalClose').click();await tick();
assert.equal($('#modalTitle').textContent,'Leer nota','Cancelar vuelve a la nota');assert.equal(confirms.length,asked,'Sin cambios no pregunta');
assert.equal(links.length,0);assert.equal(w.__state.capturePendingLinks.length,0);
$('#noteReaderEvent').click();$('#quickAddVoice').click();w.NexoUI.onManagedVoiceSegment('con Ana');w.NexoUI.onManagedVoiceStopped();
assert($('.quick-add-link'),'Dictar no pierde la nota');day('2030-03-14');canLink=false;$('#quickAddSave').click();
assert(!closed()&&$('.quick-add-link'),'Si falla el vínculo se puede reintentar');canLink=true;$('#quickAddSave').click();
assert.equal(saved.at(-1)[1].updateItemId,9,'Reintentar no crea otro evento');assert.deepEqual(links.at(-1),[9,'note',20]);
assert.equal($('#modalTitle').textContent,'Leer nota');assert($('[data-related-owner-open="9"]'),'La nota enseña su evento');
w.__note(21);$('#noteReaderEvent').click();day('2030-03-14');$('#quickAddSave').click();
assert.equal(saved.at(-1)[1].type,'event','Un título que parece medicación sigue siendo un evento');assert.deepEqual(links.at(-1),[9,'note',21]);
assert.doesNotMatch($('#toastText').textContent,/Calendar/,'Es un evento nuevo, no una actualización');
$('#modalClose').click();
w.__list(22);$('#manageListBtn').click();$('#listEventAction').click();day('2030-03-15');$('#quickAddSave').click();
assert.deepEqual(links.at(-1),[9,'list',22]);assert(closed()&&$('#panelTitle').textContent==='Maleta'&&$('[data-related-owner-open]'),'Vuelve a la lista');
w.__document(23);$('#documentDetailEvent').click();assert.match($('.quick-add-link').textContent,/Documento asociado/);
assert(!$('#quickDate'),'Si el título ya dice el día no se pide');$('#quickAddMore').click();
assert.equal(w.__state.screen,'save');assert.equal(w.__state.capturePendingLinks.length,1,'Más opciones conserva la asociación');
assert.equal(saved.length,total+4);
assert.deepEqual(errors,[]);
console.log('OK: panel «Añadir a Nexo» en Inicio, Calendario y Agenda; crear evento desde nota, lista o documento');
process.exit(0);
