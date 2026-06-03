# Realtime Translate · Polaco → Español

App Android nativa (Kotlin + Jetpack Compose) para escuchar polaco con el micrófono, transcribirlo, traducirlo al español y reproducir la traducción en voz alta.

## Funciones implementadas

- Reconocimiento de voz en polaco con `SpeechRecognizer` y resultados parciales cuando Android los entrega.
- Traducción polaco → español con Google ML Kit Translation.
- Descarga automática del modelo de traducción la primera vez que se abre la app.
- Lectura en voz alta en español con `TextToSpeech`, preferentemente `es-ES` y fallback a español genérico.
- Control para activar/desactivar lectura automática.
- Control de velocidad de voz.
- Botones para repetir la última traducción o detener la lectura.
- Debounce para traducciones parciales y protección contra frases repetidas.
- Reinicio automático moderado del reconocimiento mientras el modo escucha sigue activo.
- Estados visibles para modelo, escucha, traducción, reproducción de voz, permisos y errores.
- Historial simple de traducciones de la sesión.
- Landing estática para GitHub Pages en `docs/`.

## Requisitos

- Android Studio Hedgehog o superior.
- Android SDK 34.
- Dispositivo Android API 26+.
- Un servicio de reconocimiento de voz disponible en el dispositivo Android.

## Compilar la app

```bash
./gradlew clean build
```

Para generar una APK debug:

```bash
./gradlew assembleDebug
```

La APK debug queda normalmente en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Publicar una APK en la landing

La landing enlaza a esta ruta relativa:

```text
docs/downloads/realtime-translate.apk
```

Si quieres que el botón **Descargar APK** descargue un archivo real:

1. Genera una APK (`./gradlew assembleDebug` o tu build release firmado).
2. Copia el archivo a `docs/downloads/realtime-translate.apk`.
3. Haz commit y push a `main`.

> Actualmente el repositorio mantiene `docs/downloads/.gitkeep` como placeholder. No se incluye una APK real en Git.

## Desplegar GitHub Pages

El workflow `.github/workflows/pages.yml` publica la carpeta `docs` cuando se hace push a `main`.

URL esperada del sitio:

```text
https://pausiar.github.io/realtime-translate/
```

También puedes previsualizar la web estática localmente con:

```bash
python3 -m http.server 8000 --directory docs
```

Luego abre `http://localhost:8000`.

## Cómo usar la app

1. Abre la app.
2. Espera a que se descargue el modelo de traducción polaco-español la primera vez.
3. Concede el permiso de micrófono.
4. Pulsa el botón del micrófono para empezar a escuchar.
5. Habla en polaco.
6. Revisa la transcripción y la traducción en pantalla.
7. Si la lectura automática está activada, la app reproducirá la traducción en español.
8. Pulsa de nuevo el micrófono para detener la escucha.

## Permisos

- `RECORD_AUDIO`: necesario para escuchar y transcribir voz desde el micrófono.
- `INTERNET`: necesario para descargar el modelo inicial de Google ML Kit y puede ser usado por el servicio de reconocimiento de voz del dispositivo.

## Privacidad

La app usa el micrófono para capturar audio mientras el usuario activa la escucha. La traducción usa Google ML Kit Translation y el modelo se descarga con internet la primera vez. Una vez disponible el modelo, ML Kit puede traducir localmente. El reconocimiento de voz depende de `SpeechRecognizer` y del proveedor configurado en el dispositivo Android, por lo que su comportamiento de red puede variar según el sistema/servicio instalado.

## Tecnologías

- Kotlin.
- Jetpack Compose + Material 3.
- Android SpeechRecognizer.
- Google ML Kit Translation.
- Android TextToSpeech.
- GitHub Pages con sitio estático en `docs/`.
