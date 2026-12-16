# Mexico TV 3.0 Premium

## Alcance de la reestructuración

- Rediseño progresivo de la experiencia de inicio, navegación y reproducción.
- Buscador unificado con normalización de acentos, relevancia y búsqueda entre TV, radio, películas, series y listas personales.
- Nombre del canal en pantalla completa con tipografía pequeña, fondo discreto y ocultamiento automático a los 3 segundos.
- Selector de temas con paletas premium adicionales.
- Auditoría del catálogo: eliminar duplicados confirmados por señal/URL normalizada; conservar streams alternativos y coincidencias dudosas para revisión.
- Integración aditiva de catálogos públicos y clasificación separada de TV, radio y VOD.

## Reglas de preservación

- Mantener applicationId `mx.mexicotv.player`.
- No borrar datos, favoritos, historial, listas M3U ni perfiles Xtream.
- No alterar URL ni implementación de Maussan TV.
- No fusionar a main ni publicar en tiendas sin autorización explícita.
- La validación CI no sustituye pruebas físicas en Android, Fire TV y Google TV.

## Versión de desarrollo

- versionName: `3.0`
- versionCode: `49`
- Rama: `feature/3.0-premium-redesign`
