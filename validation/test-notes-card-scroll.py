from pathlib import Path

root=Path(__file__).resolve().parents[1]
js=(root/'app/src/main/assets/app.js').read_text(encoding='utf-8')
css=(root/'app/src/main/assets/styles.css').read_text(encoding='utf-8')

view=(root/'app/src/main/assets/notes-view.js').read_text(encoding='utf-8')
start=js.index('function openNoteReader(id){')
reader=js[start:js.index('\nfunction setNoteSaveStatus(',start)]
row=view.split('function rowHtml(',1)[1].split('function listHtml(',1)[0]

# Cada fila es un botón completo de lectura con un extracto; las acciones viven en el visor.
assert 'data-note-read=' in row and 'excerpt(note.body,needle)' in row
assert 'openNoteReader(Number(data.noteRead))' in view
assert 'data-open-note' not in row and 'data-note-delete' not in row

# Visor completo, sin controles de entrada, conservando saltos de línea y texto.
assert "NexoNative.getItem(Number(id))" in reader
assert "note.type!=='note'" in reader
assert "esc(String(note.body||''))" in reader
assert "note-reader-text" in reader and "note-reader-toolbar" in reader
assert 'id="noteReaderEdit"' in reader and 'id="noteReaderShare"' in reader
assert 'id="noteReaderFontDown"' in reader and 'id="noteReaderFontUp"' in reader
assert 'id="noteReaderDelete"' in reader
assert 'textarea' not in reader and '<input' not in reader
assert "if(i.type==='note'){openNoteReader(Number(id));return;}" in js
assert "else if(kind==='note')openNoteReader(Number(id));" in js
assert "document.body.classList.remove('note-reading-open')" in js

for token in ('.note-reading-open #modalBody',
              'overflow-y:auto', 'overscroll-behavior:contain',
              '-webkit-overflow-scrolling:touch', '.note-reader-text',
              'white-space:pre-wrap', 'user-select:text'):
    assert token in css, f'Falta UX de lectura: {token}'

print('OK: Notas compactas, apertura tocando la fila y visor completo desplazable de solo lectura')
