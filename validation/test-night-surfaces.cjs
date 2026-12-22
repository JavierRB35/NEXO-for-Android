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
      localStorage.setItem('nexo.visual.theme.v1','noche');
      window.NexoNative = new Proxy({getHomeDashboard:()=>'{}'}, {
        get:(target,key)=>target[key] || (()=>'[]')
      });
    });
    await page.goto(pathToFileURL(path.resolve(__dirname,'../app/src/main/assets/index.html')).href);
    await page.evaluate(() => {
      document.body.classList.remove('startup-loading');
      document.getElementById('startupSplash')?.remove();
    });
    const screens = ['today','tools','search','save','calendar','more','about'];
    const panels = ['appointments','lists','inbox','history','backup','medications','journal',
      'quotes','notes','recordings','books','media','vehicles','places','documents'];
    const editors = ['openPersonEditor','openNewListModal','openDocumentEditor','openPlaceEditor','openParkingModal'];
    for (const name of [...screens,...panels,...editors]) {
      await page.evaluate(({name,screens,editors}) => {
        if (screens.includes(name)) navigate(name);
        else if (editors.includes(name)) {
          closeModal();
          window[name]();
        } else openPanel(name,{root:['notes','inbox'].includes(name)});
        if (name==='save') document.getElementById('captureText').focus();
      },{name,screens,editors});
      const bright = await page.evaluate(() => {
        if (document.documentElement.dataset.nexoTheme!=='noche') throw Error('Tema incorrecto');
        return [...document.querySelectorAll('body *')].filter(el => {
          // Los colores elegibles y las muestras de temas deben mantener su color real.
          if (!el.offsetWidth || el.closest('.person-color-swatch,.nexo-theme-swatch')) return false;
          const bg = getComputedStyle(el).backgroundColor;
          const rgb = bg.match(/^rgb\((\d+), (\d+), (\d+)\)$/);
          return rgb && rgb.slice(1).every(channel => Number(channel)>=200);
        }).map(el=>el.id || el.className || el.tagName);
      });
      assert.deepEqual(bright,[],name+' contiene fondos claros: '+bright.join(', '));
    }
    console.log('Noche OK en '+(screens.length+panels.length+editors.length)+' vistas y editores');
  } finally { await browser.close(); }
}
run().catch(error=>{console.error(error);process.exitCode=1;});
