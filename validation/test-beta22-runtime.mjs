import fs from 'node:fs';
import assert from 'node:assert/strict';
import {JSDOM, VirtualConsole} from 'jsdom';

const root=process.cwd();
const html=fs.readFileSync(root+'/app/src/main/assets/index.html','utf8');
const nav=fs.readFileSync(root+'/app/src/main/assets/navigation.js','utf8');
const app=fs.readFileSync(root+'/app/src/main/assets/app.js','utf8');
const books=fs.readFileSync(root+'/app/src/main/assets/books.js','utf8');
const notesView=fs.readFileSync(root+'/app/src/main/assets/notes-view.js','utf8');
const quickAdd=fs.readFileSync(root+'/app/src/main/assets/quick-add.js','utf8');
const homeToday=fs.readFileSync(root+'/app/src/main/assets/home-today.js','utf8');

const errors=[];
const calls=[];
const virtualConsole=new VirtualConsole();
virtualConsole.on('jsdomError',e=>errors.push('jsdom: '+e.message));

const dom=new JSDOM(html,{
  runScripts:'outside-only',
  pretendToBeVisual:true,
  url:'https://nexo.local/',
  virtualConsole
});
const {window}=dom;
await new Promise(resolve=>{
  if(window.document.readyState==='complete')resolve();
  else window.addEventListener('load',resolve,{once:true});
});

window.scrollTo=()=>{};
window.requestAnimationFrame=cb=>{cb(Date.now());return 1;};
window.cancelAnimationFrame=()=>{};
window.HTMLElement.prototype.scrollIntoView=()=>{};
window.addEventListener('error',event=>errors.push(String(event.error?.stack||event.message||event.error||'window error')));

const objectMethods=new Set([
  'getHomeDashboard','getCommunicationCaptureSettings','getRecordingStatus','getLastParking',
  'getBackupStats','getMoreSummary','getToday','getTranscriptionModelStatus','getNexoFamiliaCloudStatus',
  'getNexoFamiliaImportStats','getMedicationMessageSettings','getInputHubSettings'
]);
const arrayMethods=new Set([
  'getNotes','getRecordings','getLists','getJournalEntries','getMedications','getMedicationTodayDoses',
  'getHistory','getInbox','getInboxCaptures','getPeople','getNexoFamiliaMembers','getCalendar',
  'getReminders','getFavorites','getCollection','getMedicationMessages','getBooks'
]);
const nativeBase={
  getAppVersion:()=> '3.7.0',
  getDisplayMode:()=> 'comfortable',
  getStartScreen:()=> 'today',
  getHomeDashboard:()=>{
    const now=Date.now(),h=3600000;
    return JSON.stringify({upcoming:[{id:9,title:'Vuelo',type:'event',dueAt:now+30*h,hasTime:true,category:'Viajes'}],todayCount:2,weekCount:3,inboxCount:0,
      today:[{id:1,title:'Reunión A',type:'event',dueAt:now-h/2,endAt:now+h/2,hasTime:true,category:'Trabajo'},
             {id:2,title:'Reunión B',type:'event',dueAt:now-h/4,endAt:now+h,hasTime:true,category:'Familia'},
             {id:3,title:'Llamar',type:'task',dueAt:now,hasTime:false,status:'pending'}],
      overdueTasks:[{id:4,title:'Pagar recibo',type:'task',dueAt:now-2*24*h,hasTime:false,status:'pending'}],overdueTaskCount:1,
      undatedTasks:[{id:5,title:'Ordenar fotos',type:'task',dueAt:0,status:'pending'}],undatedTaskCount:1,
      medicationToday:[{medicationId:7,name:'Ibuprofeno',dose:'600 mg',scheduledAt:now-h,status:'pending'}]});
  },
  getFamilyStyleSearchIndex:()=> JSON.stringify({items:[],lists:[],medications:[],journal:[],inbox:[],recordings:[]}),
  getCommunicationCaptureSettings:()=> JSON.stringify({}),
  getRecordingStatus:()=> JSON.stringify({active:false,paused:false}),
  getLastParking:()=> JSON.stringify({}),
  getBackupStats:()=> JSON.stringify({}),
  getToday:()=> JSON.stringify({}),
  getMoreSummary:()=> JSON.stringify({}),
  getTranscriptionModelStatus:()=> JSON.stringify({installed:false}),
  getNexoFamiliaCloudStatus:()=> JSON.stringify({}),
  getNexoFamiliaImportStats:()=> JSON.stringify({}),
  getInboxCaptureCount:()=> 0,
  getPreferredShoppingList:()=> 0,
  getNextOccurrence:()=> 0,
  hasTranscription:()=> false,
  canScheduleExactAlarms:()=> true,
  getInputHubAutoScanEnabled:()=> false,
  isCommunicationCaptureEnabled:()=> false,
  isSmsCaptureEnabled:()=> false,
  isCalendarCaptureEnabled:()=> false
};
window.NexoNative=new Proxy(nativeBase,{
  get(target,prop){
    if(prop in target){
      const fn=target[prop];
      return (...args)=>{calls.push(String(prop));return fn(...args);};
    }
    return (...args)=>{
      const name=String(prop);calls.push(name);
      if(arrayMethods.has(name))return '[]';
      if(objectMethods.has(name))return '{}';
      if(/^get.*Count$/.test(name))return 0;
      if(/^get/.test(name))return '[]';
      if(/^(is|has|can)/.test(name))return false;
      if(/^(save|insert)/.test(name))return 1;
      return false;
    };
  }
});

