/* Nexo 3.7.95 · Cuatro vistas de calendario sin modificar el almacenamiento nativo. */
(function(){
  'use strict';
  const VIEWS=['month','week','day','agenda'];
  const MINUTE_HEIGHT=0.95;
  const two=n=>String(n).padStart(2,'0');
  const dateIso=d=>d.getFullYear()+'-'+two(d.getMonth()+1)+'-'+two(d.getDate());
  const dateOf=iso=>new Date(iso+'T12:00:00');
  const dayAfter=(iso,days)=>{const d=dateOf(iso);d.setDate(d.getDate()+days);return dateIso(d);};
  const weekStart=iso=>{const d=dateOf(iso);d.setDate(d.getDate()-(d.getDay()+6)%7);return dateIso(d);};
  const dayName=iso=>new Intl.DateTimeFormat('es-ES',{weekday:'short',day:'numeric',month:'short'}).format(dateOf(iso));
  const longDay=iso=>new Intl.DateTimeFormat('es-ES',{weekday:'long',day:'numeric',month:'long'}).format(dateOf(iso));
  const timed=item=>item.allDay!==true&&item.hasTime!==false;
  const isTask=item=>item.type==='task'||categoryLabel(item.category)==='Tarea / Recado';
  const isDone=item=>item.status==='done'||item.occurrenceStatus==='done';
  const element=id=>document.getElementById(id);
  const eventIdentity=i=>String(i.seriesId||i.id)+':'+String(i.occurrenceAt||0);
  const labelTime=i=>timed(i)?new Intl.DateTimeFormat('es-ES',{hour:'2-digit',minute:'2-digit'}).format(new Date(Number(i.dueAt))):'Sin hora';
  const color=i=>familyCategoryColor(i.category);
  const icon=i=>uiIcon(isTask(i)?'tasks':familyCategoryIcon(i.category));
  function load(){
    try{
      const stored=NexoNative.getCalendarViewPreference();
      if(VIEWS.includes(stored))state.calendarView=stored;
    }catch(_){}
    syncSelector();
  }
  function persist(view){
    try{NexoNative.setCalendarViewPreference(view);}catch(_){}
  }
  function syncSelector(){
    const view=VIEWS.includes(state.calendarView)?state.calendarView:'month';
    const bar=element('calendarViewSwitch');
    if(!bar)return;
    bar.hidden=view==='day';
    bar.querySelectorAll('[data-calendar-view]').forEach(b=>{
      const on=b.dataset.calendarView===view;
      b.classList.toggle('is-active',on);b.setAttribute('aria-selected',String(on));b.tabIndex=on?0:-1;
    });
  }
  function showRegions(view){
    const regions={month:'calendarMonthRegion',week:'calendarWeekView',day:'calendarDayRegion',agenda:'calendarAgendaView'};
    Object.entries(regions).forEach(([name,id])=>{const node=element(id);if(node)node.hidden=name!==view;});
    const back=element('calendarBackToMonth');
    // Semana y Agenda ya ofrecen «Mes» en el selector: solo el día necesita «atrás».
    if(back)back.hidden=view!=='day';
    syncSelector();
  }
  function setView(view,remember=true){
    if(!VIEWS.includes(view))return;
    // El día recuerda desde qué vista se abrió para volver a ella (contexto conservado).
    if(view==='day'&&state.calendarView!=='day')state.calendarDayOrigin=state.calendarView;
    state.calendarView=view;
    if(remember)persist(view);
    showRegions(view);
    renderCalendar();
  }
  function shift(delta){
    const view=state.calendarView;
    if(view==='month'){changeCalendarMonth(delta);return;}
    const jump=view==='week'?7:view==='agenda'?21:1;
    state.calendarSelected=dayAfter(state.calendarSelected||dateIso(new Date()),delta*jump);
    const d=dateOf(state.calendarSelected);
    state.calendarMonth=new Date(d.getFullYear(),d.getMonth(),1);
    renderCalendar();
  }
  function query(startIso,endIsoExclusive){
    try{
      const items=parseNative(NexoNative.getCalendar(dateOf(startIso).setHours(0,0,0,0),dateOf(endIsoExclusive).setHours(0,0,0,0)-1),[]);
      return Array.isArray(items)?items.filter(i=>Number(i.dueAt)>0):[];
    }catch(_){return [];}
  }
  function inDay(items,iso){
    const result=new Map();
    items.filter(i=>itemCoversIsoDate(i,iso)).forEach(i=>result.set(eventIdentity(i),i));
    return [...result.values()].sort((a,b)=>Number(a.dueAt)-Number(b.dueAt));
  }
  function openDetail(i){
    if(!i)return;
    openEventInAgenda(Number(i.seriesId||i.id),Number(i.occurrenceAt||i.dueAt),!!i.recurring||(i.recurrence&&i.recurrence!=='none'));
  }
  /** El mismo símbolo, con la rayita si la cita la comparte la otra persona. */
  function sharedIcon(i){
    return i.shareFrom?'<span class="calendar-item--received" title="'+escAttr('Compartida por '+i.shareFrom)+'">'+icon(i)+'</span>':icon(i);
  }
  function itemButton(i,extraClass=''){
    return '<button type="button" class="calendar-agenda-item '+extraClass+(isDone(i)?' calendar-item-done':'')+'" data-calendar-item="'+escAttr(eventIdentity(i))+'" style="--calendar-item-color:'+color(i)+'">'+
      '<span class="calendar-agenda-item-time">'+(timed(i)?esc(labelTime(i)):(isTask(i)?'Tarea':'Todo el día'))+'</span>'+
      '<span class="calendar-agenda-item-label">'+sharedIcon(i)+'<strong>'+esc(i.title||'Sin título')+'</strong></span></button>';
  }
  function bindItems(root,items){
    const byKey=new Map(items.map(i=>[eventIdentity(i),i]));
    root.querySelectorAll('[data-calendar-item]').forEach(btn=>btn.addEventListener('click',()=>openDetail(byKey.get(btn.dataset.calendarItem))));
  }
  function renderAgenda(items,selected){
    const host=element('calendarAgendaView');
    if(!host)return;
    let markup='';
    for(let j=0;j<21;j++){
      const iso=dayAfter(selected,j),events=inDay(items,iso);
      if(!events.length)continue;
      markup+='<section class="calendar-agenda-group"><h3>'+esc(longDay(iso))+'</h3>'+
        events.map(i=>itemButton(i)).join('')+'</section>';
    }
    host.innerHTML=markup||'<p class="calendar-empty">Sin eventos ni tareas fechadas en estos 21 días.</p>';
    bindItems(host,items);
  }
  /* Semana 3.8 · planificador por días pensado para móvil: carga de cada día,
     día completo, citas con hora, tareas y solapes, sin columnas ilegibles. */
  const PLAN_START=7*60,PLAN_END=22*60;
  function busyMinutes(entries,iso){
    const dayStart=new Date(iso+'T00:00:00').getTime();
    const ranges=entries.filter(i=>timed(i)&&i.type==='event'&&!isDone(i)).map(i=>{
      const s=Math.max(0,Math.round((Number(i.dueAt)-dayStart)/60000));
      const e=Math.min(1440,Math.round((itemEffectiveEndAt(i)-dayStart)/60000));
      return [Math.max(PLAN_START,s),Math.min(PLAN_END,Math.max(e,s+30))];
    }).filter(([s,e])=>e>s).sort((x,y)=>x[0]-y[0]);
    let total=0,cur=null;
    ranges.forEach(r=>{if(!cur||r[0]>cur[1]){if(cur)total+=cur[1]-cur[0];cur=r.slice();}else cur[1]=Math.max(cur[1],r[1]);});
    if(cur)total+=cur[1]-cur[0];
    return total;
  }
  function renderWeek(items,selected){
    const host=element('calendarWeekView');
    if(!host)return;
    const start=weekStart(selected),today=dateIso(new Date()),days=[];
    for(let j=0;j<7;j++){
      const iso=dayAfter(start,j),entries=inDay(items,iso);
      const allDay=entries.filter(i=>!timed(i)),timedItems=entries.filter(timed);
      const conflicts=window.NexoHome?.findConflicts?window.NexoHome.findConflicts(entries):new Map();
      const clashKey=i=>String(i.seriesId||i.id)+':'+String(i.occurrenceAt||i.dueAt||0);
      const busy=busyMinutes(entries,iso),load=Math.round(busy/(PLAN_END-PLAN_START)*100);
      const loadLabel=busy?(busy>=60?Math.floor(busy/60)+' h'+(busy%60?' '+busy%60+' min':''):busy+' min')+' ocupadas':'Libre';
      const d=dateOf(iso);
      const row=i=>{
        const task=isTask(i),clash=conflicts.has(clashKey(i));
        const end=timed(i)&&itemEffectiveEndAt(i)>Number(i.dueAt)?' – '+new Intl.DateTimeFormat('es-ES',{hour:'2-digit',minute:'2-digit'}).format(new Date(itemEffectiveEndAt(i))):'';
        return '<button type="button" class="nx-week-item'+(isDone(i)?' is-done':'')+(task?' is-task':'')+'" data-calendar-item="'+escAttr(eventIdentity(i))+'" style="--calendar-item-color:'+color(i)+'">'+
          '<span class="nx-week-item__time'+(task&&!isDone(i)&&iso<today?' is-overdue':'')+'">'+(timed(i)?esc(labelTime(i)+end):task?(!isDone(i)&&iso<today?'Vencida':'Tarea'):'Todo el día')+'</span>'+
          '<span class="nx-week-item__title">'+sharedIcon(i)+'<strong>'+esc(i.title||'Sin título')+'</strong></span>'+
          (clash?'<span class="nx-week-item__clash" aria-label="Se solapa con otra cita" title="Se solapa con otra cita">'+uiIcon('clock')+'</span>':'')+
        '</button>';
      };
      days.push('<section class="nx-week-day'+(iso===today?' is-today':'')+(iso<today?' is-past':'')+'" aria-label="'+escAttr(longDay(iso))+'">'+
        '<header class="nx-week-day__head">'+
          '<button type="button" class="nx-week-day__date" data-calendar-date="'+iso+'" aria-label="Abrir '+escAttr(longDay(iso))+'">'+
            '<span class="nx-week-day__weekday">'+esc(new Intl.DateTimeFormat('es-ES',{weekday:'short'}).format(d).replace('.',''))+'</span>'+
            '<strong>'+d.getDate()+'</strong></button>'+
          '<div class="nx-week-day__load"><span class="nx-week-day__bar" aria-hidden="true"><span style="width:'+Math.min(100,load)+'%"></span></span>'+
            '<small>'+esc(entries.length?entries.length+(entries.length===1?' elemento':' elementos')+' · '+loadLabel:'Sin planes')+'</small></div>'+
          '<button type="button" class="nx-week-day__add" data-calendar-add="'+iso+'" aria-label="Añadir el '+escAttr(longDay(iso))+'">'+uiIcon('plus')+'</button>'+
        '</header>'+
        (entries.length?'<div class="nx-week-day__items">'+allDay.map(row).join('')+timedItems.map(row).join('')+'</div>':'')+
      '</section>');
    }
    host.innerHTML='<div class="nx-week">'+days.join('')+'</div>';
    host.querySelectorAll('[data-calendar-date]').forEach(btn=>btn.addEventListener('click',()=>{state.calendarSelected=btn.dataset.calendarDate;setView('day');}));
    host.querySelectorAll('[data-calendar-add]').forEach(btn=>btn.addEventListener('click',()=>{
      state.calendarSelected=btn.dataset.calendarAdd;
      openCalendarQuickCreate(btn.dataset.calendarAdd);
    }));
    bindItems(host,items);
  }
  function render(){
    const selected=/^\d{4}-\d{2}-\d{2}$/.test(String(state.calendarSelected||''))?state.calendarSelected:dateIso(new Date());
    state.calendarSelected=selected;
    const view=VIEWS.includes(state.calendarView)?state.calendarView:'month';
    showRegions(view);
    if(view==='month')return;
    const start=view==='week'?weekStart(selected):selected;
    const end=dayAfter(start,view==='week'?7:view==='agenda'?21:1);
    const data=query(start,end);
    state.calendarItems=data;
    const title=view==='week'?'Semana del '+dayName(start):view==='day'?dayName(selected):'Agenda · '+dayName(start);
    element('calendarMonthTitle').textContent=title.replace(/^./,c=>c.toUpperCase());
    element('calendarMonthPickerBtn').setAttribute('aria-label','Seleccionar fecha. '+title);
    requestHolidayYears([...new Set([Number(start.slice(0,4)),Number(end.slice(0,4))])]);
    if(view==='day'){
      renderCalendarDay();
    }else if(view==='week'){
      renderWeek(data,selected);
    }else renderAgenda(data,selected);
  }
  function init(){
    load();
    element('calendarViewSwitch')?.querySelectorAll('[data-calendar-view]').forEach(b=>b.addEventListener('click',()=>{
      if(b.dataset.calendarView===state.calendarView)return;
      if(b.dataset.calendarView==='month'&&typeof returnCalendarToMonth==='function'){returnCalendarToMonth();syncSelector();return;}
      setView(b.dataset.calendarView);
    }));
    ['calendarWeekView','calendarDayRegion','calendarAgendaView'].forEach(id=>{
      const host=element(id);
      if(host&&typeof attachMonthSwipe==='function')attachMonthSwipe(host,()=>shift(-1),()=>shift(1));
    });
  }
  window.NexoCalendarViews={init,load,render,shift,setView,showRegions};
})();
