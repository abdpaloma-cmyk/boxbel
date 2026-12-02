# Mi Almacén · integración Android con ML Kit

Este proyecto abre el HTML de la app dentro de un WebView y añade un puente nativo para ML Kit. El reconocimiento se procesa en el móvil, sin una API key ni una llamada a un servicio de IA. Incluye modelos empaquetados para que las funciones estén disponibles sin descargar modelos en el primer uso.

## Funciones conectadas
- Etiquetas generales de una foto con ML Kit Image Labeling. La app muestra sugerencias y requiere que confirmes cuáles son objetos reales. No es un modelo que cuente cada objeto de una caja.
- Texto de recibos con ML Kit Text Recognition. Muestra OCR para revisar; no inventa precio o garantía.
- Lectura de códigos QR de caja con ML Kit Barcode Scanning.

## Generar el APK sin instalar Android Studio

El proyecto incluye un flujo de GitHub Actions que compila el APK en un equipo de GitHub. No hace falta instalar Android Studio en tu PC.

1. Descomprime este ZIP en el PC.
2. Sube la carpeta `MiAlmacen-MLKit-Android` a un repositorio de GitHub. Puedes hacerlo con GitHub Desktop; asegúrate de subir también la carpeta oculta `.github/workflows`.
3. En GitHub, abre el repositorio y entra en **Actions**. Selecciona **Crear APK de Mi Almacén** y pulsa **Run workflow**. El flujo manual debe estar en la rama principal para que aparezca.
4. Cuando termine en verde, abre esa ejecución, baja a **Artifacts** y descarga `MiAlmacen-APK`.
5. Descomprime el artefacto y pasa `app-debug.apk` al móvil para instalarlo.

La primera compilación descarga Gradle, dependencias de ML Kit y Android SDK, así que necesita internet. El APK es de depuración y no está firmado para publicar en Google Play. GitHub conserva el artefacto durante 7 días; después puedes volver a ejecutar el flujo.

## Generarlo con Android Studio

También puedes abrir esta carpeta en Android Studio y elegir **Build > Build APK(s)**. El resultado estará en `app/build/outputs/apk/debug/app-debug.apk`.
