// QA opcional con Playwright. NEXO_BROWSER_CHANNEL=msedge permite usar Edge local.
// La prueba sustituye el puente nativo y nunca accede a datos de Android.
const assert = require('node:assert/strict');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const {chromium} = require('playwright');

async function run() {
  const browser = await chromium.launch({channel: process.env.NEXO_BROWSER_CHANNEL});
  try {
    const page = await browser.newPage({viewport:{width:390,height:844},reducedMotion:'reduce'});
    await page.addInitScript(() => {
      Object.defineProperty(window,'localStorage',{get(){throw new Error('DOM Storage disabled')}});
      window.NexoNative = new Proxy({getHomeDashboard:()=>'{}'}, {
        get:(target,key)=>target[key] || (()=>'[]')
      });
    });
    await page.goto(pathToFileURL(path.resolve(__dirname,'../app/src/main/assets/index.html')).href+'?theme=noche');
    await page.evaluate(() => {
      document.body.classList.remove('startup-loading');
      document.getElementById('startupSplash')?.remove();
    });
    const screens = ['today','tools','search','save','calendar','more','about'];
    const panels = ['appointments','lists','inbox','history','backup','medications','journal',
      'quotes','notes','recordings','books','media','vehicles','places','documents'];
    const editors = ['openPersonEditor','openNewListModal','openDocumentEditor','openPlaceEditor','openParkingModal','openNoteComposer'];
    for (const name of [...screens,...panels,...editors]) {
      await page.evaluate(({name,screens,editors}) => {
        if (screens.includes(name)) navigate(name);
        else if (editors.includes(name)) {
          closeModal();
          window[name]();
        } else openPanel(name,{root:['notes','inbox'].includes(name)});
        if (name==='more') {
          document.querySelectorAll('.settings-accordion').forEach(section=>{
            section.classList.add('settings-accordion--open');
            section.querySelectorAll('.settings-accordion__body').forEach(body=>body.hidden=false);
          });
        }
        if (name==='save') document.getElementById('captureText').focus();
      },{name,screens,editors});
      if (name==='openNoteComposer') {
        for (const width of [320,390,420]) {
          await page.setViewportSize({width,height:844});
          const padded = await page.evaluate(() => {
            const head=document.querySelector('#modal .modal-head');
            const r=head.getBoundingClientRect();
            const title=document.getElementById('modalTitle').getBoundingClientRect();
            const close=document.getElementById('modalClose').getBoundingClientRect();
            return parseFloat(getComputedStyle(head).borderRadius)>=16 &&
              title.left-r.left>=12 && r.right-close.right>=8 && close.top-r.top>=8;
          });
          assert.ok(padded,'Falta espacio en la cabecera de notas a '+width+'px');
        }
      }
      const bright = await page.evaluate(() => {
        if (document.documentElement.dataset.nexoTheme!=='noche') throw Error('Tema incorrecto');
        return [...document.querySelectorAll('body *')].filter(el => {
          // Los colores elegibles y las muestras de temas deben mantener su color real.
          if (!el.offsetWidth || el.closest('.person-color-swatch,.nexo-theme-swatch')) return false;
          const bg = getComputedStyle(el).backgroundColor;
          const rgb = bg.match(/^rgba?\((\d+), (\d+), (\d+)(?:, ([0-9.]+))?\)$/);
          return rgb && Number(rgb[4] ?? 1)>=0.8 && rgb.slice(1,4).every(channel => Number(channel)>=200);
        }).map(el=>el.id || el.className || el.tagName);
      });
      assert.deepEqual(bright,[],name+' contiene fondos claros: '+bright.join(', '));
    }
    console.log('Noche OK en '+(screens.length+panels.length+editors.length)+' vistas y editores');
  } finally { await browser.close(); }
}
run().catch(error=>{console.error(error);process.exitCode=1;});
