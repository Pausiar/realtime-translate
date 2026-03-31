# Traductor Polaco → Español en Tiempo Real

App Android nativa (Kotlin + Jetpack Compose) que traduce del polaco al español en tiempo real usando el micrófono.

## Características

- **Reconocimiento de voz en tiempo real** del polaco (usando Android SpeechRecognizer)
- **Traducción offline** con Google ML Kit (descarga el modelo una vez, luego funciona sin internet)
- **Texto a voz** en español (lee las traducciones en voz alta)
- **Historial** de traducciones en la sesión
- **Traducción parcial** mientras hablan (ves la traducción mientras la persona sigue hablando)

## Requisitos

- Android Studio (Hedgehog o superior)
- Android SDK 34
- Dispositivo Android con API 26+ (Android 8.0+)

## Cómo compilar

1. **Abre el proyecto en Android Studio**:
   - File → Open → selecciona la carpeta `realtime-translate`

2. **Espera a que Gradle sincronice** las dependencias

3. **Conecta tu dispositivo Android** o usa un emulador

4. **Ejecuta la app** con el botón ▶️ (Run)

## Cómo usar

1. Al abrir la app, se descargará automáticamente el modelo de traducción polaco-español (~30MB, solo la primera vez, necesita internet)
2. Cuando el modelo esté listo, el botón del micrófono se activará
3. Pulsa el botón del micrófono 🎤 para empezar a escuchar
4. Cuando alguien hable en polaco, verás:
   - El texto original en polaco
   - La traducción al español debajo
   - La app leerá la traducción en voz alta
5. Pulsa de nuevo el botón para detener

## Permisos necesarios

- **Micrófono** (`RECORD_AUDIO`): para escuchar el polaco
- **Internet**: solo para descargar el modelo de traducción la primera vez

## Tecnologías

- Kotlin + Jetpack Compose (UI)
- Google ML Kit Translation (traducción offline)
- Android SpeechRecognizer (reconocimiento de voz)
- Android TextToSpeech (lectura en voz alta)
