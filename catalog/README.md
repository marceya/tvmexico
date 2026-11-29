# Catálogo MARCELLA Software

Editar vod.json en main. Los clientes consultan al abrir y cada seis horas mientras se ejecuta la actividad; también con el botón de actualizar. No se necesita recompilar para cambiar el catálogo. No almacenar credenciales ni URLs privadas.

Cada elemento de items debe incluir title, kind (movie o series), url HTTPS directa, language (es, es-419, es-ES o sub-es), authorized (true solo con derechos verificados), genre, description y subtitle (URL HTTPS VTT/SRT si corresponde). Añadir crédito, licencia y fuente en description. Para episodios indicar temporada y episodio en title. No agregar transmisiones sin autorización. platforms contiene accesos externos name/url.

El APK sí necesita una actualización para cambios de código; no hay instalación silenciosa. El catálogo inicial no incluye títulos VOD directos verificados.
