from pathlib import Path

root=Path(__file__).resolve().parents[1]
html=(root/'app/src/main/assets/index.html').read_text(encoding='utf-8')
js=(root/'app/src/main/assets/home-today.js').read_text(encoding='utf-8')
css=(root/'app/src/main/assets/home-today.css').read_text(encoding='utf-8')

home=html[html.index('id="homeDashboardContent"'):html.index('data-screen="tools"')]
for removed in ('Resumen familiar','Accesos rápidos','Agenda familiar','Accesos directos','Lo importante ahora'):
    assert removed not in home, f'Sigue visible el título obsoleto: {removed}'

# Orden de lectura: fecha y resumen -> foco -> atención -> agenda -> próximos días -> sin fecha.
render=js[js.index('host.innerHTML='):]
order=['nx-hero__date','focusHtml(','attentionHtml(','agendaHtml(','upcomingHtml(','undatedHtml(']
pos=[render.index(t) for t in order]
assert pos==sorted(pos), 'Jerarquía de Inicio alterada'
assert home.index('id="nxHomeToday"') < home.index('id="homeQuoteTitle"'), 'La frase del día es complementaria y va al final'

# Encabezados compactos y consistentes, con color de tokens (válidos en los tres temas).
style=css[css.index('.nx-block__head h2{'):]
style=style[:style.index('}')]
for token in ('font-size:.8125rem','font-weight:750','text-transform:uppercase','color:var(--nx-text-2)'):
    assert token in style, f'Falta estilo de encabezado: {token}'
print('OK: Inicio 3.8 con jerarquía fecha · foco · atención · agenda · próximos días')
