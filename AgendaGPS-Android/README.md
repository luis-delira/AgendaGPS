# AgendaGPS para Android

Versión para Android de la app de iOS (`../AgendaGPS`): mismo diseño, mismas funciones y los
mismos datos de Firestore. Kotlin y Jetpack Compose, Android 8 o posterior.

## Antes de compilar

Falta `app/google-services.json`, que no se sube al repositorio. Se descarga desde la consola de
Firebase, proyecto `agendagps-8dd7f`, app Android `com.luisdevlandez.agendagps`.

Después, abre esta carpeta con Android Studio, o compila desde la terminal:

```bash
./gradlew assembleDebug
```

## Instalador para la clienta

```bash
./crear-instalador.sh
```

Genera `AgendaGPS-<versión>.apk`. La primera vez crea la firma en `~/AgendaGPS-firma`, fuera del
repositorio. La contraseña se puede guardar en el
Llavero del Mac. Guarda además una copia del archivo y de su contraseña en otro sitio: Android solo acepta actualizaciones
con la misma firma. Antes de enviar una actualización, sube `versionCode` y `versionName` en
`app/build.gradle.kts`.

## Probar sin tocar los datos reales

Con los emuladores de Firebase (Auth en el puerto 9099 y Firestore en el 8792) y el emulador de Android:

```bash
./gradlew assembleDebug -PuseEmulators=true
```

## Estructura

| Carpeta | Contenido |
|---|---|
| `data/` | Modelos y `SalonViewModel`, que lee y escribe en Firestore |
| `util/` | WhatsApp, recordatorios, fotos locales y formatos |
| `ui/` | Tema, componentes, navegación y pantallas |

Los nombres de los campos de Firestore son los mismos que en iOS y en `../firebase`. Si cambias uno,
cámbialo en todos. Cada escritura toca solo sus campos, para no borrar los de otra app.

Las fotos se guardan solo en el teléfono: no se comparten entre Android y iOS.
