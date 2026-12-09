"""Nexo 3.8 · datos del centro del día y semántica de tareas vencidas."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
db = (root / 'app/src/main/java/com/jruiz/nexo/data/DatabaseHelper.java').read_text(encoding='utf-8')

reconcile = db[db.index('public synchronized void reconcileTemporalStatuses()'):db.index('// Las series recurrentes de eventos permanecen abiertas')]
# Una tarea vencida NO se completa sola: sigue pendiente hasta que el usuario la marca.
assert "type IN ('reminder','expiry')" in reconcile, 'Solo avisos y vencimientos pasan a históricos'
assert "'task'" not in reconcile.split("ContentValues done=")[1], 'Las tareas no deben autocompletarse'
# Los eventos conservan la semántica de Nexo Familia.
assert "THEN 'done' " in reconcile and "type='event'" in reconcile

dash = db[db.index('public JSONObject getHomeDashboardData()'):db.index('public JSONObject getTodayData()')]
for key in ('"today"', '"overdueTasks"', '"overdueTaskCount"', '"undatedTasks"', '"undatedTaskCount"', '"medicationToday"'):
    assert 'out.put(' + key in dash, f'Falta dato de Inicio: {key}'
# Reutiliza la consulta acotada a 7 días (sin expandir calendarios largos) e incluye lo que sigue en curso.
assert dash.count('getCalendar(') == 1
assert '(due < start && end >= start)' in dash
assert 'getMedicationTodayDoses()' in dash
print('OK: Inicio 3.8 recibe agenda de hoy, vencidas, sin fecha y tomas; las tareas no se cierran solas')
