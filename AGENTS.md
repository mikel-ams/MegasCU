# Instrucciones Persistentes (Reglas de Oro)

## Registro de cambios en cada push

Con cada commit que se suba, compara el candidato con la última release pública. Actualiza y sincroniza las notas visibles de la app, el CHANGELOG del repositorio y el borrador de GitHub. Usa Añadido, Cambiado y Corregido y entrega esa lista al usuario. Describe el resultado final para quien actualiza desde la release pública. Omite las idas y vueltas de pruebas y los cambios revertidos antes de publicar.

## Continuidad del proyecto

Lee [Next-IA.md](Next-IA.md) junto con estas instrucciones antes de trabajar. Describe el flujo vigente con ChatGPT, Codex y GitHub Actions, y el estado conocido de la próxima versión. Confirma el HEAD, la última release pública y los resultados del workflow en GitHub antes de usar un SHA o estado registrado allí. Las instrucciones explícitas del usuario determinan si se debe editar, compilar, hacer push o publicar.


1. **Compilación Fresca en Release, Subida de APK y Enlaces de Descarga (Dual Upload):**
   - **Limpieza de APKs Residuales:** Antes de compilar, elimina siempre cualquier binario previo:
     ```bash
     rm -f MegasCU_*.apk app/build/outputs/apk/release/*.apk app/build/outputs/apk/debug/*.apk
     ```
   - **Compilación Oficial:** Solo cuando se autorice, ejecuta `./gradlew :app:assembleRelease` con la keystore oficial de producción (`keystore/release-key.jks`).
   - **Copia y Renombrado:** Verifica los metadatos efectivos del APK y usa `MegasCU_<versionName>_<versionCode>.apk` (ejemplo: `MegasCU_0.11.0_267.apk`). El workflow manual verifica y prepara el nombre, SHA-256 y commit.
   - **Subida Dual:** Solo cuando se autorice compartir el APK, utiliza el archivo nuevo con el nombre oficial:
     - **Litterbox (Catbox):**
       ```bash
       LITTERBOX_URL=$(curl -s -F "reqtype=fileupload" -F "time=72h" -F "fileToUpload=@${APK_FILE}" https://litterbox.catbox.moe/resources/internals/api.php)
       ```
     - **Tempfiles (tmpfiles.org):**
       ```bash
       TMP_RESP=$(curl -s -F "file=@${APK_FILE}" -F "expire=28800" https://tmpfiles.org/api/v1/upload)
       ```
       - La respuesta JSON contiene la URL en `.data.url` (ej: `https://tmpfiles.org/3973950/megascu_0.9.3-beta_(260).apk`).
       - **Página de Vista:** URL directa devuelta por la API (`https://tmpfiles.org/<id>/<archivo>`).
       - **Descarga Directa:** Transformar insertando `/dl/` tras el dominio (`https://tmpfiles.org/dl/<id>/<archivo>`) o extraer con `echo "$TMP_VIEW_URL" | sed 's|tmpfiles.org/|tmpfiles.org/dl/|'`.
   - **Presentación al Usuario:** Muestra siempre los 3 enlaces claros y estructurados:
     - 📦 **Litterbox (Catbox):** `<url_litterbox>` *(Válido por 72 horas)*
     - 📄 **Tempfiles (Página de Vista):** `<url_vista_tempfiles>`
     - 📥 **Tempfiles (Descarga Directa):** `<url_descarga_directa_tempfiles>`
   - **Sincronización con AI Studio:** Ejecuta `compile_applet` tras compilar para actualizar la vista previa interactiva en el emulador web.

2. **Resumen Estructurado de Cambios:** Al finalizar cada turno de modificaciones, entrega siempre un resumen claro, estructurado y profesional de los cambios realizados.

