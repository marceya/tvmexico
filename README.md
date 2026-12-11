# México TV 3.15
Aplicación Android nativa para teléfonos, tabletas y dispositivos Android TV / Google TV / Fire TV compatibles.

## Requisitos de compilación
- Android Studio o Gradle 8.9
- JDK 17
- Android SDK 35
- Android 7.0 (API 24) o superior

## Compilar
Desde la raíz del proyecto:
```bash
gradle :app:assembleRelease
```
El APK se genera en `app/build/outputs/apk/release/`.

El workflow **Compilar APK** ejecuta validaciones de red/M3U, compilación Android, pruebas unitarias disponibles, Android Lint y verificación de versión y firma. Los artefactos firmados con clave de prueba no deben instalarse encima de una versión firmada con otra clave: Android puede exigir desinstalar la versión previa, lo que borra los datos locales.

## Datos y privacidad
- Las cuentas Xtream se guardan cifradas con Android Keystore.
- Los catálogos privados se guardan cifrados localmente.
- Los favoritos y preferencias permanecen en almacenamiento local.
- No hay sincronización automática en la nube.

## Fuentes y reproducción
El catálogo reúne listas públicas de TV, radio, películas y series. Que una URL sea públicamente accesible no significa que su retransmisión esté autorizada. Usa únicamente fuentes y transmisiones para las que tengas derechos o autorización. La compatibilidad de cada señal depende de su servidor, formato, región y dispositivo. No se evaden DRM ni restricciones de acceso.

## Pruebas pendientes
La compilación y las pruebas automatizadas no sustituyen las pruebas físicas de radio con pantalla bloqueada, reproducción prolongada, Cast/DLNA y navegación con control remoto en cada dispositivo objetivo.
