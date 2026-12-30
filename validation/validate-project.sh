#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
node --check app/src/main/assets/app.js
node --check app/src/main/assets/time-grid.js
node --check app/src/main/assets/calendar-views.js
node validation/test-calendar-redesign.cjs
node validation/test-calendar-compact-fix.cjs
python3 validation/test-contextual-navigation.py
node validation/test-time-grid-view.cjs
node validation/test-visual-themes.cjs
node validation/test-time-grid-slot-create.cjs
node validation/test-calendar-scroll-focus.cjs
node validation/test-calendar-now-line.cjs
node validation/test-share-nexo-install.cjs
node validation/test-share-agenda.cjs
node validation/test-duplicate-events.cjs
node validation/test-link-icon-and-top-crud.cjs
node validation/test-event-editor-related-drafts.cjs
node validation/test-save-icon-only.cjs
node validation/test-fixed-actionbar-runtime.cjs
node --check app/src/main/assets/books.js
node --check app/src/main/assets/media.js
node --check app/src/main/assets/vehicles.js
python validation/test-vehicle-maintenance.py
python validation/test-media-library.py
python validation/test-synopsis.py
python validation/test-library-categories.py
python validation/test-books-compact.py
python validation/test-books-full.py
python3 validation/test-auto-backup.py
python3 validation/test-connect-removed.py
python3 validation/test-home-today-data.py
node --check app/src/main/assets/home-today.js
python3 validation/test-backup-responsive.py
python validation/test-places-library.py
python validation/test-weather-header.py
node validation/test-weather-startup-runtime.mjs
node --check app/src/main/assets/navigation.js
sh -n build-on-phone.sh
sh -n build-debug-on-phone.sh
sh -n setup-release-key.sh
sh -n backup-release-key.sh
sh -n gradlew
sh -n validation/test-location-parser.sh
sh validation/test-location-parser.sh
sh validation/test-medication-repeat-policy.sh
sh validation/test-note-title-engine.sh
sh validation/test-recording-naming.sh
sh validation/test-appointments.sh
sh validation/test-appointment-titles.sh
python validation/test-appointment-query.py
python validation/test-place-query.py
python validation/test-document-query.py
python validation/test-recordings.py
python validation/test-note-autosave.py
sh validation/regression/run-benchmark.sh
sh validation/regression/run-benchmark.sh validation/regression/data/blind_cases.tsv
python validation/test-journal-seeds.py
python validation/test-list-management.py
python validation/test-nexoshare-intents.py
python validation/test-notes-home.py
node --check app/src/main/assets/notes-view.js
python3 validation/test-notes-card-scroll.py
python3 validation/test-contextual-fabs-notes.py
node validation/test-notes-reading-ui.mjs
node validation/test-notes-index.mjs
node validation/test-note-title-clear.mjs
node --check app/src/main/assets/quick-add.js
node --check app/src/main/assets/attachments.js
node validation/test-attachments.mjs
node validation/test-quick-add.mjs
python validation/test-medication-repeat-integration.py
python validation/test-transcription-integration.py
python validation/test-transcription-quality.py
python validation/test-temporal-status.py
python validation/test-related-links.py
node validation/test-list-quick-runtime.cjs
python validation/test-version-identity.py
python validation/test-contextual-voice-keyboard.py
python validation/test-in-app-updates.py
python validation/test-event-maps-ui.py
python validation/test-update-critical-policy.py
python validation/test-update-prompt-on-open.py
python validation/test-settings-security-navigation.py
python validation/test-category-icons.py
python validation/test-analitica-category.py
python validation/test-reminder-bell.py
python validation/test-input-hub-reliability.py
python validation/test-gmail-filter-v7.py
python validation/test-recurrence-edit-integrity.py
sh validation/test-gmail-filter-v7.sh
sh validation/test-inbox-intent.sh
python3 validation/test-medication-no-skip.py
python3 validation/test-decisiones-3_8_1.py
python validation/test-data-integrity-3_7_2.py
python validation/test-nexo-familia-migration.py
python validation/test-nexo-familia-cloud-sync.py
python validation/test-nexo-familia-incremental-sync.py
python validation/test-vehicle-reservation-calendar.py
python validation/test-release-config.py
python validation/test-calendar-swipe.py
python validation/test-about-calendar-startup.py
python validation/test-product-catalog.py
python validation/test-calendar-nonrecurring-range.py
python validation/test-home-familia-parity.py
python validation/test-beta11-polish.py
python validation/test-beta13-interactions.py
python validation/test-beta14-gmail.py
python validation/test-beta15-voice-holidays.py
python validation/test-beta16-time-voice.py
python validation/test-beta17-event-edit-home.py
python validation/test-calendar-visual-parity.py
node validation/test-calendar-card-runtime.js
node validation/test-calendar-accompany-person-color.cjs
node validation/test-calendar-swipe-runtime.js
if [ -n "${NEXO_QA_MODULES:-}" ]; then
    node validation/test-ui-runtime.cjs
fi
python - <<'PY'
from pathlib import Path
import re
import xml.etree.ElementTree as ET
for p in Path('app/src/main').rglob('*.xml'):
    ET.parse(p)
js=Path('app/src/main/assets/app.js').read_text()
assets='\n'.join(p.read_text() for p in Path('app/src/main/assets').glob('*.js'))
java=Path('app/src/main/java/com/jruiz/nexo/MainActivity.java').read_text()
used=set(re.findall(r'\bNexoNative\.([A-Za-z_][A-Za-z0-9_]*)\s*\(',assets))
exposed=set(re.findall(r'@JavascriptInterface\s+public\s+[\w<>\[\]]+\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(',java))
missing=sorted(used-exposed)
if missing:
    raise SystemExit('Métodos NexoNative sin puente Java: '+', '.join(missing))
required=[
    'data-go-location', 'editLocationMapBtn', 'occLocationMapBtn',
    'NexoNative.openLocationDirections(place)'
]
for token in required:
    if token not in js:
        raise SystemExit('Falta integración JS: '+token)
if '@JavascriptInterface public void openLocationDirections(String locationText)' not in java:
    raise SystemExit('Falta puente Java de navegación')
print('XML y puente JS↔Java OK')
PY
printf '%s\n' 'VALIDACIÓN LOCAL OK'