3. **Sistema Estricto de Versionado:**
   - `app/build.gradle.kts` es fuente de verdad: `versionName` SemVer 2.0.0 limpio (X.Y.Z o X.Y.Z-alpha.1/beta.1/rc.1); `versionCode` entero positivo y creciente para cada compilación distribuida. No confundir el ordinal con el build.
   - Tag `v<versionName>`; título `MegasCU <versionName> — Build <versionCode>`; APK `MegasCU_<versionName>_<versionCode>.apk`. Mantener el título con Build para clientes antiguos.
   - Respetar [docs/VERSIONING.md](docs/VERSIONING.md), probar la actualización desde 0.10.0 y conservar tags/APK publicados. No publicar, firmar, sustituir assets o hacer push sin autorización. SHA-256 calculado pero no comparado hasta autorización expresa.

4. **Manejo Estricto Byte a Byte de Recursos Binarios (Fuentes e Imágenes):**
   - Todos los binarios (.ttf y .webp) provienen de los archivos comprimidos fuente de referencia (`res_font.zip` / `res_fonts.zip` para las fuentes TrueType Space Mono y `res_images.zip` para las imágenes del menú).
   - NUNCA deben modificarse con herramientas de texto, editores de código o convertidores que inserten secuencias de reemplazo (`EF BF BD`) o alteren sus bytes.
   - En cada compilación y verificación de la app, se comprueban los hashes MD5 y SHA-256 de los archivos en `src/main/res/` para certificar su integridad absoluta.

5. **Gestión Detallada del Registro de Cambios (CHANGELOG y App):**
   - **En `CHANGELOG.md`:** Cada vez que se publique una nueva versión o se consoliden cambios, se documenta bajo los estándares *Keep a Changelog 1.1.0* y *Semantic Versioning 2.0.0*:
     ```markdown
     ## [X.Y.Z] - YYYY-MM-DD — Build W

     ### Añadido
     - **Título en Negrita:** Descripción clara de la nueva funcionalidad o componente.

     ### Cambiado
     - **Título en Negrita:** Descripción de modificaciones, optimizaciones y refactorizaciones.

     ### Corregido
     - **Título en Negrita:** Descripción de correcciones de errores y bugs resueltos.
     ```
   - **Dentro de la App (`ChangelogBottomSheet.kt`):**
     - Actualizar la lista `defaultFallback` en `ChangelogRepository` agregando la nueva versión con `isLatest = true` y cambiando la versión previa a `isLatest = false`.
     - Clasificar cada cambio en su sección correspondiente (`ChangeCategory.ADDED`, `ChangeCategory.CHANGED`, `ChangeCategory.FIXED`, etc.) manteniendo el formato `"Título: Descripción"`.
   - **Bloque Copiable para GitHub Releases:** Proporcionar SIEMPRE al final de la respuesta un bloque de código markdown listo para copiar y pegar en las notas de la Release de GitHub.

6. **Exclusión Estricta de Ajustes de Desarrollo en CHANGELOG:**
   - Cualquier cambio, añadido, ajuste o eliminación correspondiente a las herramientas internas, Laboratorios de Pruebas u Opciones de Desarrollador NO debe reflejarse nunca en `CHANGELOG.md`, en las notas de versión de la app ni en las publicaciones de GitHub Releases.

7. **Protección e Inmunidad Estricta de Keystore (`keystore/release-key.jks` y `app/keystore.properties`):**
   - La carpeta `keystore/`, el almacén `keystore/release-key.jks` y `app/keystore.properties` son estrictamente requeridos para la firma oficial de producción.
   - Queda TERMINANTEMENTE PROHIBIDO eliminar, limpiar, reescribir o mover estos archivos en scripts o comandos `rm`.

8. **Actualización de Insignias y Recursos en README.md:**
   - Cada vez que se actualice la versión de la aplicación, se DEBE actualizar la insignia de versión en `README.md`:
     ```markdown
     [![Version: X.Y.Z](https://img.shields.io/badge/Version-X.Y.Z-007ACC?style=flat&logo=android&logoColor=white)](CHANGELOG.md)
     ```
     garantizando que refleje fielmente el estado actual del repositorio junto con la cabecera visual de la aplicación.


