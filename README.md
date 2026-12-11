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
El catálogo reúne listas públicas de TV, radio, películas y series. La vista pública inicia con todos los idiomas y mantiene visibles las señales aunque hayan fallado temporalmente; el usuario puede restringir por idioma u ocultar fallos desde Ajustes. Que una URL sea públicamente accesible no significa que su retransmisión esté autorizada. Usa únicamente fuentes y transmisiones para las que tengas derechos o autorización. La radio en segundo plano usa Media3 MediaSessionService y los bloqueos CPU/Wi-Fi administrados por el reproductor mientras reproduce o almacena búfer. Android puede mostrar la notificación multimedia del sistema, pero la app no solicita permiso de notificaciones al seleccionar una estación. La compatibilidad de cada señal depende de su servidor, formato, región y dispositivo. No se evaden DRM ni restricciones de acceso.

## Respaldo y firma
La aplicación mantiene `allowBackup=false`; no existe una exportación integral verificada de favoritos, preferencias, catálogos personales y cuentas. Antes de instalar una APK firmada con otra clave, realiza un respaldo completo; el respaldo actual de cuentas no equivale a un respaldo de todos los datos.

## Pruebas pendientes
La compilación y las pruebas automatizadas no sustituyen las pruebas físicas de radio con pantalla bloqueada, reproducción prolongada, Cast/DLNA y navegación con control remoto en cada dispositivo objetivo.
