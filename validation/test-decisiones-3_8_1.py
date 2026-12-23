"""Nexo 3.8.1 · decisiones acordadas con el usuario.

1. Avisos por defecto según la categoría, con valores recomendados y editables en Ajustes.
2. Stock de medicación útil: descuento por toma, Deshacer, aviso de reposición.
3. Aparcamiento fusionado en Lugares; IA externa (Gemini/Groq) retirada.
4. Resumen matinal a las 8:00 solo si hay eventos ese día.
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
read = lambda p: (root / p).read_text(encoding='utf-8')
js = read('app/src/main/assets/app.js')
html = read('app/src/main/assets/index.html')
home = read('app/src/main/assets/home-today.js')
db = read('app/src/main/java/com/jruiz/nexo/data/DatabaseHelper.java')
main = read('app/src/main/java/com/jruiz/nexo/MainActivity.java')
manifest = read('app/src/main/AndroidManifest.xml')
boot = read('app/src/main/java/com/jruiz/nexo/reminders/BootReceiver.java')
summary = read('app/src/main/java/com/jruiz/nexo/reminders/MorningSummary.java')

# 1 · Avisos por categoría ---------------------------------------------------
assert "const DEFAULT_CATEGORY_ALERTS={'Mi salud':[1440,60]" in js, "Mi salud: víspera + 1 h"
assert "function categoryDefaultAlerts(category)" in js
# Se aplican solo si no se pidió otro aviso y el usuario no tocó los avisos.
assert "state.captureAlerts=$('#captureDate').value?categoryDefaultAlerts($('#captureCategory').value):[]" in js
assert "if(captureFieldLocked('alerts')||!$('#captureDate').value)return;state.captureAlerts=categoryDefaultAlerts(" in js
assert "categoryDefaultAlerts($('#captureCategory').value)" in js  # alta desde el panel: comportamiento en test-quick-add.mjs
# Ajustes: editar, restablecer y guardar en el dispositivo.
for token in ['id="categoryAlertDefaults"', 'id="categoryAlertReset"', 'data-settings-accordion="alerts"']:
    assert token in html, token
assert 'getCategoryAlertDefaults' in main and 'setCategoryAlertDefaults' in main
assert '"category_alert_defaults"' in main

# 2 · Stock de medicación ----------------------------------------------------
status = db[db.index('public boolean setMedicationDoseStatus'):]
status = status[:status.index('return ok;')]
assert 'String previous=getMedicationDoseStatus(medicationId,scheduledAt);' in status
assert '"taken".equals(st)&&!"taken".equals(previous)?-1' in status
assert '!"taken".equals(st)&&"taken".equals(previous)?1' in status  # Deshacer devuelve la unidad
assert 'MAX(0,stock_qty+?)' in status and 'stock_qty IS NOT NULL' in status
assert 'public JSONArray getLowStockMedications()' in db and 'out.put("medicationLowStock", getLowStockMedications());' in db
for token in ['id="medStockQty"', 'id="medLowStock"', 'id="medStockUnit"', "stockQty:medNumberOrNull('#medStockQty')"]:
    assert token in js, token
assert "data-home-stock" in home and "Reponer " in home

# 3 · Aparcamiento en Lugares; IA externa fuera ------------------------------
tools = html.split('data-screen="tools"', 1)[1].split('data-screen="save"', 1)[0]
assert 'data-panel="parking"' not in tools
assert "if(panel==='parking')panel='places';" in js
assert 'function placesParkingCard(p)' in js and '${placesParkingCard(parking)}' in js
assert 'function renderParkingPanel' not in js
for gone in ['NexoAiCapture', 'getNexoAiSettings', 'analyzeNexoCapture', 'saveNexoAiKey']:
    assert gone not in main and gone not in js, gone
for gone in ['Gemini', 'Groq', 'captureAiAnalyze', 'nexoAiGeminiKey', 'aistudio.google.com', 'console.groq.com']:
    assert gone not in html, gone
assert not (root / 'app/src/main/java/com/jruiz/nexo/ai/NexoAiCapture.java').exists()
# Las claves que hubiera se borran del dispositivo.
assert 'deleteSharedPreferences("nexo_ai_credentials")' in main
assert '"nexo_ai_gemini_aes_v1", "nexo_ai_groq_aes_v1"' in main

# 4 · Resumen matinal --------------------------------------------------------
assert 'public static final int HOUR = 8;' in summary
assert 'if (events.length() == 0) return; // Sin eventos: silencio.' in summary
assert 'finally {\n            schedule(app);' in summary  # siempre programa el día siguiente
assert '.reminders.MorningSummaryReceiver' in manifest
assert 'MorningSummary.schedule(context);' in boot
assert 'MorningSummary.schedule(this);' in main
today = db[db.index('public JSONArray getTodayEventsForSummary()'):]
today = today[:today.index('\n    }\n')]
assert '"event".equals(o.optString("type"))' in today and '"cancelled".equals(status)' in today
assert 'id="morningSummaryEnabled"' in html

print('3.8.1: avisos por categoría, stock, Lugares+Aparcamiento, sin IA externa y resumen matinal OK')
