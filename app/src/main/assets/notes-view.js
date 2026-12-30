/* Nexo · Notas: índice, búsqueda y listado compacto.
   Solo lee con NexoNative.getNotes() y escribe fijado/etiquetas con autosaveNote().
   Se apoya en las utilidades globales de app.js ($, esc, escAttr, uiIcon…). */
(function(){
  'use strict';
  const ALL='',PINNED='*';
  const INDEX_LIMIT=16,LETTERS_FROM=24;
  const SORT_KEY='nexo-notes-sort-v1',INDEX_KEY='nexo-notes-index-v1';
  const remembered=key=>{try{return localStorage.getItem(key)||'';}catch(_){return '';}};
  const remember=(key,value)=>{try{localStorage.setItem(key,value);}catch(_){}};
  const view={query:'',filter:ALL,letter:'',indexAll:false,rows:[],
    alphabetical:remembered(SORT_KEY)==='az',indexOpen:remembered(INDEX_KEY)!=='closed'};

  const fold=value=>String(value??'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase('es');
  const flat=value=>String(value??'').replace(/\s+/g,' ').trim();
  const titleOf=note=>flat(note.title)||'Nota sin título';
  const touchedAt=note=>Number(note.updatedAt)||Number(note.createdAt)||0;
  const byTitle=(a,b)=>titleOf(a).localeCompare(titleOf(b),'es',{sensitivity:'base',numeric:true});
  const startOfDay=date=>new Date(date.getFullYear(),date.getMonth(),date.getDate());
  const capital=text=>text.charAt(0).toLocaleUpperCase('es')+text.slice(1);

  function labelsOf(note){
    const seen=new Set();
    return String(note?.tags||'').split(/[,;|#\n]+/).map(flat).filter(label=>{
      const key=fold(label);
      if(!key||seen.has(key))return false;
      seen.add(key);return true;
    });
  }
  function hasLabel(note,label){return labelsOf(note).some(other=>fold(other)===fold(label));}
  function allLabels(rows){
    const found=new Map();
    rows.forEach(note=>labelsOf(note).forEach(label=>{if(!found.has(fold(label)))found.set(fold(label),label);}));
    return [...found.values()].sort((a,b)=>a.localeCompare(b,'es',{sensitivity:'base'}));
  }

  /* Posición de la búsqueda en el texto original, aunque difieran tildes o mayúsculas. */
  function findRange(text,needle){
    if(!needle)return null;
    let folded='';const origin=[];let offset=0;
    for(const char of text){
      const part=fold(char);
      for(let i=0;i<part.length;i++)origin.push(offset);
      folded+=part;offset+=char.length;
    }
    const at=folded.indexOf(needle);
    if(at<0)return null;
    const end=at+needle.length;
    return [origin[at],end<origin.length?origin[end]:text.length];
  }
  function highlight(text,needle){
    const range=findRange(text,needle);
    if(!range)return esc(text);
    return esc(text.slice(0,range[0]))+'<mark>'+esc(text.slice(range[0],range[1]))+'</mark>'+esc(text.slice(range[1]));
  }
  function excerpt(body,needle){
    const text=flat(body),range=findRange(text,needle);
    const from=range&&range[0]>28?text.lastIndexOf(' ',range[0]-14)+1:0;
    return (from?'…':'')+text.slice(from,from+160);
  }

  function groupOf(note,now){
    const date=new Date(touchedAt(note)),today=startOfDay(now),monday=new Date(today);
    monday.setDate(today.getDate()-(today.getDay()+6)%7);
    if(date>=monday)return 'Esta semana';
    if(date.getFullYear()===now.getFullYear()&&date.getMonth()===now.getMonth())return 'Este mes';
    const month=capital(new Intl.DateTimeFormat('es-ES',{month:'long'}).format(date));
    return date.getFullYear()===now.getFullYear()?month:month+' '+date.getFullYear();
  }
  function shortDate(note,now){
    const time=touchedAt(note);if(!time)return '';
    const date=new Date(time),days=Math.round((startOfDay(now)-startOfDay(date))/86400000);
    if(days<=0)return 'Hoy';
    if(days===1)return 'Ayer';
    if(days<7)return capital(new Intl.DateTimeFormat('es-ES',{weekday:'short'}).format(date));
    const options={day:'numeric',month:'short'};
    if(date.getFullYear()!==now.getFullYear())options.year='2-digit';
    return new Intl.DateTimeFormat('es-ES',options).format(date);
  }
  function initialOf(note){
    const first=fold(titleOf(note)).replace(/^[^\p{L}\p{N}]+/u,'').charAt(0).toLocaleUpperCase('es');
    return /\p{L}/u.test(first)?first:'#';
  }

  function matches(){
    const needle=fold(flat(view.query));
    return view.rows.filter(note=>{
      if(view.filter===PINNED&&!note.favorite)return false;
      if(view.filter!==ALL&&view.filter!==PINNED&&!hasLabel(note,view.filter))return false;
      return !needle||fold(flat([note.title,note.body,labelsOf(note).join(' ')].join(' '))).includes(needle);
    });
  }

  function chipsHtml(){
    const labels=allLabels(view.rows),pinned=view.rows.filter(note=>note.favorite).length;
    if(!labels.length&&!pinned)return '';
    const chip=(value,label,count,icon='')=>`<button type="button" class="notes-chip" data-notes-filter="${escAttr(value)}" aria-pressed="${view.filter===value}">${icon}<span>${esc(label)}</span><small>${count}</small></button>`;
    return chip(ALL,'Todas',view.rows.length)
      +(pinned?chip(PINNED,'Fijadas',pinned,uiIcon('pushpin')):'')
      +labels.map(label=>chip(label,label,view.rows.filter(note=>hasLabel(note,label)).length)).join('');
  }

  function indexHtml(rows){
    const sorted=[...rows].sort(byTitle),letters=[...new Set(sorted.map(initialOf))];
    const useLetters=sorted.length>=LETTERS_FROM&&letters.length>1;
    if(!useLetters||!letters.includes(view.letter))view.letter='';
    const chosen=view.letter?sorted.filter(note=>initialOf(note)===view.letter):sorted;
    const shown=view.letter||view.indexAll||chosen.length<=INDEX_LIMIT+4?chosen:chosen.slice(0,INDEX_LIMIT);
    let last='';
    const links=shown.map(note=>{
      const initial=initialOf(note),fresh=initial!==last;last=initial;
      return `<li><button type="button" data-note-read="${Number(note.id)||0}"><i aria-hidden="true">${fresh?esc(initial):''}</i><span>${esc(titleOf(note))}</span></button></li>`;
    }).join('');
    const strip=useLetters?`<div class="notes-letters" role="group" aria-label="Elegir inicial">${letters.map(letter=>`<button type="button" data-notes-letter="${escAttr(letter)}" aria-pressed="${view.letter===letter}">${esc(letter)}</button>`).join('')}</div>`:'';
    const more=shown.length<chosen.length?`<button type="button" class="notes-index-more" data-notes-index-all>Ver los ${chosen.length} títulos</button>`
      :view.indexAll&&!view.letter&&chosen.length>INDEX_LIMIT+4?'<button type="button" class="notes-index-more" data-notes-index-less>Ver menos títulos</button>':'';
    return `<section class="notes-index" aria-label="Índice de notas">
      <button type="button" class="notes-index-head" data-notes-index-toggle aria-expanded="${view.indexOpen}" aria-controls="notesIndexBody">
        <strong>Índice</strong><small>${rows.length===1?'1 nota':rows.length+' notas'}, de la A a la Z</small>${uiIcon('right')}
      </button>
      <div id="notesIndexBody"${view.indexOpen?'':' hidden'}>${strip}<ul class="notes-index-list${shown.length<4?' notes-index-list--short':''}">${links}</ul>${more}</div>
    </section>`;
  }

  function rowHtml(note,needle,now,grouped){
    const labels=labelsOf(note).join(', '),body=excerpt(note.body,needle);
    return `<button type="button" class="notes-row" data-note-read="${Number(note.id)||0}">
      <span class="notes-row-head">${note.favorite&&!grouped?uiIcon('pushpin'):''}<strong>${highlight(titleOf(note),needle)}</strong>${Number(note.attachmentCount)>0?`<span class="notes-row-clip" role="img" aria-label="Con adjuntos">${window.NexoAttachments?.CLIP||''}</span>`:''}<time>${esc(shortDate(note,now))}</time></span>
      ${labels||body?`<span class="notes-row-text">${labels?`<b>${highlight(labels,needle)}</b>`:''}${highlight(body,needle)}</span>`:''}
    </button>`;
  }
  function listHtml(rows,needle){
    const now=new Date(),groups=new Map();
    const sorted=[...rows].sort(view.alphabetical?byTitle:(a,b)=>touchedAt(b)-touchedAt(a));
    const put=(name,note)=>{if(!groups.has(name))groups.set(name,[]);groups.get(name).push(note);};
    if(needle)sorted.forEach(note=>put('',note));
    else{
      sorted.filter(note=>note.favorite).forEach(note=>put('Fijadas',note));
      sorted.filter(note=>!note.favorite).forEach(note=>put(view.alphabetical?'De la A a la Z':groupOf(note,now),note));
    }
    return [...groups].map(([name,notes])=>`<section class="notes-group">${name?`<h2>${esc(name)}</h2>`:''}<div class="notes-rows">${notes.map(note=>rowHtml(note,needle,now,name==='Fijadas')).join('')}</div></section>`).join('');
  }

  function drawResults(){
    const target=$('#notesResults');if(!target)return;
    const needle=fold(flat(view.query)),rows=matches();
    $('#notesClear').hidden=!view.query;
    let html='';
    if(!view.rows.length)html='<div class="empty-state">Todavía no tienes notas. Pulsa «Nueva nota» para escribir una o el micrófono para dictarla.</div>';
    else if(!rows.length)html='<div class="empty-state">Ninguna nota coincide. Prueba con otra palabra o quita el filtro.</div>';
    else html=(needle?`<p class="notes-found" role="status">${rows.length===1?'1 nota encontrada':rows.length+' notas encontradas'}</p>`:indexHtml(rows))+listHtml(rows,needle);
    target.innerHTML=html;
    // Con la letra del sistema ampliada dos columnas parten los títulos: se pasa a una.
    const heading=target.querySelector('.notes-index-head strong');
    if(heading&&heading.offsetWidth>66)target.querySelector('.notes-index').classList.add('notes-index--large');
  }
  function drawChips(){
    const chips=$('#notesChips');if(!chips)return;
    const at=chips.scrollLeft;
    chips.innerHTML=chipsHtml();chips.hidden=!chips.innerHTML;chips.scrollLeft=at;
  }
  function drawSort(){
    const button=$('#notesSort');if(!button)return;
    button.textContent=view.alphabetical?'Orden: A-Z':'Orden: recientes';
  }

  function onClick(event){
    const target=event.target.closest('button');if(!target)return;
    const data=target.dataset;
    if(data.noteRead){openNoteReader(Number(data.noteRead));return;}
    if('notesFilter' in data){view.filter=data.notesFilter;view.letter='';view.indexAll=false;drawChips();drawResults();return;}
    if('notesIndexToggle' in data){view.indexOpen=!view.indexOpen;remember(INDEX_KEY,view.indexOpen?'open':'closed');}
    else if(data.notesLetter)view.letter=view.letter===data.notesLetter?'':data.notesLetter;
    else if('notesIndexAll' in data)view.indexAll=true;
    else if('notesIndexLess' in data)view.indexAll=false;
    else return;
    const attribute=target.getAttributeNames().find(name=>name.startsWith('data-notes-'));
    drawResults();
    // El índice se vuelve a dibujar: el foco debe seguir en el mismo control.
    [...document.querySelectorAll(`#notesResults [${attribute}]`)].find(el=>el.getAttribute(attribute)===target.getAttribute(attribute))?.focus({preventScroll:true});
  }

  function render(){
    view.rows=parseNative(NexoNative.getNotes(),[]);
    const known=view.filter===ALL||(view.filter===PINNED?view.rows.some(note=>note.favorite):view.rows.some(note=>hasLabel(note,view.filter)));
    if(!known)view.filter=ALL;
    $('#panelTitle').textContent='Notas';
    $('#panelSubtitle').textContent=view.rows.length===1?'1 nota guardada':view.rows.length+' notas guardadas';
    $('#panelAction').innerHTML='<button id="notesSort" class="notes-sort" type="button" aria-label="Cambiar el orden de las notas"></button>';
    $('#panelContent').innerHTML=`<div id="notesView" class="notes-view">
      <div class="notes-search">${uiIcon('search')}<input id="notesSearch" type="search" enterkeyhint="search" autocomplete="off" aria-label="Buscar en tus notas" placeholder="Buscar en título y texto" value="${escAttr(view.query)}"><button id="notesClear" type="button" aria-label="Borrar búsqueda">${uiIcon('close')}</button></div>
      <div id="notesChips" class="notes-chips" role="group" aria-label="Filtrar notas"></div>
      <div id="notesResults" class="notes-results"></div>
    </div>`;
    drawSort();drawChips();drawResults();
    $('#notesView').addEventListener('click',onClick);
    $('#notesSort').addEventListener('click',()=>{view.alphabetical=!view.alphabetical;remember(SORT_KEY,view.alphabetical?'az':'recent');drawSort();drawResults();});
    $('#notesSearch').addEventListener('input',event=>{view.query=event.target.value;drawResults();});
    $('#notesClear').addEventListener('click',()=>{view.query='';$('#notesSearch').value='';drawResults();$('#notesSearch').focus();});
  }
  function reset(){view.query='';view.filter=ALL;view.letter='';view.indexAll=false;}

  function setPinned(id,pinned){return !!NexoNative.autosaveNote(JSON.stringify({id:Number(id),favorite:!!pinned}));}

  function editLabels(note,onSaved){
    let chosen=labelsOf(note);
    const options=allLabels([note,...parseNative(NexoNative.getNotes(),[])]);
    const overlay=document.createElement('div');
    overlay.id='noteLabelsSheet';overlay.className='modal scope-overlay';
    overlay.innerHTML=`<form class="confirm-sheet scope-sheet notes-labels" role="dialog" aria-modal="true" aria-labelledby="noteLabelsTitle"><h2 id="noteLabelsTitle">Etiquetas</h2>
      <div class="notes-label-options" role="group" aria-label="Etiquetas de la nota"></div>
      <div class="notes-label-new"><input id="noteLabelNew" type="text" maxlength="30" autocomplete="off" aria-label="Nueva etiqueta" placeholder="Nueva etiqueta"><button class="secondary-button" type="button" data-label-add>Añadir</button></div>
      <div class="notes-label-actions"><button class="ghost-button" type="button" data-label-cancel>Cancelar</button><button class="primary-button" type="submit">${uiIcon('save')} Guardar</button></div></form>`;
    const input=overlay.querySelector('#noteLabelNew'),list=overlay.querySelector('.notes-label-options');
    const isChosen=label=>chosen.some(other=>fold(other)===fold(label));
    const draw=()=>{list.innerHTML=options.map(label=>`<button type="button" class="notes-chip" data-label="${escAttr(label)}" aria-pressed="${isChosen(label)}"><span>${esc(label)}</span></button>`).join('')||'<p class="muted">Crea una etiqueta para agrupar tus notas, por ejemplo Casa o Trabajo.</p>';};
    const add=()=>{
      labelsOf({tags:input.value}).forEach(label=>{
        if(!options.some(other=>fold(other)===fold(label)))options.push(label);
        if(!isChosen(label))chosen.push(options.find(other=>fold(other)===fold(label)));
      });
      input.value='';draw();
    };
    list.addEventListener('click',event=>{
      const label=event.target.closest('[data-label]')?.dataset.label;if(!label)return;
      chosen=isChosen(label)?chosen.filter(other=>fold(other)!==fold(label)):[...chosen,label];
      draw();[...list.children].find(el=>el.dataset.label===label)?.focus();
    });
    overlay.querySelector('[data-label-add]').addEventListener('click',()=>{add();input.focus();});
    overlay.querySelector('[data-label-cancel]').addEventListener('click',()=>overlay.remove());
    overlay.addEventListener('click',event=>{if(event.target===overlay)overlay.remove();});
    overlay.querySelector('form').addEventListener('submit',event=>{
      event.preventDefault();
      // Intro con texto pendiente añade la etiqueta; con el campo vacío, guarda.
      if(event.submitter===null||document.activeElement===input&&flat(input.value)){add();return;}
      add();
      if(!NexoNative.autosaveNote(JSON.stringify({id:Number(note.id),tags:chosen.join(', ')}))){toast('No se pudieron guardar las etiquetas.');return;}
      overlay.remove();onSaved?.();
    });
    draw();document.body.appendChild(overlay);
    if(!options.length)input.focus();
  }

  window.NexoNotes={render,reset,labelsOf,setPinned,editLabels};
})();
