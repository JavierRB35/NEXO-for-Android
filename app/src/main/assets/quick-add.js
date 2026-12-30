/* Nexo · Panel «Añadir a Nexo».
   Escribir una frase, ver lo que Nexo ha entendido, corregir solo lo que haga falta y guardar.
   No duplica reglas: rellena el formulario completo de captura (pantalla «save») y guarda con
   commitCapture(); «Más opciones» abre ese mismo formulario con todo lo ya escrito. */
(function(){
  'use strict';
  const TYPES=[['event','Cita'],['task','Tarea'],['note','Nota']];
  let session=null,paused=null;

  const fold=value=>String(value??'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase('es');
  const typed=()=>String($('#quickAddText')?.value||'').trim();
  const noteTitle=()=>session.noteTitle||noteSuggestedTitle(typed())||'';

  /** Tipo propuesto por el intérprete local, reducido a las tres opciones del panel. */
  function guessType(text){
    const found=parseNative(NexoNative.classify(text),{}),type=String(found.type||'note');
    session.medication=type==='medication';
    if(['task','reminder','expiry'].includes(type))return 'task';
    // En el calendario y en la Agenda, lo que no es una tarea se entiende como cita.
    if(type==='event'||found.dueDate||session.date||session.agenda)return 'event';
    return 'note';
  }
  /** Personas de Nexo nombradas en la frase, como palabras completas. */
  function mentionedPeople(text){
    const words=' '+fold(text).replace(/[^\p{L}\p{N}]+/gu,' ')+' ';
    return session.people.filter(person=>{
      const name=fold(person.name).replace(/[^\p{L}\p{N}]+/gu,' ').trim();
      return name&&words.includes(' '+name+' ');
    }).map(person=>Number(person.id));
  }

  function analyze(){
    const text=typed();
    if(!session.typeChosen)session.type=text?guessType(text):session.initialType;
    else if(text)guessType(text);
    state.capturePinnedType=session.type;
    $('#captureText').value=text;
    if(!captureFieldLocked('type'))$('#captureType').value=session.type;
    if(session.type!=='note'){
      if(text)analyzeCapture();
      else if(!session.dirty)prefill();
      if(!captureFieldLocked('participants')){state.captureParticipantIds=mentionedPeople(text);renderCapturePeopleAssignment();}
    }
    draw();
  }

  /** Formulario vacío, con el día o la franja desde los que se ha abierto el panel. */
  function prefill(){
    const {date,start,end}=session;
    resetCaptureManualFields();resetAnalysis();
    if(!date)return;
    const slot=Number.isInteger(start)&&Number.isInteger(end);
    $('#captureAllDay').checked=!slot;
    if(slot){
      $('#captureTime').value=clock(start);setEnd(end%1440);
      markCaptureManual('dateTime'); // La franja pulsada manda sobre lo que diga la frase.
    }
    syncCaptureAllDay(false);
    state.captureAlerts=categoryDefaultAlerts($('#captureCategory').value);
  }

  function whenText(){
    const date=$('#captureDate').value;
    if(!date)return session.type==='task'?'Sin fecha':'Elige el día';
    const raw=new Intl.DateTimeFormat('es-ES',{weekday:'long',day:'numeric',month:'short'}).format(new Date(date+'T12:00:00')).replace('.','');
    const day=raw.charAt(0).toLocaleUpperCase('es-ES')+raw.slice(1),start=$('#captureTime').value,end=$('#captureEndTime').value;
    if($('#captureAllDay').checked||!start)return day+(session.type==='task'?'':', todo el día');
    return day+', '+start+(session.type==='event'&&end&&end!==start?' a '+end:'');
  }
  function peopleText(){
    const names=session.people.filter(person=>state.captureParticipantIds.includes(Number(person.id))).map(person=>person.name);
    return names.length?names.join(', '):'Nadie más';
  }
  function fields(){
    if(session.type==='note')return [['title','note','Título',noteTitle()||'Se propondrá al escribir']];
    const repeats=$('#captureRecurrence').value,rows=[
      ['title','edit','Título',$('#captureTitle').value||'Sin título'],
      ['when','clock','Cuándo',whenText()],
      ['category',categoryIconName($('#captureCategory').value),'Categoría',$('#captureCategory').value]];
    if($('#captureLocation').value)rows.push(['place','pin','Dónde',$('#captureLocation').value]);
    if(repeats&&repeats!=='none')rows.push(['repeat','history','Se repite',recurrenceLabel(repeats)]);
    if(session.people.length)rows.push(['people','users','Con',peopleText()]);
    if($('#captureDate').value)rows.push(['alerts','bell','Avisos',state.captureAlerts.length?state.captureAlerts.map(humanLeadMinutes).join(' y '):'Sin avisos']);
    return rows;
  }
  function categoryIconName(category){try{return familyCategoryIcon(category)||'shapes';}catch(_){return 'shapes';}}

  function editorHtml(field){
    const input=(id,type,label,value)=>`<label>${label}<input id="${id}" type="${type}" value="${escAttr(value)}"></label>`;
    if(field==='title')return input('quickTitle','text','Título',session.type==='note'?noteTitle():$('#captureTitle').value);
    if(field==='place')return input('quickPlace','text','Dónde',$('#captureLocation').value);
    if(field==='when'){
      const allDay=$('#captureAllDay').checked||!$('#captureTime').value;
      return input('quickDate','date','Día',$('#captureDate').value)
        +`<label class="quick-add-check"><input id="quickAllDay" type="checkbox"${allDay?' checked':''}>${session.type==='task'?'Sin hora':'Todo el día'}</label>`
        +(allDay?'':`<div class="quick-add-times">${input('quickStart','time','Empieza',$('#captureTime').value)}${session.type==='event'?input('quickEnd','time','Termina',$('#captureEndTime').value):''}</div>`);
    }
    if(field==='category')return `<label>Categoría<select id="quickCategory">${$('#captureCategory').innerHTML}</select></label>`;
    if(field==='repeat')return `<label>Se repite<select id="quickRepeat">${$('#captureRecurrence').innerHTML}</select></label>`;
    if(field==='people')return '<div id="quickPeople" class="member-chips"></div>';
    return '<div id="quickAlerts" class="alert-list"></div><button id="quickAlertAdd" class="secondary-button" type="button">Añadir aviso</button>';
  }

  function manual(...names){session.dirty=true;markCaptureManual(...names);}
  function change(selector,value,...locked){
    const el=$(selector);
    if(el.type==='checkbox')el.checked=value;else el.value=value;
    el.dispatchEvent(new Event('change',{bubbles:true}));
    manual(...locked);
  }
  function drawValues(){
    fields().forEach(([field,,,value])=>{
      const target=document.querySelector(`[data-quick-field="${field}"] .quick-add-value`);if(target)target.textContent=value;
    });
  }
  function bindEditor(field){
    const on=(id,event,handler)=>$('#'+id)?.addEventListener(event,()=>handler($('#'+id)));
    on('quickTitle','input',el=>{
      if(session.type==='note'){session.noteTitle=el.value.trim();session.dirty=true;}
      else{$('#captureTitle').value=el.value;manual('title');}
      drawValues();
    });
    on('quickPlace','input',el=>{$('#captureLocation').value=el.value;$('#captureMapsUrl').value='';manual('location','mapsUrl');drawValues();});
    on('quickDate','change',el=>{
      const span=daysBetween($('#captureDate').value,$('#captureEndDate').value);
      change('#captureDate',el.value,'dateTime');
      if(el.value)$('#captureEndDate').value=addIsoDays(el.value,span);
      if(el.value&&!captureFieldLocked('alerts')&&!state.captureAlerts.length)state.captureAlerts=categoryDefaultAlerts($('#captureCategory').value);
      draw();
    });
    on('quickAllDay','change',el=>{
      $('#captureAllDay').checked=el.checked;syncCaptureAllDay(false);
      if(!el.checked&&!$('#captureTime').value){$('#captureTime').value='09:00';$('#captureEndTime').value='10:00';}
      manual('dateTime');draw();
    });
    on('quickStart','change',el=>{
      const length=minutesOf($('#captureEndTime').value)-minutesOf($('#captureTime').value);
      $('#captureTime').value=el.value;
      if(el.value)setEnd((minutesOf(el.value)+(length>0?length:60))%1440);
      manual('dateTime');draw();
    });
    on('quickEnd','change',el=>{if(el.value)setEnd(minutesOf(el.value));manual('dateTime');drawValues();});
    if(field==='category'){$('#quickCategory').value=$('#captureCategory').value;on('quickCategory','change',el=>{change('#captureCategory',el.value,'category');draw();});}
    if(field==='repeat'){$('#quickRepeat').value=$('#captureRecurrence').value;on('quickRepeat','change',el=>{change('#captureRecurrence',el.value,'recurrence');drawValues();});}
    if(field==='people')renderPersonAssignment('quickPeople',state.captureParticipantIds,ids=>{state.captureParticipantIds=ids;manual('participants');renderCapturePeopleAssignment();drawValues();});
    if(field==='alerts'){
      const update=values=>{session.dirty=true;setCaptureAlerts(values,true);draw();};
      renderAlertList('#quickAlerts',state.captureAlerts,update);
      on('quickAlertAdd','click',()=>openAddAlertOverlay(value=>update([...state.captureAlerts,value])));
    }
  }
  function minutesOf(time){const [h,m]=String(time||'0:0').split(':').map(Number);return (h||0)*60+(m||0);}
  function daysBetween(from,to){return from&&to?Math.max(0,Math.round((Date.parse(to+'T12:00:00Z')-Date.parse(from+'T12:00:00Z'))/86400000)):0;}
  function clock(minutes){return String(Math.floor(minutes/60)).padStart(2,'0')+':'+String(minutes%60).padStart(2,'0');}
  /** Una hora de fin anterior a la de inicio significa que termina al día siguiente. */
  function setEnd(minutes){
    $('#captureEndTime').value=clock(minutes);
    const date=$('#captureDate').value;
    if(date&&daysBetween(date,$('#captureEndDate').value)<=1)$('#captureEndDate').value=addIsoDays(date,minutes<minutesOf($('#captureTime').value)?1:0);
  }

  function draw(){
    const host=$('#quickAddFields');if(!host||!session)return;
    document.querySelectorAll('[data-quick-type]').forEach(button=>button.setAttribute('aria-pressed',String(button.dataset.quickType===session.type)));
    const text=!!typed()||session.dirty,ready=text||!!session.date;
    host.closest('.quick-add').classList.toggle('is-empty',!ready);
    // Sin texto todavía, basta con enseñar el día elegido.
    const rows=text?fields():ready&&session.type!=='note'?fields().filter(row=>row[0]==='when'):[];
    if(!rows.some(row=>row[0]===session.open))session.open='';
    host.innerHTML=(session.medication&&!session.link?`<button type="button" class="quick-add-medication" data-quick-medication>${uiIcon('pill')}<span>Parece una pauta de medicación. <b>Abrir en Medicación</b></span></button>`:'')
      +(rows.length?`${text?'<h3>Nexo ha entendido</h3>':''}<div class="quick-add-rows">${rows.map(([field,icon,label,value])=>`<div class="quick-add-row" data-quick-field="${field}">
        <button type="button" data-quick-edit="${field}" aria-expanded="${session.open===field}">${uiIcon(icon)}<span><small>${label}</small><strong class="quick-add-value">${esc(value)}</strong></span><em>${session.open===field?'Listo':'Cambiar'}</em></button>
        ${session.open===field?`<div class="quick-add-editor">${editorHtml(field)}</div>`:''}</div>`).join('')}</div>`
        :'<p class="quick-add-hint">Por ejemplo: «Dentista el martes a las 10» o «Comprar pan mañana». Nexo saca la fecha, la hora y la categoría.</p>');
    if(session.open)bindEditor(session.open);
  }

  function dismiss(){session=null;closeModal(true);}
  /** Elemento desde el que se crea el evento; sigue visible hasta guardar. */
  function linkHtml(){
    const {link}=session;
    return link?`<div class="quick-add-link">${uiIcon(RELATED_KIND_ICONS[link.kind])}<span><small>${link.kind==='document'?'Documento asociado':RELATED_KIND_LABELS[link.kind]+' asociada'} al evento</small><strong>${esc(link.title)}</strong></span>${uiIcon('link')}</div>`:'';
  }
  function save(){
    if(!typed()&&!$('#captureTitle').value.trim()&&!session.noteTitle){toast('Escribe qué quieres guardar.');$('#quickAddText').focus();return;}
    if(session.type==='note'){
      const id=Number(NexoNative.saveNote(JSON.stringify({title:noteTitle(),body:typed(),category:'Notas',source:'notepad',noteTitleManual:!!session.noteTitle}))||0);
      if(!id){toast('No se pudo guardar la nota.');return;}
      clearCapture();dismiss();toast('Nota guardada','Abrir',()=>openNoteReader(id));refreshCurrent();return;
    }
    const date=$('#captureDate').value;
    if(session.type==='event'&&!date){
      session.open='when';draw();toast('Elige el día de la cita.');$('#quickDate')?.focus();return;
    }
    const back=session.back;
    commitCapture({onSaved:()=>{dismiss();if(back)back();else if(state.screen==='calendar'&&date)showDay(date);else refreshCurrent();}});
  }
  /** El calendario se queda en el día en que se ha guardado. */
  function showDay(iso){
    const [year,month]=iso.split('-').map(Number);
    state.calendarSelected=iso;state.calendarMonth=new Date(year,month-1,1);renderCalendar();
  }
  function moreOptions(){
    const {type,noteTitle:manual}=session,text=typed(),title=noteTitle();
    if(type==='note'){clearCapture();dismiss();navigate('panel',{panel:'notes'});openPanel('notes',{root:true});openNoteComposer(0,text,title,!!manual);return;}
    dismiss();
    $('#captureHeading').textContent=type==='event'?'Nueva cita':'Nueva tarea';
    navigate('save');refreshCaptureAlertEditor();updateCategorySelectIcon($('#captureCategory'));
  }

  /** options: text, type, date (AAAA-MM-DD), start y end (minutos del día), agenda (nunca propone nota),
      link ({kind,id,title}: nota, lista o documento que queda asociado) y back (a dónde volver). */
  function open(options={}){
    if(state.capturePendingLinks?.length&&!window.confirm('Hay vínculos preparados. ¿Descartarlos y empezar un elemento nuevo?'))return;
    clearCapture();
    const type=options.type||'event',date=options.date||'';
    session={type,initialType:type,typeChosen:!!options.type,date,start:options.start,end:options.end,agenda:!!options.agenda,
      open:'',link:options.link||null,back:options.back||null,initialText:String(options.text||''),noteTitle:'',medication:false,dirty:false,people:parseNative(NexoNative.getPeople(),[])||[]};
    state.capturePinnedDate=date;prefill();
    if(session.link){state.capturePendingLinks=[{...session.link}];markCaptureManual('type');$('#captureType').value='event';}
    show(options.text);
  }
  function show(text=''){
    openModal(session.link?'Crear evento':'Añadir a Nexo',`<div class="quick-add is-empty">
      <div class="quick-add-text"><textarea id="quickAddText" rows="2" aria-label="Escribe lo que quieres guardar" placeholder="¿Qué quieres guardar?">${esc(text)}</textarea><button id="quickAddVoice" type="button" aria-label="Dictar">${uiIcon('mic')}</button></div>
      ${session.link?linkHtml():`<div class="quick-add-types" role="group" aria-label="Tipo">${TYPES.map(([type,label])=>`<button type="button" data-quick-type="${type}">${label}</button>`).join('')}</div>`}
      <div id="quickAddFields"></div>
      <div class="quick-add-actions"><button id="quickAddMore" class="secondary-button" type="button">Más opciones</button><button id="quickAddSave" class="primary-button" type="button">${uiIcon('save')} Guardar</button></div>
    </div>`);
    const root=$('#modalBody .quick-add');
    $('#quickAddText').addEventListener('input',analyze);
    $('#quickAddVoice').addEventListener('click',()=>{
      // Lo ya corregido se conserva mientras se dicta.
      const text=typed();paused=session;session=null;closeModal(true);
      startManagedDictation('quick-add',{base:text,title:'Añadir a Nexo',hint:'Di qué quieres guardar. Nexo sacará la fecha, la hora y la categoría para que lo revises.'});
    });
    root.addEventListener('click',event=>{
      const button=event.target.closest('button');if(!button||!session)return;
      if(button.dataset.quickType){session.type=button.dataset.quickType;session.typeChosen=true;markCaptureManual('type');$('#captureType').value=session.type;analyze();}
      else if(button.dataset.quickEdit){
        const field=button.dataset.quickEdit;session.open=session.open===field?'':field;draw();
        (session.open?root.querySelector('.quick-add-editor :is(input,select,button)'):root.querySelector(`[data-quick-edit="${field}"]`))?.focus();
      }else if('quickMedication' in button.dataset){const text=typed();clearCapture();dismiss();openPanel('medications');openMedicationComposer(text);}
    });
    $('#quickAddMore').addEventListener('click',moreOptions);
    $('#quickAddSave').addEventListener('click',save);
    analyze();
    // Desde una nota ya está casi todo: si solo falta el día, se pide directamente.
    if(session.link&&!$('#captureDate').value){session.open='when';draw();}
    if(!text)setTimeout(()=>$('#quickAddText')?.focus(),60);
  }

  /** closeModal() pregunta antes de perder lo escrito. */
  function preventClose(){
    if(!session)return false;
    const changed=session.link?typed()!==session.initialText.trim()||session.dirty:typed()||session.dirty;
    if(changed&&!window.confirm('Hay algo sin guardar. ¿Descartarlo?'))return true;
    const {back}=session,screen=state.screen;
    session=null;clearCapture();
    // Al cancelar se vuelve a la nota, salvo que se haya ido a otro sitio.
    if(back)setTimeout(()=>{if(state.screen===screen&&$('#modal').classList.contains('hidden'))back();});
    return false;
  }
  function resume(text){session=paused;paused=null;if(session)show(text);else open({text});}
  window.NexoQuickAdd={open,preventClose,resume};
})();
