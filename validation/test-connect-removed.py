"""Nexo 3.8 · Nexo Connect y su chat están retirados por completo.

Comprueba que no quedan clases, pantallas, rutas, permisos, servicios ni
llamadas residuales, y que las copias antiguas con chat siguen siendo
restaurables sin destruir el historial (se archiva intacto).
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
main = root / 'app/src/main'
assets = main / 'assets'
manifest = (main / 'AndroidManifest.xml').read_text(encoding='utf-8')
gradle = (root / 'app/build.gradle').read_text(encoding='utf-8') + (root / 'settings.gradle').read_text(encoding='utf-8')
backup = (main / 'java/com/jruiz/nexo/backup/NexoBackupManager.java').read_text(encoding='utf-8')
app = (assets / 'app.js').read_text(encoding='utf-8')

java_files = list((main / 'java').rglob('*.java'))
assert not [p for p in java_files if re.search(r'[\/](connect|connectui)[\/]', str(p))], 'Quedan paquetes Connect'
code = '\n'.join(p.read_text(encoding='utf-8') for p in java_files)
assert 'NexoConnect' not in code, 'Quedan referencias a clases NexoConnect'

web = '\n'.join(p.read_text(encoding='utf-8') for p in assets.glob('*.js')) + (assets / 'index.html').read_text(encoding='utf-8')
for token in ('openConnectShareChoice', 'nx-icon-chat', 'data-nav="chat"', 'NexoConnect', 'connectChat', 'Nexo Connect<'):
    assert token not in web, f'Resto de Connect en la interfaz: {token}'

for token in ('NEXO_CONNECT', 'connectui', 'connectinvites', 'android.permission.CAMERA'):
    assert token not in manifest, f'Resto de Connect en el manifiesto: {token}'
for token in ('connectVault', 'tink'):
    assert token not in gradle, f'Dependencia Connect: {token}'

assert '"legacy_connect_archive"' in backup and 'legacyChatArchived' in backup, 'El historial antiguo debe archivarse, no perderse'
assert 'Restaúrala con Nexo 3.7.90' not in backup + app, 'Las copias antiguas no deben bloquearse'
assert 'manifest.put("chatIncluded",false)' in backup, 'Las copias nuevas no contienen chat'
print('OK: Nexo Connect retirado y copias antiguas compatibles')
