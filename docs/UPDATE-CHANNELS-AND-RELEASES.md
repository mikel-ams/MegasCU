# MegasCU — Actualizaciones y publicaciones (R20.1 propuesta)

## Uso de la aplicación

Configuración > Actualizaciones: tarjeta de versión instalada (C), estado, canal, preferencias e historial (B).

- Estable: solo releases definitivas. Beta: releases preliminares (incluidas las RC) y estables. La suscripción persiste al actualizar y no depende del modo desarrollador.
- Una instalación preliminar sin preferencia previa conserva el acceso a preliminares; el resto comienza en Estable. No se fuerzan downgrades. Volver a Estable puede requerir esperar.
- Una comprobación manual revalida GitHub; «Ver actualización» abre el candidato conocido y «Comprobar de nuevo» consulta otra vez. El catálogo de historial se guarda localmente (hasta 40 estables y 40 preliminares válidas); conserva el historial de cambios incluido en la APK.
- Una interrupción de red conserva temporalmente el fichero parcial solo si existe revisión del asset, tamaño esperado y ETag fuerte. Reintentar reanuda con Range/If-Range si el servidor confirma el mismo objeto; de lo contrario reinicia de forma segura. Cancelar elimina el parcial. Los parciales caducan en 24 horas. No se instala un fichero parcial.
- SHA-256: no se activa la comparación automática en la app (decisión aprobada). La firma, paquete, versión, tamaño y autorización de sesión se mantienen. No se eliminan las verificaciones de firma ni las operaciones de hash preexistentes de CI.

## Compilar desde el teléfono

- Actions > Build Internal APK > Run workflow > main. Introduce la versión base (opcional), ejecuta y descarga el ZIP de Artifacts que contiene la APK firmada. Ejemplo: `0.12.0-dev.268` (build 268). No se crea release ni tag. El artefacto caduca a los 7 días; la app instalada y sus datos no se borran. Los artefactos de un repositorio público no son privados.
- Actions > Publish MegasCU > Run workflow > main. Introduce `version` (`0.12.0-beta.1`, `0.12.0-rc.1` o `0.12.0`), notas opcionales y `source_commit` si deseas reutilizar el SHA mostrado en una prueba interna exitosa de main. Si se deja vacío, se compila el commit actual. Se recompila el código aprobado con identidad pública, no se reutiliza la APK DEV. Deja `publish` desmarcado para preparar borrador; marcado publica tras validaciones. No rellenes campos legados en modo nuevo.
- DEV usa el mismo paquete, firma y datos. Muestra distintivo DEV en Actualizaciones, pausa comprobaciones/instalaciones públicas y utiliza una preferencia independiente para el modo desarrollador (por defecto activo). Al instalar la siguiente APK pública de build mayor se recuperan las preferencias públicas. No se cambian datos ni se exige desinstalar. La transición DEV → pública se hace descargando e instalando manualmente la APK pública; después vuelve el actualizador normal.
- Ambos workflows comparten la compilación, firma y grupo de concurrencia. Ejecuta uno cada vez; GitHub puede sustituir una ejecución pendiente si se acumulan solicitudes. El build aumenta globalmente por encima del código, releases y borradores existentes, y del contador persistente `megascu-build-counter`. Esta rama auxiliar, creada automáticamente por Actions, solo registra reservas mediante commits de metadatos; nunca modifica main ni crea tags de pruebas. No se debe borrar, renombrar ni retroceder. Un fallo puede consumir un número, sin reutilizarlo. No depende de los artefactos caducados. Al migrar, incluye en el máximo de partida cualquier build privado anterior que no figure en Gradle ni releases (si existiera, elevar primero la versión base bajo revisión del propietario).
- Una publicación pública debe tener build mayor que cualquier DEV ya instalada. Un borrador anterior a una nueva DEV podría quedar por debajo: en ese caso genera una versión pública nueva; no publiques manualmente borradores antiguos. La reserva y la publicación automática se serializan. No se reemplazan releases ni assets. El flujo legado solo adjunta borradores canónicos de build global válido; el antiguo modo de artefacto sin versión se sustituye por Build Internal APK.
- `build.json` identifica versión, build, SHA fuente y modalidad. Los valores se inyectan durante Gradle; no se modifica versionName/versionCode de main. No es necesario introducir SHA-256 manualmente ni configurar nuevos secretos. Se mantienen las verificaciones CI de firma y hash ya existentes.

Para reanudar una subida parcial, rellena `recovery_run` con el ID de la ejecución que subió el artefacto original a Actions. Mantén la versión y el SHA de la reserva. El workflow reutiliza ese APK, vuelve a validar su firma y sus metadatos y conserva los adjuntos que coincidan. El artefacto debe estar disponible y la reserva global debe seguir vigente.

## Validaciones antes de publicar

`python3 -m unittest discover -s scripts -p 'test_*.py'`

`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`

Probar en Android: cambio de canales (incluido durante una comprobación/descarga), permisos de instalación y notificación, modo simple, temas claro/oscuro/AMOLED y texto grande; beta → RC → estable; historial sin conexión, respuestas 304 y rate limit; descargas 200/206/416, corte de red, ETag cambiado, fichero corrupto y firma distinta; comprobar actualización desde build 266 y versión actual con firma de producción. Probar el workflow primero en modo borrador. No se debe publicar hasta confirmar los resultados.
