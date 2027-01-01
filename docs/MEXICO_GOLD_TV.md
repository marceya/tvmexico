# México Gold TV — nueva aplicación independiente

## Identidad
- Nombre visible: México Gold TV
- applicationId: mx.mexicogoldtv.player
- namespace Java heredado: mx.mexicotv.player
- Versión inicial: 1.0.0 (versionCode 1)
- Base SQLite separada: mexicogold_catalog.db
- La aplicación México TV existente permanece intacta y se instala en paralelo.

## Fuentes y clasificación
- IPTV-org: https://github.com/iptv-org/iptv — listas M3U por país, categoría e idioma. México: https://iptv-org.github.io/iptv/countries/mx.m3u
- Free-TV: https://github.com/Free-TV/IPTV — listas públicas de canales.
- Radio Browser: https://www.radio-browser.info/ — emisoras y metadatos de país, estado, ciudad, idioma y etiquetas.
- FAMELACK: sujeto a la licencia incluida en app/src/main/assets/FAMELACK-LICENSE.txt.
- Listas M3U/Xtream que el usuario tenga derecho a utilizar: importación local de TV, películas y series.
- TV Garden es un directorio/interfaz de exploración, no una fuente independiente de señales.

## Tipos de contenido
- live: televisión en vivo.
- movie: películas.
- series: series con temporadas y episodios.
- radio: emisoras.

## Modelo de datos
Cada elemento debe conservar tipo, ámbito/cuenta, fuente, URL original, nombre, categoría original, categoría normalizada, país, idioma, estado, ciudad, descripción y texto indexado para búsqueda. No inventar metadatos ausentes.

## Reglas obligatorias
- Fuentes independientes: un fallo de una lista no borra ni bloquea las demás.
- Importación SQLite por lotes, deduplicación y paginación real.
- Búsqueda global en base de datos.
- Películas y series no se mezclan con TV; temporadas y episodios mantienen su relación.
- Maussan TV y Radio Cuautla Web se conservan como elementos identificados y no se sustituyen.
- Carátulas solo para bibliotecas Xtream/M3U importadas; el catálogo gratuito no descarga ni genera pósteres.
- Sin telemetría ni seguimiento de uso.
- Al salir se detienen tareas no esenciales; la radio solo sigue activa si se dejó reproduciendo intencionalmente.

## Estado
Fundación independiente iniciada desde la rama de trabajo 4.0.12. El catálogo clasificado completo y las pruebas de ingestión de cada fuente todavía no están terminados. El primer APK de esta rama valida identidad y compilación, no la cobertura final del catálogo.
