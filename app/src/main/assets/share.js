'use strict';
/* Compartir agenda: vincular dos Nexo con un QR o un código y compartir las citas que se elijan. */
window.NexoShare=(function(){
  const ERRORS={
    offline:'No hay conexión con el servicio de compartir. Inténtalo dentro de un momento.',
    code:'Ese código no es correcto o ha caducado. Pide uno nuevo.',
    own:'Ese es tu propio código. Hay que leerlo desde el otro móvil.',
    limit:'Demasiados intentos seguidos. Espera unos minutos.',
    linked:'Este Nexo ya está vinculado.',
    invalid:'Revisa el nombre y el código.',
    unknown:'Ese vínculo ya no existe. Podéis volver a vincularos.'
  };
  let busy='',drawn='',pendingName='';

  const native=()=>typeof NexoNative!=='undefined'?NexoNative:null;
  const status=()=>parseNative(native()?.getShareStatus?.(),{});
  const info=(id,occurrenceAt)=>parseNative(native()?.getShareInfo?.(Number(id),Number(occurrenceAt)||0),{});
  const initial=name=>esc(String(name||'?').trim().charAt(0).toLocaleUpperCase('es-ES')||'?');
  const spaced=code=>String(code).replace(/^(\d{3})(\d{3})$/,'$1 $2');
  const itemId=item=>Number(item?.seriesId||item?.id)||0;

  // ── Ficha, menú y borrado de una cita ──────────────────────────────

  function bannerHtml(item){
    const occurrence=item?.recurring?item.occurrenceAt:0,i=info(itemId(item),occurrence);
    if(i.from)return '<div class="share-banner"><span class="share-avatar" aria-hidden="true">'+initial(i.from)+'</span><div><strong>Compartida por '+esc(i.from)+'</strong>Si la cambias, también cambia en su Nexo.</div></div>';
    if(!i.scope)return '';
    const partner=status().partner||'la otra persona';
    return '<div class="share-banner"><span class="share-avatar" aria-hidden="true">'+initial(partner)+'</span><div><strong>Compartida con '+esc(partner)+'</strong>'+
      (item.recurring?(i.scope==='all'?'Toda la serie. ':'Solo esta aparición. '):'')+'Los dos podéis cambiarla.</div></div>';
  }
  function menuHtml(id,occurrenceAt,recurring){
    const s=status();
    if(!s.linked)return '<div class="share-direct"><button type="button" class="primary-button" data-share-setup>Compartir con otro Nexo</button><small>Vincúlalo una vez y las citas que elijas le aparecerán solas en su calendario.</small></div>';
    const partner=esc(s.partner),i=info(id,recurring?occurrenceAt:0);
    if(i.from)return '<div class="share-direct"><small>Esta cita te la comparte '+esc(i.from)+'. Ya la tenéis los dos.</small></div>';
    if(i.scope)return '<div class="share-direct"><button type="button" class="secondary-button" data-share-stop>Dejar de compartir con '+partner+'</button><small>'+(i.scope==='all'&&recurring?'La serie entera':'La cita')+' desaparecerá de su Nexo y seguirá en el tuyo.</small></div>';
    if(recurring)return '<div class="share-direct"><button type="button" class="primary-button" data-share-partner="all">Compartir toda la serie con '+partner+'</button><button type="button" class="secondary-button" data-share-partner="one">Compartir solo esta aparición</button><small>Le aparece sola en su Nexo, sin enviar nada.</small></div>';
    return '<div class="share-direct"><button type="button" class="primary-button" data-share-partner="all">Compartir con '+partner+'</button><small>Le aparece sola en su Nexo, sin enviar nada.</small></div>';
  }
  function bindMenu(overlay,id,occurrenceAt,recurring){
    overlay.querySelector('[data-share-setup]')?.addEventListener('click',()=>{overlay.remove();closeModal();openSettings();});
    overlay.querySelectorAll('[data-share-partner]').forEach(b=>b.addEventListener('click',()=>{
      const partner=status().partner,error=String(NexoNative.shareWithPartner(Number(id),b.dataset.sharePartner==='one'?Number(occurrenceAt):0)||'');
      overlay.remove();
      toast(error||'Compartida con '+partner,'',null,error?5000:3000);
      if(!error)reopen(id,occurrenceAt,recurring);
    }));
    overlay.querySelector('[data-share-stop]')?.addEventListener('click',()=>{
      const partner=status().partner,done=NexoNative.stopSharingWithPartner(Number(id),recurring?Number(occurrenceAt):0);
      overlay.remove();
      toast(done?'Ya no la compartes con '+partner:'No se pudo dejar de compartir.');
      if(done)reopen(id,occurrenceAt,recurring);
    });
  }
  /** Si la ficha está abierta, se repinta para que muestre cómo ha quedado. */
  function reopen(id,occurrenceAt,recurring){
    if($('#modal').classList.contains('hidden')||!$('#modalBody .event-detail-overview'))return;
    if(recurring)openOccurrence(Number(id),Number(occurrenceAt));else openItem(Number(id));
  }
  function deleteHint(item){
    const i=info(itemId(item),0),partner=status().partner||'la otra persona';
    if(i.from)return ' Solo se quitará de tu Nexo; '+i.from+' la conserva.';
    return i.scope==='all'?' También se borrará en el Nexo de '+partner+'.':'';
  }

  // ── Ajustes → Compartir agenda ─────────────────────────────────────

  function openSettings(){
    navigate('more');
    if(!document.querySelector('[data-settings-accordion="share"].settings-accordion--open'))toggleSettingsAccordion('share');
    render(true);
    requestAnimationFrame(()=>document.querySelector('[data-settings-accordion="share"]')?.scrollIntoView({block:'start'}));
  }
  function syncLabel(s){
    if(s.offline)return 'Sin conexión. Lo pendiente se enviará solo.';
    if(Number(s.rejected)>0)return s.rejected===1?'Una cita no se ha podido enviar: su descripción es demasiado larga.':s.rejected+' citas no se han podido enviar.';
    if(!s.lastSync)return 'Sincronizando…';
    return Date.now()-Number(s.lastSync)<120000?'Al día':'Al día · '+fmtDate(Number(s.lastSync),true);
  }
  function countLabel(s){return 'Citas que compartes: '+Number(s.sharing||0)+'. Citas que te comparten: '+Number(s.received||0)+'.';}
  function html(s){
    const off=busy?' disabled':'';
    if(s.recoverable)return '<h2>¿Este móvil sustituye al anterior?</h2><p class="muted">La copia que has restaurado compartía agenda con '+esc(s.partner||'otra persona')+'. Si sigues en este móvil, el anterior dejará de recibir y enviar citas compartidas.</p>'+
      '<div class="share-actions"><button type="button" class="primary-button" data-share-recover="1"'+off+'>Sí, seguir en este móvil</button><button type="button" class="ghost-button" data-share-recover="0"'+off+'>No, no compartir desde aquí</button></div>';
    if(s.linked)return '<div class="share-person"><span class="share-avatar" aria-hidden="true">'+initial(s.partner)+'</span><div><strong>Vinculado con '+esc(s.partner)+'</strong><small data-share-sync>'+esc(syncLabel(s))+'</small></div></div>'+
      '<p class="muted">'+esc(countLabel(s))+' Para compartir una, ábrela y pulsa «Compartir».</p>'+
      '<div class="share-row"><div><strong>Tu nombre: '+esc(s.name)+'</strong><small>Así te ve '+esc(s.partner)+'</small></div><button type="button" class="secondary-button" data-share-rename'+off+'>Cambiar</button></div>'+
      '<div class="share-row"><small>Al desvincular, cada uno conserva las citas que ya tiene.</small><button type="button" class="ghost-button" data-share-leave'+off+'>Desvincular</button></div>';
    if(s.code)return '<h2>Lee este QR con el otro Nexo</h2><p class="muted">En el otro móvil: Ajustes, Compartir agenda, «Leer un QR».</p>'+
      '<div class="share-qr"><svg viewBox="0 0 '+Number(s.qrSize)+' '+Number(s.qrSize)+'" shape-rendering="crispEdges" role="img" aria-label="Código QR para vincular"><path fill="currentColor" d="'+escAttr(s.qr)+'"/></svg>'+
      '<small class="muted">O escribe este código:</small><span class="share-code">'+esc(spaced(s.code))+'</span></div>'+
      '<p class="muted small">Sirve una sola vez y caduca a las '+esc(fmtTime(Number(s.codeUntil)))+'. Deja esta pantalla abierta hasta que se vinculen.</p>'+
      '<div class="share-actions"><button type="button" class="ghost-button" data-share-cancel-code>Cancelar</button></div>';
    return '<p class="muted">Vincula tu Nexo con el de otra persona. Solo verá las citas que decidas compartir y le aparecerán solas en su calendario.</p>'+
      '<label>Tu nombre, como lo verá la otra persona<input id="shareName" type="text" maxlength="40" autocomplete="off" value="'+escAttr(pendingName||s.name||'')+'"></label>'+
      '<div class="share-actions"><button type="button" class="primary-button" data-share-start'+off+'>'+(busy==='start'?'Preparando…':'Mostrar mi QR')+'</button>'+
      '<button type="button" class="secondary-button" data-share-scan'+off+'>'+(busy==='join'?'Vinculando…':'Leer un QR')+'</button>'+
      '<button type="button" class="ghost-button" data-share-type'+off+'>Escribir un código</button></div>'+
      '<p class="muted small">Uno muestra el QR y el otro lo lee. Basta con hacerlo una vez.</p>';
  }
  function render(force=false){
    const s=status(),hint=$('#shareSettingsHint'),host=$('#shareSettings');
    if(hint)hint.textContent=s.recoverable?'Hay un vínculo en la copia restaurada':s.linked?'Vinculado con '+s.partner:'Comparte citas con otra persona que tenga Nexo';
    if(!host)return;
    const next=html(s);
    if(next===drawn&&host.innerHTML)return;
    // No borrar lo que se está escribiendo por una comprobación en segundo plano.
    if(!force&&document.activeElement?.id==='shareName')return;
    drawn=next;host.innerHTML=next;
    const on=(selector,fn)=>host.querySelector(selector)?.addEventListener('click',fn);
    $('#shareName')?.addEventListener('input',e=>{pendingName=e.target.value;});
    on('[data-share-start]',()=>withName(name=>{setBusy('start');NexoNative.startShareLink(name);}));
    on('[data-share-scan]',()=>withName(()=>NexoNative.scanShareQr()));
    on('[data-share-type]',()=>withName(openCodeForm));
    on('[data-share-cancel-code]',()=>{NexoNative.cancelShareCode();render(true);});
    on('[data-share-rename]',()=>openNameForm(s.name));
    on('[data-share-leave]',()=>confirmGeneric('¿Desvincular Nexo?','Dejaréis de compartir citas nuevas y cambios. Las que ya tenéis se quedan en cada móvil.',()=>{setBusy('leave');NexoNative.leaveShare();},'Desvincular'));
    host.querySelectorAll('[data-share-recover]').forEach(b=>b.addEventListener('click',()=>{setBusy('recover');NexoNative.recoverShare(b.dataset.shareRecover==='1');}));
  }
  function setBusy(action){busy=action;render(true);}
  function currentName(){return String($('#shareName')?.value||pendingName||status().name||'').trim();}
  function withName(fn){
    const name=currentName();
    if(!name){toast('Escribe primero tu nombre.');$('#shareName')?.focus();return;}
    pendingName=name;
    document.activeElement?.blur?.();
    fn(name);
  }
  function join(code){setBusy('join');NexoNative.joinShareLink(code,currentName());}
  function openCodeForm(){
    openModal('Escribir el código','<div class="modal-form"><label>Código de seis cifras del otro Nexo<input id="shareCode" class="share-code-input" type="text" inputmode="numeric" maxlength="7" autocomplete="off" placeholder="000 000"></label></div><div class="modal-actions"><button id="shareCodeOk" type="button" class="primary-button">Vincular</button></div>');
    const input=$('#shareCode'),accept=()=>{
      const code=input.value.replace(/\D/g,'');
      if(code.length!==6){toast('El código tiene seis cifras.');input.focus();return;}
      closeModal();join(code);
    };
    input.addEventListener('keydown',e=>{if(e.key==='Enter'){e.preventDefault();accept();}});
    $('#shareCodeOk').addEventListener('click',accept);
    input.focus();
  }
  function openNameForm(name){
    openModal('Tu nombre','<div class="modal-form"><label>Como lo verá la otra persona<input id="shareNewName" type="text" maxlength="40" autocomplete="off" value="'+escAttr(name||'')+'"></label></div><div class="modal-actions"><button id="shareNameOk" type="button" class="primary-button">Guardar</button></div>');
    $('#shareNameOk').addEventListener('click',()=>{
      const value=$('#shareNewName').value.trim();
      if(!value){toast('Escribe un nombre.');return;}
      closeModal();setBusy('rename');NexoNative.renameShare(value);
    });
  }

  // ── Respuestas de Android ──────────────────────────────────────────

  function scanned(value){
    if(/^\d{6}$/.test(value)){join(value);return;}
    if(value==='invalid')toast('Ese QR no es de otro Nexo.');
    else if(value==='downloading')toast('Google está descargando el lector de QR. Se abrirá solo.','',null,6000);
    else if(value==='unavailable'){toast('No se ha podido abrir el lector. Escribe el código.','',null,5000);openCodeForm();}
  }
  function result(r){
    busy='';
    if(r.error)toast(ERRORS[r.error]||'No se ha podido completar. Inténtalo de nuevo.','',null,6000);
    else if(r.action==='leave')toast('Nexo desvinculado. Tus citas siguen aquí.','',null,5000);
    else if(r.action==='rename')toast('Nombre guardado');
    else if(r.action==='recover')toast('Este móvil sigue con la agenda compartida.','',null,5000);
    render(true);
  }
  function changed(update){
    const notices=Array.isArray(update.notices)?update.notices:[];
    render(notices.length>0);
    if(!notices.length)return;
    const linked=notices.find(n=>n.kind==='linked'||n.kind==='unlinked');
    toast(linked?linked.text:notices.length===1?notices[0].text:notices.length+' novedades en las citas compartidas','',null,5000);
    // Repintar solo donde se ven citas, sin tocar lo que se esté leyendo o escribiendo.
    if(['today','calendar','search'].includes(state.screen))refreshCurrent();
    else if(state.screen==='panel'&&!state.currentList&&['appointments','agenda','tasks'].includes(state.lastPanel))refreshCurrent();
  }

  // Tras restaurar una copia en un móvil nuevo hay que decidir si sustituye al anterior.
  window.addEventListener('load',()=>setTimeout(()=>{
    const s=status();
    if(s.recoverable)toast('Esta copia compartía agenda con '+(s.partner||'otra persona')+'.','Revisar',openSettings,12000);
  },3500));

  return {bannerHtml,menuHtml,bindMenu,deleteHint,render,openSettings,scanned,result,changed};
})();
