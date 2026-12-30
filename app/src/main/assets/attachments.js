'use strict';
/* Adjuntos de notas y eventos: sección con miniaturas, selector de origen y visor de fotos. */
window.NexoAttachments=(function(){
  const NOTE_DRAFT=-1,MAX_ZOOM=5;
  let viewer=null,busyOwner=0;

  const draw=paths=>'<svg class="ui-icon ui-icon--line" viewBox="0 0 24 24" aria-hidden="true">'+paths+'</svg>';
  const CLIP=draw('<path d="M20.5 11.5l-8.6 8.6a5.4 5.4 0 0 1-7.7-7.7l8.9-8.9a3.6 3.6 0 0 1 5.1 5.1l-8.9 8.9a1.8 1.8 0 0 1-2.6-2.6l8.2-8.1"/>');
  const CAMERA=draw('<path d="M4 8h3l1.6-2.5h6.8L17 8h3a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 20 19H4a1.5 1.5 0 0 1-1.500-1.500v-8A1.5 1.5 0 0 1 4 8z"/><circle cx="12" cy="13" r="3.6"/>');
  const GALLERY=draw('<rect x="3.500" y="4.500" width="17" height="15" rx="2"/><circle cx="8.800" cy="9.700" r="1.500"/><path d="M4 17l4.800-4.300 3.400 3 3.300-3.700 4.500 4.700"/>');

  const list=owner=>parseNative(NexoNative.getAttachments(Number(owner)),[]);
  const photosOf=rows=>rows.filter(row=>row.photo);
  const drafts=()=>list(NOTE_DRAFT);
  const isNote=owner=>Number(owner)===NOTE_DRAFT||!!document.querySelector('.note-reader,.note-compose');

  function sizeLabel(bytes){
    const kb=Math.max(1,Math.round((Number(bytes)||0)/1024));
    return kb<1024?kb+' KB':(kb/1024).toFixed(1).replace('.',',')+' MB';
  }
  function kindLabel(row){
    const extension=String(row.name||'').match(/\.([a-z0-9]{1,5})$/i)?.[1];
    return extension?extension.toLocaleUpperCase('es-ES'):'Archivo';
  }

  // ── Sección ────────────────────────────────────────────────────────

  function innerHtml(owner,hint){
    const rows=list(owner),photos=photosOf(rows),files=rows.filter(row=>!row.photo),busy=busyOwner===Number(owner);
    return '<div class="attachments-head">'+CLIP+'<strong>Adjuntos</strong>'+(rows.length?'<small>'+rows.length+'</small>':'')+
      '<button type="button" data-attachment-add'+(busy?' disabled':'')+'>'+(busy?'Añadiendo…':uiIcon('plus')+' Añadir')+'</button></div>'+
      (hint&&rows.length?'<p class="attachments-hint">'+esc(hint)+'</p>':'')+
      (photos.length?'<div class="attachments-grid">'+photos.map((row,index)=>
        '<button type="button" data-attachment-photo="'+Number(row.id)+'" aria-label="Ver foto '+(index+1)+' de '+photos.length+'">'+
        '<img src="'+escAttr(row.url)+'" alt="" loading="lazy" decoding="async"></button>').join('')+'</div>':'')+
      files.map(row=>'<div class="attachments-file"><button type="button" class="attachments-file-open" data-attachment-open="'+Number(row.id)+'"'+(row.available?'':' disabled')+'>'+
        uiIcon('file')+'<span><b>'+esc(row.name)+'</b><small>'+(row.available?esc(kindLabel(row)+' · '+sizeLabel(row.size)):'Archivo no disponible')+'</small></span></button>'+
        '<button type="button" class="attachments-file-more" data-attachment-more="'+Number(row.id)+'" aria-label="Opciones de '+escAttr(row.name)+'">'+uiIcon('more')+'</button></div>').join('');
  }
  function sectionHtml(owner,hint=''){
    return '<section class="attachments" aria-label="Adjuntos" data-attachments="'+Number(owner)+'" data-attachments-hint="'+escAttr(hint)+'">'+innerHtml(owner,hint)+'</section>';
  }
  function refresh(owner){
    document.querySelectorAll('[data-attachments="'+Number(owner)+'"]').forEach(section=>{
      section.innerHTML=innerHtml(owner,section.dataset.attachmentsHint||'');
    });
  }
  const ownerOf=element=>Number(element.closest('[data-attachments]')?.dataset.attachments)||0;

  // ── Añadir y opciones ──────────────────────────────────────────────

  function sheet(title,options,onChoose){
    const overlay=document.createElement('div'),focus=document.activeElement;
    overlay.id='attachmentSheet';overlay.className='modal scope-overlay attachments-overlay';
    overlay.innerHTML='<div class="confirm-sheet scope-sheet" role="dialog" aria-modal="true" aria-labelledby="attachmentSheetTitle"><h2 id="attachmentSheetTitle">'+esc(title)+'</h2><div class="attachments-options">'+
      options.map(option=>'<button type="button" data-choice="'+option.id+'"'+(option.danger?' class="is-danger"':'')+'><i>'+option.icon+'</i><span><b>'+esc(option.label)+'</b>'+(option.detail?'<small>'+esc(option.detail)+'</small>':'')+'</span></button>').join('')+
      '</div><button type="button" class="ghost-button attachments-cancel" data-choice="">Cancelar</button></div>';
    overlay.addEventListener('click',event=>{
      const choice=event.target.closest('[data-choice]');
      if(!choice&&event.target!==overlay)return;
      overlay.remove();focus?.isConnected&&focus.focus({preventScroll:true});
      if(choice?.dataset.choice)onChoose(choice.dataset.choice);
    });
    document.body.appendChild(overlay);
    overlay.querySelector('[data-choice]').focus({preventScroll:true});
  }

  function add(section){
    sheet(isNote(ownerOf(section))?'Añadir a la nota':'Añadir al evento',[
      {id:'camera',icon:CAMERA,label:'Hacer una foto',detail:'Abre la cámara y la guarda aquí'},
      {id:'gallery',icon:GALLERY,label:'Elegir de la galería',detail:'Una o varias fotos'},
      {id:'file',icon:uiIcon('file'),label:'Elegir un archivo',detail:'PDF, Word, Excel u otro, hasta 25 MB'}
    ],source=>{
      // Android puede cerrar Nexo mientras la cámara está abierta: lo escrito se guarda antes.
      if(section.closest('.note-compose')&&!window.NexoUI.saveNoteBeforeAttaching()){toast('No se pudo guardar la nota. Inténtalo de nuevo.');return;}
      const owner=ownerOf(section);
      busyOwner=owner;refresh(owner);
      NexoNative.addAttachments(owner,source);
    });
  }

  function options(id,owner){
    const row=list(owner).find(item=>Number(item.id)===id);if(!row)return;
    sheet(row.name,[
      ...(row.available?[
        {id:'open',icon:uiIcon('eye'),label:'Abrir'},
        {id:'share',icon:uiIcon('share'),label:'Compartir'},
        {id:'export',icon:uiIcon('download'),label:'Guardar una copia'}]:[]),
      {id:'remove',icon:uiIcon('trash'),label:'Quitar',danger:true}
    ],choice=>{
      if(choice==='open')NexoNative.openAttachment(id);
      else if(choice==='share')NexoNative.shareAttachment(id);
      else if(choice==='export')NexoNative.exportAttachment(id);
      else remove(row,owner);
    });
  }

  function remove(row,owner){
    confirmGeneric(row.photo?'Quitar foto':'Quitar archivo',(row.photo?'La foto':'«'+row.name+'»')+' se borrará de Nexo y no se podrá recuperar.',()=>{
      if(!NexoNative.removeAttachment(Number(row.id))){toast('No se pudo quitar el adjunto.');return;}
      refresh(owner);
      if(viewer)openViewer(owner,0,Math.max(0,viewer.index-1));
      notesChanged(owner);
      toast(row.photo?'Foto quitada':'Archivo quitado');
    },'Quitar');
  }

  function notesChanged(owner){if(isNote(owner)&&Number(owner)>0)refreshNotesSurface();}

  // ── Visor ──────────────────────────────────────────────────────────

  function closeViewer(){
    if(!viewer)return;
    const {element,focus}=viewer;
    viewer=null;element.remove();
    if(focus?.isConnected)focus.focus({preventScroll:true});
  }

  function openViewer(owner,id,index=-1){
    const focus=viewer?.focus||document.activeElement;
    viewer?.element.remove();viewer=null;
    const photos=photosOf(list(owner));
    if(!photos.length){if(focus?.isConnected)focus.focus({preventScroll:true});return;}
    if(index<0)index=Math.max(0,photos.findIndex(row=>Number(row.id)===Number(id)));
    const element=document.createElement('div');
    element.className='photo-viewer';element.setAttribute('role','dialog');element.setAttribute('aria-modal','true');element.setAttribute('aria-label','Fotos adjuntas');
    element.innerHTML='<header><div aria-live="polite"><b></b><small></small></div><button type="button" data-viewer-close aria-label="Cerrar foto">'+uiIcon('close')+'</button></header>'+
      '<div class="photo-viewer-track">'+photos.map((row,n)=>'<div class="photo-viewer-slide"><img src="'+escAttr(row.url)+'" alt="Foto '+(n+1)+' de '+photos.length+'" decoding="async"></div>').join('')+'</div>'+
      '<footer><button type="button" data-viewer-share>'+uiIcon('share')+' Compartir</button><button type="button" data-viewer-export>'+uiIcon('download')+' Guardar</button><button type="button" data-viewer-remove>'+uiIcon('trash')+' Quitar</button></footer>';
    // Justo antes de la confirmación, para que «Quitar» pregunte por encima de la foto.
    $('#confirmModal').before(element);
    viewer={element,focus,index};
    const track=element.querySelector('.photo-viewer-track');
    const show=n=>{
      viewer.index=n;
      element.querySelector('header b').textContent='Foto '+(n+1)+' de '+photos.length;
      element.querySelector('header small').textContent='Añadida el '+fmtDate(photos[n].createdAt,true);
    };
    show(Math.min(index,photos.length-1));
    track.scrollLeft=viewer.index*track.clientWidth;
    track.addEventListener('scroll',()=>{
      if(!viewer||viewer.element!==element)return;
      const n=Math.max(0,Math.min(photos.length-1,Math.round(track.scrollLeft/Math.max(1,track.clientWidth))));
      if(n===viewer.index)return;
      zoom(track.children[viewer.index],1);show(n);
    },{passive:true});
    element.addEventListener('click',event=>{
      const button=event.target.closest('button');if(!button)return;
      const row=photos[viewer.index],data=button.dataset;
      if('viewerClose' in data)closeViewer();
      else if('viewerShare' in data)NexoNative.shareAttachment(Number(row.id));
      else if('viewerExport' in data)NexoNative.exportAttachment(Number(row.id));
      else remove(row,owner);
    });
    [...track.children].forEach(bindZoom);
    element.querySelector('[data-viewer-close]').focus({preventScroll:true});
  }

  /** Amplía manteniendo quieto el punto (x,y) de la pantalla. */
  function zoom(slide,scale,x=0,y=0){
    const img=slide.querySelector('img'),box=slide.getBoundingClientRect(),before=img.getBoundingClientRect();
    const px=(x-before.left)/Math.max(1,before.width),py=(y-before.top)/Math.max(1,before.height);
    slide.dataset.scale=scale;
    slide.classList.toggle('is-zoomed',scale>1);
    slide.parentElement.classList.toggle('is-zoomed',scale>1);
    if(scale>1){
      const fit=Math.min(box.width/(img.naturalWidth||1),box.height/(img.naturalHeight||1));
      img.style.width=Math.round((img.naturalWidth||1)*fit*scale)+'px';
      const after=img.getBoundingClientRect();
      slide.scrollLeft+=after.left+px*after.width-x;
      slide.scrollTop+=after.top+py*after.height-y;
    }else img.style.width='';
  }
  function bindZoom(slide){
    let distance=0,start=1,lastTap=0,moved=false;
    const scaleOf=()=>Number(slide.dataset.scale)||1;
    const span=touches=>Math.hypot(touches[0].clientX-touches[1].clientX,touches[0].clientY-touches[1].clientY);
    slide.addEventListener('touchstart',event=>{
      moved=event.touches.length>1;
      if(event.touches.length===2){distance=span(event.touches);start=scaleOf();lastTap=0;}
    },{passive:true});
    slide.addEventListener('touchmove',event=>{
      if(event.touches.length!==2){moved=true;return;}
      event.preventDefault();
      const [a,b]=event.touches;
      zoom(slide,Math.max(1,Math.min(MAX_ZOOM,start*span(event.touches)/Math.max(1,distance))),(a.clientX+b.clientX)/2,(a.clientY+b.clientY)/2);
    },{passive:false});
    slide.addEventListener('touchend',event=>{
      if(event.touches.length||moved)return;
      const now=Date.now(),touch=event.changedTouches[0];
      if(now-lastTap<300){event.preventDefault();lastTap=0;zoom(slide,scaleOf()>1?1:2.5,touch.clientX,touch.clientY);}
      else lastTap=now;
    });
  }

  // ── Respuestas de Android ──────────────────────────────────────────

  function changed(raw){
    const result=parseNative(raw,{}),owner=Number(result.owner)||0,added=Number(result.added)||0;
    busyOwner=0;
    if(result.reopen&&added){
      if(owner===NOTE_DRAFT)openNoteComposer();else openItem(owner);
    }else refresh(owner);
    if(added)notesChanged(owner);
    if(result.error)toast(result.error,'',null,7000);
    else if(added)toast(added===1?'Adjunto guardado':added+' adjuntos guardados');
  }

  function handleBack(){
    const open=document.getElementById('attachmentSheet');
    if(open){open.remove();return true;}
    if(viewer){closeViewer();return true;}
    return false;
  }

  /** Título de una nota que solo tiene adjuntos. */
  function draftTitle(){
    const rows=drafts();if(!rows.length)return '';
    if(!rows.every(row=>row.photo))return String(rows.find(row=>!row.photo).name).replace(/\.[a-z0-9]{1,5}$/i,'').slice(0,120);
    return (rows.length===1?'Foto':'Fotos')+' del '+new Intl.DateTimeFormat('es-ES',{day:'numeric',month:'long'}).format(new Date());
  }
  /** La nota nueva ya tiene número: sus adjuntos dejan de ser provisionales. */
  function claimDraft(noteId){
    if(!drafts().length)return adopt(noteId);
    if(!NexoNative.claimDraftAttachments(Number(noteId)))toast('No se pudieron pasar los adjuntos a la nota. Siguen guardados en Nexo.');
    adopt(noteId);
  }
  function adopt(noteId){
    document.querySelectorAll('[data-attachments="'+NOTE_DRAFT+'"]').forEach(section=>{section.dataset.attachments=Number(noteId);});
    refresh(noteId);
  }

  document.addEventListener('click',event=>{
    const button=event.target.closest?.('[data-attachments] button');if(!button)return;
    const owner=ownerOf(button),data=button.dataset;
    if('attachmentAdd' in data)add(button.closest('[data-attachments]'));
    else if(data.attachmentPhoto)openViewer(owner,data.attachmentPhoto);
    else if(data.attachmentOpen)NexoNative.openAttachment(Number(data.attachmentOpen));
    else if(data.attachmentMore)options(Number(data.attachmentMore),owner);
  });

  return {NOTE_DRAFT,sectionHtml,changed,handleBack,draftTitle,claimDraft,hasDraft:()=>drafts().length>0,discardDraft:()=>NexoNative.discardDraftAttachments(),CLIP};
})();