window.eval(nav+'\n'+app+'\n'+homeToday+'\n'+notesView+'\n'+quickAdd+'\n'+books+'\nwindow.__nexoTestInit=init;window.__nexoTestState=state;');
window.__nexoTestInit();

assert.equal(errors.length,0,'La inicialización lanzó errores: '+errors.join('\n'));
assert.equal(window.__nexoTestState.screen,'today');
assert.ok(calls.includes('getHomeDashboard'),'Inicio debe usar el resumen ligero getHomeDashboard');
assert.ok(!calls.includes('getCalendar'),'Inicio no debe expandir el calendario completo desde JavaScript');
assert.ok(!calls.includes('getFamilyStyleSearchIndex'),'Inicio no debe construir el índice global antes de buscar');

// Una respuesta nativa antigua/incompleta no puede dejar vacío el selector de transcripción.
window.document.querySelector('#settingsBtn').dispatchEvent(new window.MouseEvent('click',{bubbles:true,cancelable:true}));
assert.equal(window.__nexoTestState.screen,'more','Ajustes debe abrir la pantalla more');
const openSettings=()=>[...window.document.querySelectorAll('.settings-accordion--open')].map(e=>e.dataset.settingsAccordion);
const visibleBodies=()=>window.document.querySelectorAll('.settings-accordion__body:not(.hidden)').length;
const clickOn=selector=>window.document.querySelector(selector).dispatchEvent(new window.MouseEvent('click',{bubbles:true,cancelable:true}));
assert.deepEqual(openSettings(),[],'Ajustes se abre con todas las secciones contraídas');
assert.equal(visibleBodies(),0,'Ninguna sección de Ajustes muestra su contenido al entrar');
assert.equal(window.document.querySelectorAll('[data-settings-section][aria-expanded="true"]').length,0,'Ninguna sección se anuncia desplegada');
clickOn('[data-settings-section="general"]');
assert.deepEqual(openSettings(),['general'],'Al pulsar General se despliega solo esa sección');
assert.equal(visibleBodies(),1);
clickOn('[data-nav="today"]');clickOn('#settingsBtn');
assert.deepEqual(openSettings(),[],'Al volver a entrar, Ajustes aparece de nuevo contraído');
const transcriptionCards=window.document.querySelectorAll('#transcriptionQualitySettings .transcription-quality-card');
assert.equal(transcriptionCards.length,3,'El selector de transcripción debe mostrar siempre Rápida, Alta y Máxima');
assert.match(window.document.querySelector('#transcriptionQualitySettings')?.textContent||'',/Rápida/);
assert.match(window.document.querySelector('#transcriptionQualitySettings')?.textContent||'',/Alta precisión/);
assert.match(window.document.querySelector('#transcriptionQualitySettings')?.textContent||'',/Máxima precisión/);
assert.equal(errors.length,0,'Ajustes de transcripción lanzó errores: '+errors.join('\n'));
window.document.querySelector('[data-nav="today"]').dispatchEvent(new window.MouseEvent('click',{bubbles:true,cancelable:true}));

const expected={
  appointments:'Agenda',
  recordings:'Grabaciones',
  lists:'Listas',
  documents:'Documentos',
  journal:'Cuaderno',
  books:'Libros',
  quotes:'Frases',
  medications:'Medicación',
  places:'Lugares',
  history:'Historial',
  backup:'Copia de seguridad'
};

