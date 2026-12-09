"""Nexo 3.8.1 · Medicación que no se puede omitir.

La casilla del formulario se guarda en medications.skip_allowed y se impone en
DatabaseHelper.setMedicationDoseStatus, punto único por el que pasan el botón,
la notificación, la voz y el asistente.
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
read = lambda p: (root / p).read_text(encoding='utf-8')
db = read('app/src/main/java/com/jruiz/nexo/data/DatabaseHelper.java')
alarm = read('app/src/main/java/com/jruiz/nexo/medications/MedicationAlarmReceiver.java')
js = read('app/src/main/assets/app.js')
css = read('app/src/main/assets/nexo-shell.css')

# Esquema: columna aditiva, omitible por defecto (no cambia tratamientos existentes).
assert 'DB_VERSION = 35' in db
assert '"skip_allowed INTEGER NOT NULL DEFAULT 1"' in db
upgrade = db[db.index('if (oldVersion < 35)'):]
upgrade = upgrade[:upgrade.index('}') + 1]
assert 'columnExists(db, "medications", "skip_allowed")' in upgrade
assert 'ADD COLUMN skip_allowed INTEGER NOT NULL DEFAULT 1' in upgrade
assert 'DELETE' not in upgrade.upper() and 'DROP' not in upgrade.upper()

# Las dos consultas de medicamentos leen la columna en la posición 19.
assert db.count('updated_at,skip_allowed FROM medications') == 2
assert 'o.put("skipAllowed",c.getColumnCount()<=19||c.isNull(19)||c.getInt(19)!=0)' in db
assert 'o.put("skipAllowed",med.optBoolean("skipAllowed",true))' in db  # filas de tomas

# Alta y edición.
assert 'v.put("skip_allowed",in.optBoolean("skipAllowed",true)?1:0);' in db
assert 'if(in.has("skipAllowed"))v.put("skip_allowed"' in db

# Guardia única, antes de crear o modificar la toma.
status = db[db.index('public boolean setMedicationDoseStatus'):]
status = status[:status.index('return ok;')]
guard = status.index('if("skipped".equals(st)&&!getMedication(medicationId).optBoolean("skipAllowed",true))return false;')
assert guard < status.index('ensureMedicationDose(')

# Notificación: sin acción OMITIR para estas medicaciones.
assert 'if(med.optBoolean("skipAllowed",true))b.addAction(new Notification.Action.Builder(0,"OMITIR",skip).build());' in alarm
assert alarm.count('"OMITIR"') == 1

# Formulario: casilla, valor inicial y envío.
assert 'id="medNoSkip"' in js and 'No se puede omitir' in js
assert "const skipAllowed=editing?m.skipAllowed!==false:true;" in js
assert "skipAllowed:!$('#medNoSkip').checked" in js

# Tomas de hoy: sin botón Omitir; aviso si el nativo lo rechaza.
rows = js[js.index('function medicationDoseRows'):js.index('function renderMedicationsPanel')]
assert "d.skipAllowed===false?'<span class=\"med-no-skip\"" in rows
assert "else if(status==='skipped')toast('Esta medicación no se puede omitir.');" in js

# Voz: «he omitido…» no omite una medicación no omitible.
voice = js[js.index('function chooseMedicationDoseForVoice'):js.index('function applyMedicationVoiceToEditor')]
assert "candidates.filter(d=>d.skipAllowed!==false)" in voice
assert 'no se puede omitir' in voice

# Distintivo visible con tokens del sistema de diseño.
assert "m.skipAllowed===false?'<span class=\"med-no-skip\">No omitible</span>'" in js
assert re.search(r'\.med-no-skip\{[^}]*var\(--nx-warn-soft\)[^}]*var\(--nx-warn\)', css)

print('Medicación no omitible: esquema 35 aditivo, guardia nativa, notificación, formulario, tomas y voz OK')
