
# Contrato de versionado y distribución MegasCU (R18.1)

Fuente de verdad: `app/build.gradle.kts`. SemVer 2.0.0: https://semver.org/.
La candidata no publicada conserva `versionName = "0.11.0"` y `versionCode = 267`.

| Concepto | Contrato |
|---|---|
| versionName | SemVer limpio (`0.11.0`, `1.1.0-beta.1`, `1.1.0-rc.1`) |
| versionCode | Entero Android positivo, estrictamente creciente entre builds distribuidas |
| Tag | `v0.11.0` |
| Título | `MegasCU 0.11.0 — Build 267` |
| APK | `MegasCU_0.11.0_267.apk` |
| SHA-256 | `MegasCU_0.11.0_267.apk.sha256`, contiene nombre exacto y hash |
| Metadatos | `build.json` como artefacto del workflow; identificador opcional `0.11.0+267` |
| Canal | Stable para instalación estable, Preliminary para instalación preliminar |
| Borrador | true hasta aprobación; prerelease false para 0.11.0 |

La precedencia SemVer ignora `+metadata`. El ordinal de `beta.1` o `rc.2` no es un build.
El cliente nuevo reconoce números explícitos en tag histórico, título, APK y metadatos numéricos
acordados. Si discrepan, descarta la release. El cliente no autoriza instalación sin build superior,
ni una regresión semántica. Una instalación estable recibe solo releases estables. Una instalación
preliminar puede pasar a estable; a partir de entonces usa Stable. No se añade una preferencia visual.
Los tags históricos con guiones bajos son exclusivamente un adaptador, no SemVer estricto.

## Puente obligatorio desde 0.10.0

- Tag público inmutable: `v0.10.0_(266)` apunta a `8b3f2dd174371b6425ae3d5581496aafdb7e090d`.
- Su actualizador reconoce `Build 267` del título y compara builds. **No cambiar el título de la candidata.**
- R17 reconoce también el build desde el APK, pero confunde `beta.1` con build 1.
- No publicar nuevas prereleases durante la transición: los clientes antiguos no pueden obtener las nuevas reglas hasta actualizarse.
- `0.10.0 → 0.11.0 → futuras versiones` requiere el mismo `applicationId` y la misma firma de producción.
- Conservar el APK público y los tags históricos. Nunca cambiar retrospectivamente assets o identidad de una release pública.
- La comprobación SHA-256 en MegasCU sigue deliberadamente desactivada: calcular y almacenar el hash no equivale a verificarlo. La firma y la identidad del paquete sí se comprueban; no se modifica el módulo ETECSA.
- La caché histórica se conserva, pero se invalida su autorización de instalación hasta una nueva comprobación (migración idempotente). Los descartes se trasladan a build con marca máxima monotónica; se mantienen preferencias no relacionadas.

## Migrar el borrador (solo tras autorización)

Estado comprobado el 03/12/2026: HEAD R17 `0e6668a2e32bab6c4a2c678209e2486987e9b114`, release ID `462090363`, `draft=true`, `prerelease=false`, sin assets, tag de borrador `v0.11.0_(267)`. Ninguna de las refs `v0.11.0_(267)` y `v0.11.0` existía. Revalidar antes de actuar.

1. Integrar y probar el diff. Confirmar HEAD final de `main`, que la release aún sea borrador, y decidir build. Artefactos R15/R16/R17 existen con Gradle 267; no se sabe si fueron instalados fuera de CI. Si hubo distribución a usuarios, recomendar versionCode 268 y actualizar todas las referencias candidatas con autorización. No publicar dos APK distintos como 267.
2. Verificar con `git ls-remote --tags origin` que no existe un tag nuevo conflictivo. No borrar refs históricas.
3. Establecer `APPROVED_SHA` al SHA completo del commit revisado. Verificar el borrador con `gh api repos/mikel-ams/MegasCU/releases/462090363` y comprobar identidad, estado, ausencia de publicación y assets. En la interfaz de GitHub editar exclusivamente ese borrador, tag `v0.11.0`, título `MegasCU 0.11.0 — Build 267`, target al SHA aprobado, prerelease desactivado. Guardar como borrador. Si la UI no permite un SHA exacto, tras comprobar nuevamente el borrador, usar (con autorización):

   ```sh
   gh api --method PATCH repos/mikel-ams/MegasCU/releases/462090363 \
     -f tag_name=v0.11.0 -f 'name=MegasCU 0.11.0 — Build 267' \
     -f target_commitish="$APPROVED_SHA" -F draft=true -F prerelease=false
   ```

4. Ejecutar manualmente **Build signed APK** sobre el commit aprobado. `release_tag` vacío genera únicamente artefactos. Para adjuntar al borrador autorizado usar `release_tag=v0.11.0` y `expected_commit=<SHA completo>`. El workflow valida versión real, build, paquete, firma, coincidencia con Gradle y SHA del commit. Antes de subir artefactos descarga el APK público 266, comprueba su hash histórico y compara el certificado con la candidata. Nunca publica ni crea tags. Un reintento conserva assets idénticos confirmados por tamaño, estado y digest remoto; adjunta únicamente los faltantes. Si hay un asset distinto, incompleto o sin digest verificable, se bloquea; una sustitución requiere inspección, aprobación y retirada manual del asset del **borrador**, nunca de una release pública. No publicar simultáneamente mientras se adjuntan los assets (GitHub no ofrece una operación atómica que condicione upload a draft).
5. Descargar el APK firmado del run correcto, verificar su firma contra el APK público de 0.10.0, instalar 0.10.0 real en dispositivo y probar detección usando el fixture/servidor de pruebas y luego actualización de extremo a extremo con un procedimiento de publicación autorizado. Confirmar datos y preferencias intactos, sin downgrade, sin instalar por error otra build. La publicación exige aprobación expresa.
6. Sincronizar notas visibles, changelog, fallback, README y borrador; no afirmar que se publicó mientras siga como borrador. Al publicar ajustar fecha/estado de la entrada candidata.

## Validación

`./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`

`python3 -m unittest discover -s scripts -p test_release_contract.py`

Fixtures de `app/src/test/resources/releases`: `historical` contiene campos públicos reales; `bridge-synthetic` y `draft-synthetic` son simulaciones explícitas de la candidata. Las pruebas unitarias no sustituyen la verificación de firma en el dispositivo ni la prueba E2E del cliente 0.10.0. Las releases y secretos remotos no se modifican mediante este diff.