for(const [panel,title] of Object.entries(expected)){
  const button=window.document.querySelector('[data-panel="'+panel+'"]');
  assert.ok(button,'Falta acceso data-panel='+panel);
  button.dispatchEvent(new window.MouseEvent('click',{bubbles:true,cancelable:true}));
  assert.equal(errors.length,0,'Click en '+panel+' lanzó errores: '+errors.join('\n'));
  assert.equal(window.__nexoTestState.screen,'panel','Click en '+panel+' no abrió pantalla panel');
  assert.equal(window.__nexoTestState.lastPanel,panel,'Click en '+panel+' abrió '+window.__nexoTestState.lastPanel);
  assert.equal(window.document.querySelector('#panelTitle')?.textContent,title,'Título incorrecto al abrir '+panel);
  assert.ok(window.document.querySelector('[data-screen="panel"]')?.classList.contains('active'),'Panel '+panel+' no quedó visible');
}

// Notas es pestaña raíz: sin flecha atrás y sin duplicarse en Herramientas.
window.document.querySelector('[data-nav="notes"]').click();
assert.equal(window.__nexoTestState.lastPanel,'notes','La pestaña Notas debe abrir Notas');
assert.ok(window.document.querySelector('#panelBack').classList.contains('hidden'),'Una pestaña raíz no muestra «atrás»');
assert.equal(window.document.querySelector('[data-screen="tools"] [data-panel="notes"]'),null,'Notas no se duplica en Herramientas');
// Inicio no duplica accesos; los módulos de organización están en Herramientas.
assert.equal(window.document.querySelector('[data-screen="today"] .home-section--quick-access'),null,
  'Inicio no debe mostrar el bloque Accesos directos');
for(const panel of ['appointments','medications','lists','documents']){
  const button=window.document.querySelector('[data-screen="tools"] [data-panel="'+panel+'"]');
  assert.ok(button,'Falta acceso de Herramientas a '+panel);
  button.dispatchEvent(new window.MouseEvent('click',{bubbles:true,cancelable:true}));
  assert.equal(window.__nexoTestState.lastPanel,panel,'Herramientas no abre '+panel);
}

// Inicio 3.8 pinta el centro del día sin construir el índice pesado de búsqueda.
assert.ok(window.document.querySelector('#nxHomeToday .nx-hero__date'),'Inicio debe mostrar la fecha del día');
assert.ok(window.document.querySelector('#nxHomeToday #nxTodayTitle'),'Inicio debe mostrar la agenda de hoy');
assert.equal(window.document.querySelector('#homeSearchInput'),null,'La búsqueda vive en la pestaña Buscar, no duplicada en Inicio');
const beforeSearch=calls.filter(x=>x==='getFamilyStyleSearchIndex').length;
assert.equal(beforeSearch,0,'Inicio no debe crear el índice de búsqueda');
const homeText=window.document.querySelector('#nxHomeToday').textContent;
assert.match(homeText,/En curso/,'El foco muestra lo que está en curso');
assert.match(homeText,/Coincide con Reunión B/,'Inicio advierte de citas solapadas');
assert.match(homeText,/Pagar recibo/,'Las tareas vencidas son visibles en Inicio');
assert.match(homeText,/Ibuprofeno/,'Las tomas pendientes son visibles en Inicio');
assert.match(homeText,/Ordenar fotos/,'Las tareas sin fecha no quedan ocultas');
assert.match(homeText,/Vuelo/,'Próximos días visibles');

// The Buscar tab opens the existing global search and Back returns to Inicio.
const labels=[...window.document.querySelectorAll('.nav-item small')].map(e=>e.textContent);
assert.deepEqual(labels,['Inicio','Calendario','Notas','Buscar','Inbox','Herramientas']);
window.document.querySelector('[data-nav="today"]').click();
window.document.querySelector('[data-nav="search"]').click();
assert.equal(window.__nexoTestState.screen,'search');
const searchInput=window.document.querySelector('#searchInput');
searchInput.value='seguro';
searchInput.dispatchEvent(new window.Event('input',{bubbles:true}));
await new Promise(resolve=>setTimeout(resolve,220));
assert.equal(calls.filter(x=>x==='getFamilyStyleSearchIndex').length,1,'Buscar crea el índice una sola vez bajo demanda');
assert.match(window.document.querySelector('#searchStatus').textContent,/resultado|No hay resultados/);
window.NexoUI.handleBack();
assert.equal(window.__nexoTestState.screen,'today');
window.document.querySelector('[data-nav="tools"]').click();
assert.equal(window.__nexoTestState.screen,'tools');
assert.equal(window.document.querySelector('#toolsTitle').textContent,'Herramientas');
assert.equal(errors.length,0,'Errores finales de runtime: '+errors.join('\n'));
console.log('OK: runtime WebView simulado, Inicio no bloqueante y accesos data-panel operativos, incluida Libros');
window.close();
