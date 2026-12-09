/* ==========================================================================
   Nexo · Inicio como centro del día (3.8)
   --------------------------------------------------------------------------
   Una sola lectura nativa (getHomeDashboard) alimenta toda la pantalla:
     1. Foco: lo que está en curso o lo siguiente, con conflictos y ruta.
     2. Requiere atención: tareas vencidas y tomas de medicación pendientes,
        resolubles con una pulsación y con opción de deshacer.
     3. Agenda de hoy en orden cronológico, con la marca de «ahora».
     4. Próximos días, agrupados por fecha.
     5. Tareas sin fecha, para que no queden olvidadas.
   Depende de utilidades globales de app.js (esc, uiIcon, fmtTime, toast…).
   ========================================================================== */
(function(){
  'use strict';
  const DAY=86400000;
  const fmtWeekday=new Intl.DateTimeFormat('es-ES',{weekday:'long',day:'numeric',month:'long'});
  const fmtShortDay=new Intl.DateTimeFormat('es-ES',{weekday:'short',day:'numeric',month:'short'});

  function startOfDay(ms){const d=new Date(ms);d.setHours(0,0,0,0);return d.getTime();}
  function isTimed(item){return !(item.allDay===true||item.hasTime===false);}
  function isDone(item){return item.status==='done'||item.occurrenceStatus==='done';}
  function isTask(item){return item.type==='task';}
  function itemKey(item){return String(item.seriesId||item.id)+':'+String(item.occurrenceAt||item.dueAt||0);}
  function endOf(item){
    const due=Number(item.dueAt||0),end=Number(item.endAt||0);
    if(end>due)return end;
    const minutes=Number(item.durationMinutes||0);
    return minutes>0?due+minutes*60000:due+(isTimed(item)&&item.type==='event'?60*60000:0);
  }
  function titleOf(item){return String(item.title||(isTask(item)?'Tarea':'Evento'));}
  function categoryColor(item){
    try{return familyCategoryColor(typeof isVehicleReservation==='function'&&isVehicleReservation(item)?'Vehículos / ITV':item.category);}catch(_){return 'var(--nx-primary)';}
  }
  function categoryIcon(item){
    if(isTask(item))return 'tasks';
    try{return typeof isVehicleReservation==='function'&&isVehicleReservation(item)?'car':familyCategoryIcon(item.category);}catch(_){return 'calendar';}
  }
  function relative(ms,now){
    const diff=Math.round((ms-now)/60000);
    if(diff<=0)return 'ahora';
    if(diff<60)return 'en '+diff+' min';
    const h=Math.floor(diff/60),m=diff%60;
    if(h<6)return 'en '+h+' h'+(m?' '+m+' min':'');
    return 'a las '+fmtTime(ms);
  }
  function remaining(ms,now){
    const diff=Math.max(1,Math.round((ms-now)/60000));
    if(diff<60)return diff+' min';
    const h=Math.floor(diff/60),m=diff%60;return h+' h'+(m?' '+m+' min':'');
  }
  function dayLabel(ms,now){
    const d=startOfDay(ms),t=startOfDay(now);
    if(d===t)return 'Hoy';
    if(d===t+DAY)return 'Mañana';
    const raw=fmtShortDay.format(new Date(ms)).replace(/\./g,'');
    return raw.charAt(0).toLocaleUpperCase('es-ES')+raw.slice(1);
  }
  function timeRange(item){
    if(!isTimed(item))return 'Todo el día';
    const end=Number(item.endAt||0)>Number(item.dueAt)?Number(item.endAt):0;
    return fmtTime(item.dueAt)+(end?' – '+fmtTime(end):'');
  }
  function openTarget(item){
    const id=Number(item.seriesId||item.id),occ=Number(item.occurrenceAt||item.dueAt||0);
    openEventInAgenda(id,occ,!!item.recurring);
  }

  /** Pares de citas con hora que se solapan (tareas y avisos no ocupan agenda). */
  function findConflicts(items){
    const timed=items.filter(i=>isTimed(i)&&i.type==='event'&&!isDone(i)&&i.status!=='cancelled')
      .sort((a,b)=>Number(a.dueAt)-Number(b.dueAt));
    const map=new Map();
    for(let i=0;i<timed.length;i++)for(let j=i+1;j<timed.length;j++){
      const a=timed[i],b=timed[j];
      if(Number(b.dueAt)>=endOf(a))break;
      [[a,b],[b,a]].forEach(([x,y])=>{const k=itemKey(x);if(!map.has(k))map.set(k,[]);map.get(k).push(y);});
    }
    return map;
  }

  function setTaskDone(item,done){
    const id=Number(item.seriesId||item.id),occ=Number(item.occurrenceAt||item.dueAt||0);
    const r=parseNative(item.recurring
      ?NexoNative.setOccurrenceStatus(id,occ,done?'done':'pending')
      :NexoNative.updateItem(JSON.stringify({id,status:done?'done':'pending',statusManual:true})),{});
    return !!r.ok;
  }
  function completeTask(item,row){
    try{navigator.vibrate?.(12);}catch(_){}
    if(!setTaskDone(item,true)){toast('No se pudo completar la tarea.');return;}
    row?.classList.add('nx-home-row--leaving');
    setTimeout(()=>refreshCurrent(),row?220:0);
    toast('«'+titleOf(item)+'» completada','Deshacer',()=>{if(setTaskDone(item,false))refreshCurrent();},5000);
  }
  function setDose(dose,status,row){
    try{navigator.vibrate?.(12);}catch(_){}
    const ok=!!NexoNative.setMedicationDoseStatus(Number(dose.medicationId),Number(dose.scheduledAt),status);
    if(!ok){toast('No se pudo actualizar esa toma.');return;}
    row?.classList.add('nx-home-row--leaving');
    setTimeout(()=>refreshCurrent(),row?220:0);
    const name=String(dose.name||'Medicación');
    toast(name+(status==='taken'?' · toma registrada':' · toma omitida'),'Deshacer',()=>{
      if(NexoNative.setMedicationDoseStatus(Number(dose.medicationId),Number(dose.scheduledAt),'pending'))refreshCurrent();
    },5000);
  }

  /* ---------- Plantillas ---------- */
  function focusHtml(focus,conflicts,now){
    if(!focus){
      return '<section class="nx-focus nx-focus--calm" aria-label="Estado del día">'+
        '<span class="nx-focus__eyebrow">Día despejado</span>'+
        '<strong class="nx-focus__title">No tienes más compromisos hoy</strong>'+
        '<span class="nx-focus__meta">Aprovecha para planificar o descansar.</span>'+
        '<div class="nx-focus__actions"><button type="button" class="nx-chip-button" data-home-create="event">'+uiIcon('plus')+'Nuevo evento</button>'+
        '<button type="button" class="nx-chip-button" data-home-create="task">'+uiIcon('tasks')+'Nueva tarea</button></div></section>';
    }
    const {item,mode}=focus,due=Number(item.dueAt),end=endOf(item);
    const eyebrow=mode==='now'
      ?'<span class="nx-live-dot" aria-hidden="true"></span>En curso · termina en '+esc(remaining(end,now))
      :mode==='today'?'Siguiente · '+esc(relative(due,now))
      :'Próximo · '+esc(dayLabel(due,now))+(isTimed(item)?' a las '+esc(fmtTime(due)):'');
    const clash=(conflicts.get(itemKey(item))||[]).filter(x=>x!==item);
    const progress=mode==='now'&&end>due?Math.min(100,Math.max(2,Math.round((now-due)/(end-due)*100))):0;
    return '<section class="nx-focus" style="--nx-cat:'+escAttr(categoryColor(item))+'" aria-label="Lo siguiente">'+
      '<button type="button" class="nx-focus__main" data-home-open="focus">'+
        '<span class="nx-focus__eyebrow">'+eyebrow+'</span>'+
        '<strong class="nx-focus__title">'+esc(titleOf(item))+'</strong>'+
        '<span class="nx-focus__meta">'+uiIcon('clock')+esc(timeRange(item))+'</span>'+
        (item.locationText?'<span class="nx-focus__meta nx-focus__place">'+uiIcon('pin')+esc(item.locationText)+'</span>':'')+
        (progress?'<span class="nx-focus__progress" aria-hidden="true"><span style="width:'+progress+'%"></span></span>':'')+
      '</button>'+
      (clash.length?'<p class="nx-focus__conflict" role="note">'+uiIcon('clock')+'Coincide con '+esc(clash.map(titleOf).slice(0,2).join(' y '))+'</p>':'')+
      ((item.locationText||item.mapsUrl)?'<div class="nx-focus__actions"><button type="button" class="nx-chip-button" data-home-route="focus">'+uiIcon('pin')+'Cómo llegar</button></div>':'')+
    '</section>';
  }

  function attentionHtml(overdue,overdueCount,doses,now,lowStock){
    const rows=[];
    (lowStock||[]).forEach((m,i)=>{
      const n=Math.max(0,Math.floor(Number(m.stockQty)||0)),unit=String(m.stockUnit||'').trim()||(n===1?'unidad':'unidades');
      rows.push('<div class="nx-row nx-row--med">'+
        '<span class="nx-row__icon nx-row__icon--med">'+uiIcon('pill')+'</span>'+
        '<button type="button" class="nx-row__body nx-row__link" data-home-stock="'+i+'"><strong>Reponer '+esc(m.name||'medicación')+'</strong>'+
        '<small class="nx-text-danger">Quedan '+n+' '+esc(unit)+'</small></button>'+
      '</div>');
    });
    doses.forEach((d,i)=>{
      const late=Number(d.scheduledAt)<now-15*60000;
      rows.push('<div class="nx-row nx-row--med" data-home-dose-row="'+i+'">'+
        '<span class="nx-row__icon nx-row__icon--med">'+uiIcon('pill')+'</span>'+
        '<span class="nx-row__body"><strong>'+esc(d.name||'Medicación')+(d.dose?' <span class="nx-row__soft">'+esc(d.dose)+'</span>':'')+'</strong>'+
        '<small class="'+(late?'nx-text-danger':'')+'">'+(late?'Pendiente desde las ':'Toma de las ')+esc(fmtTime(d.scheduledAt))+'</small></span>'+
        '<button type="button" class="nx-pill-button" data-home-dose="'+i+'" data-home-dose-status="taken" aria-label="Marcar '+escAttr(d.name||'toma')+' como tomada">'+uiIcon('check')+'Tomada</button>'+
      '</div>');
    });
    overdue.forEach((t,i)=>{
      const days=Math.max(1,Math.round((startOfDay(now)-startOfDay(Number(t.dueAt)))/DAY));
      rows.push('<div class="nx-row nx-row--task" data-home-overdue-row="'+i+'">'+
        '<button type="button" class="nx-check" data-home-overdue="'+i+'" aria-label="Completar '+escAttr(titleOf(t))+'"></button>'+
        '<button type="button" class="nx-row__body nx-row__link" data-home-overdue-open="'+i+'"><strong>'+esc(titleOf(t))+'</strong>'+
        '<small class="nx-text-danger">Vencida '+(days===1?'ayer':'hace '+days+' días')+'</small></button>'+
      '</div>');
    });
    if(!rows.length)return '';
    const more=overdueCount>overdue.length?'<button type="button" class="nx-link-button" data-home-all="overdue">Ver las '+overdueCount+' tareas vencidas</button>':'';
    return '<section class="nx-block nx-block--attention" aria-labelledby="nxAttentionTitle">'+
      '<header class="nx-block__head"><h2 id="nxAttentionTitle">Requiere atención</h2><span class="nx-count">'+(doses.length+overdueCount+(lowStock||[]).length)+'</span></header>'+
      '<div class="nx-card">'+rows.join('')+'</div>'+more+'</section>';
  }

  function agendaRow(item,index,conflicts,now){
    const timed=isTimed(item),task=isTask(item),done=isDone(item);
    const past=!done&&timed&&endOf(item)<now;
    const clash=conflicts.has(itemKey(item));
    const live=timed&&item.type==='event'&&Number(item.dueAt)<=now&&endOf(item)>now&&!done;
    const time=!timed&&task?'<span class="nx-time" aria-hidden="true"></span>':timed?'<span class="nx-time"><strong>'+esc(fmtTime(item.dueAt))+'</strong>'+(Number(item.endAt)>Number(item.dueAt)?'<small>'+esc(fmtTime(item.endAt))+'</small>':'')+'</span>'
      :'<span class="nx-time nx-time--allday"><strong>Día</strong><small>entero</small></span>';
    const lead=task
      ?'<button type="button" class="nx-check'+(done?' is-done':'')+'" data-home-task="'+index+'" aria-label="'+(done?'Marcar pendiente ':'Completar ')+escAttr(titleOf(item))+'"></button>'
      :'<span class="nx-bar" aria-hidden="true"></span>';
    return '<div class="nx-row nx-row--agenda'+(done?' is-done':'')+(past?' is-past':'')+(live?' is-live':'')+'" style="--nx-cat:'+escAttr(categoryColor(item))+'">'+
      time+lead+
      '<button type="button" class="nx-row__body nx-row__link" data-home-agenda="'+index+'">'+
        '<strong>'+esc(titleOf(item))+'</strong>'+
        '<small>'+(item.locationText?uiIcon('pin')+esc(item.locationText):esc(task?'Tarea':typeof categoryLabel==='function'?categoryLabel(item.category):''))+'</small>'+
      '</button>'+
      (clash?'<span class="nx-flag" title="Se solapa con otra cita" aria-label="Se solapa con otra cita">'+uiIcon('clock')+'</span>':'')+
    '</div>';
  }

  function agendaHtml(items,conflicts,now){
    let html='',nowPlaced=false;
    items.forEach((item,i)=>{
      if(!nowPlaced&&isTimed(item)&&Number(item.dueAt)>now){
        if(i>0)html+='<div class="nx-now" role="separator" aria-label="Ahora, '+esc(fmtTime(now))+'"><span>'+esc(fmtTime(now))+'</span></div>';
        nowPlaced=true;
      }
      html+=agendaRow(item,i,conflicts,now);
    });
    const pending=items.filter(i=>!isDone(i)&&!(isTimed(i)&&endOf(i)<now)).length;
    return '<section class="nx-block" aria-labelledby="nxTodayTitle">'+
      '<header class="nx-block__head"><h2 id="nxTodayTitle">Agenda de hoy</h2>'+
      (items.length?'<button type="button" class="nx-link-button" data-home-day>Día completo'+uiIcon('right')+'</button>':'')+'</header>'+
      (items.length?'<div class="nx-card nx-card--agenda">'+html+'</div>'
        :'<div class="nx-card nx-empty"><span>Nada programado para hoy.</span><button type="button" class="nx-link-button" data-home-create="event">Añadir'+uiIcon('plus')+'</button></div>')+
      (items.length&&!pending?'<p class="nx-footnote">Todo lo de hoy está hecho o ya ha pasado.</p>':'')+
    '</section>';
  }

  function upcomingHtml(items,now){
    if(!items.length)return '';
    const groups=new Map();
    items.forEach((item,i)=>{const k=dayLabel(Number(item.dueAt),now);if(!groups.has(k))groups.set(k,[]);groups.get(k).push([item,i]);});
    let html='';
    groups.forEach((rows,label)=>{
      html+='<div class="nx-day-group"><span class="nx-day-label">'+esc(label)+'</span>'+rows.map(([item,i])=>
        '<button type="button" class="nx-row nx-row--compact nx-row__link" data-home-upcoming="'+i+'" style="--nx-cat:'+escAttr(categoryColor(item))+'">'+
          '<span class="nx-dot" aria-hidden="true"></span>'+
          '<span class="nx-row__body"><strong>'+esc(titleOf(item))+'</strong></span>'+
          '<span class="nx-row__aside">'+(isTimed(item)?esc(fmtTime(item.dueAt)):'Todo el día')+'</span>'+
        '</button>').join('')+'</div>';
    });
    return '<section class="nx-block" aria-labelledby="nxUpcomingTitle">'+
      '<header class="nx-block__head"><h2 id="nxUpcomingTitle">Próximos días</h2><button type="button" class="nx-link-button" data-home-calendar>Calendario'+uiIcon('right')+'</button></header>'+
      '<div class="nx-card">'+html+'</div></section>';
  }

  function undatedHtml(tasks,count){
    if(!count)return '';
    return '<section class="nx-block" aria-labelledby="nxUndatedTitle">'+
      '<header class="nx-block__head"><h2 id="nxUndatedTitle">Tareas sin fecha</h2><span class="nx-count">'+count+'</span></header>'+
      '<div class="nx-card">'+tasks.slice(0,3).map((t,i)=>
        '<div class="nx-row nx-row--task" data-home-undated-row="'+i+'">'+
          '<button type="button" class="nx-check" data-home-undated="'+i+'" aria-label="Completar '+escAttr(titleOf(t))+'"></button>'+
          '<button type="button" class="nx-row__body nx-row__link" data-home-undated-open="'+i+'"><strong>'+esc(titleOf(t))+'</strong></button>'+
        '</div>').join('')+'</div>'+
      (count>3?'<button type="button" class="nx-link-button" data-home-all="undated">Ver las '+count+' tareas sin fecha</button>':'')+
    '</section>';
  }

  function summaryText(todayItems,overdueCount,doses,now){
    const left=todayItems.filter(i=>!isDone(i)&&!isTask(i)&&!(isTimed(i)&&endOf(i)<now)).length;
    const tasks=todayItems.filter(i=>isTask(i)&&!isDone(i)).length;
    const parts=[];
    parts.push(left?left+(left===1?' cita pendiente':' citas pendientes'):'Sin citas pendientes');
    if(tasks)parts.push(tasks+(tasks===1?' tarea':' tareas'));
    if(overdueCount)parts.push(overdueCount+(overdueCount===1?' vencida':' vencidas'));
    if(doses.length)parts.push(doses.length+(doses.length===1?' toma':' tomas'));
    return parts.join(' · ');
  }

  /* ---------- Render principal ---------- */
  function render(dashboard){
    const host=document.getElementById('nxHomeToday');
    if(!host)return;
    const now=Date.now(),todayStart=startOfDay(now),tomorrowStart=todayStart+DAY;
    const todayItems=(Array.isArray(dashboard.today)?dashboard.today:[])
      .slice().sort((a,b)=>{
        const at=isTimed(a)?1:0,bt=isTimed(b)?1:0;
        if(at!==bt)return at-bt;                      // Día completo primero
        return Number(a.dueAt)-Number(b.dueAt);
      });
    const overdue=Array.isArray(dashboard.overdueTasks)?dashboard.overdueTasks:[];
    const overdueCount=Math.max(overdue.length,Number(dashboard.overdueTaskCount||0));
    const undated=Array.isArray(dashboard.undatedTasks)?dashboard.undatedTasks:[];
    const undatedCount=Math.max(undated.length,Number(dashboard.undatedTaskCount||0));
    const doses=(Array.isArray(dashboard.medicationToday)?dashboard.medicationToday:[])
      .filter(d=>(d.status==='pending'||d.status==='snoozed'||!d.status)&&Number(d.scheduledAt)<=now+60*60000);
    const upcoming=(Array.isArray(dashboard.upcoming)?dashboard.upcoming:[])
      .filter(i=>Number(i.dueAt)>=tomorrowStart).slice(0,6);
    const conflicts=findConflicts(todayItems);
    const lowStock=Array.isArray(dashboard.medicationLowStock)?dashboard.medicationLowStock.slice(0,3):[];

    // Foco: en curso → siguiente de hoy → primero de los próximos días.
    let focus=null;
    const live=todayItems.find(i=>isTimed(i)&&i.type==='event'&&!isDone(i)&&Number(i.dueAt)<=now&&endOf(i)>now);
    if(live)focus={item:live,mode:'now'};
    else{
      const next=todayItems.find(i=>isTimed(i)&&!isDone(i)&&Number(i.dueAt)>now);
      if(next)focus={item:next,mode:'today'};
      else if(upcoming[0])focus={item:upcoming[0],mode:'later'};
    }

    const dateText=fmtWeekday.format(new Date(now));
    host.innerHTML=
      '<header class="nx-hero">'+
        '<h1 class="nx-hero__date">'+esc(dateText.charAt(0).toLocaleUpperCase('es-ES')+dateText.slice(1))+'</h1>'+
        '<p class="nx-hero__summary">'+esc(summaryText(todayItems,overdueCount,doses,now))+'</p>'+
      '</header>'+
      focusHtml(focus,conflicts,now)+
      attentionHtml(overdue.slice(0,4),overdueCount,doses,now,lowStock)+
      agendaHtml(todayItems,conflicts,now)+
      upcomingHtml(upcoming,now)+
      undatedHtml(undated,undatedCount);

    const q=sel=>host.querySelectorAll(sel);
    q('[data-home-open="focus"]').forEach(b=>b.addEventListener('click',()=>openTarget(focus.item)));
    q('[data-home-route="focus"]').forEach(b=>b.addEventListener('click',()=>openEventLocation(focus.item)));
    q('[data-home-create]').forEach(b=>b.addEventListener('click',()=>{
      prepareQuickNoteForType(b.dataset.homeCreate==='task'?'task':'event',isoDateLocal(new Date()));
    }));
    q('[data-home-dose]').forEach(b=>b.addEventListener('click',()=>{
      const i=Number(b.dataset.homeDose);setDose(doses[i],b.dataset.homeDoseStatus,b.closest('.nx-row'));
    }));
    q('[data-home-overdue]').forEach(b=>b.addEventListener('click',()=>completeTask(overdue[Number(b.dataset.homeOverdue)],b.closest('.nx-row'))));
    q('[data-home-stock]').forEach(b=>b.addEventListener('click',()=>{const m=lowStock[Number(b.dataset.homeStock)];if(m&&typeof openMedication==='function'){openPanel('medications');setTimeout(()=>openMedication(Number(m.id)),40);}}));
    q('[data-home-overdue-open]').forEach(b=>b.addEventListener('click',()=>openTarget(overdue[Number(b.dataset.homeOverdueOpen)])));
    q('[data-home-undated]').forEach(b=>b.addEventListener('click',()=>completeTask(undated[Number(b.dataset.homeUndated)],b.closest('.nx-row'))));
    q('[data-home-undated-open]').forEach(b=>b.addEventListener('click',()=>openTarget(undated[Number(b.dataset.homeUndatedOpen)])));
    q('[data-home-task]').forEach(b=>b.addEventListener('click',()=>{
      const item=todayItems[Number(b.dataset.homeTask)];
      if(isDone(item)){if(setTaskDone(item,false))refreshCurrent();}
      else completeTask(item,null);
    }));
    q('[data-home-agenda]').forEach(b=>b.addEventListener('click',()=>openTarget(todayItems[Number(b.dataset.homeAgenda)])));
    q('[data-home-upcoming]').forEach(b=>b.addEventListener('click',()=>openTarget(upcoming[Number(b.dataset.homeUpcoming)])));
    q('[data-home-day]').forEach(b=>b.addEventListener('click',()=>openHomeToday()));
    q('[data-home-calendar]').forEach(b=>b.addEventListener('click',()=>navigate('calendar')));
    q('[data-home-all]').forEach(b=>b.addEventListener('click',()=>{
      state.appointmentsWindow='';state.appointmentsFilter=b.dataset.homeAll==='undated'?'undated':'pending';
      openPanel('appointments');
    }));
  }

  // Mantiene vivo el foco («en curso», «en 12 min») sin releer la base de datos.
  let tick=null;
  function scheduleTick(){
    clearInterval(tick);
    tick=setInterval(()=>{
      if(document.hidden||typeof state==='undefined'||state.screen!=='today'||state.homeTimelineVisible)return;
      if(state.homeDashboardCache)render(state.homeDashboardCache);
    },60000);
  }

  window.NexoHome={render(dashboard){state.homeDashboardCache=dashboard;render(dashboard);scheduleTick();},findConflicts,endOf};
})();

// app.js puede pintar Inicio antes de que este archivo termine de cargar.
if(typeof state!=='undefined'&&state.screen==='today'&&typeof renderToday==='function'&&!document.querySelector('#nxHomeToday .nx-hero'))renderToday();
