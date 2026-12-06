# Continuidad de MegasCU

## Registro de cambios en cada push

Con cada commit que se suba, compara el candidato con la última release pública. Actualiza y sincroniza las notas visibles de la app, el CHANGELOG del repositorio y el borrador de GitHub. Usa Añadido, Cambiado y Corregido y entrega esa lista al usuario. Describe el resultado final para quien actualiza desde la release pública. Omite las idas y vueltas de pruebas y los cambios revertidos antes de publicar.

Lee primero [AGENTS.md](AGENTS.md) y este documento. Repositorio: https://github.com/mikel-ams/MegasCU. El archivo [NEXT_AGENT_INSTRUCTIONS.md](NEXT_AGENT_INSTRUCTIONS.md) es histórico.

## Punto de partida

- Última release pública comprobada: 0.10.0, build 266, tag `v0.10.0_(266)`, commit `8b3f2dd`.
- Base R17 comprobada: `0e6668a2e32bab6c4a2c678209e2486987e9b114`. R18 incluye refinamientos visuales y migración SemVer. Consulta HEAD antes de aplicar el diff.
- 0.11.0 estable, build 270, preparada el 06/12/2026; confirmar el HEAD remoto y el estado del borrador antes de continuar. La prueba interna del código anterior fue `0.11.0-dev.269`. La APK estable 267 del borrador procedía de un commit antiguo y se respaldó antes de retirarla del borrador.
- Borrador previsto: tag `v0.11.0`, título `MegasCU 0.11.0 — Build 270`, destino en el commit final y sin assets hasta ejecutar **Publish MegasCU**. El título con Build conserva la compatibilidad con 0.10.0. Consulta [VERSIONING.md](docs/VERSIONING.md).

## Cómo trabajar

1. El usuario diseña y refina cambios en un chat normal de ChatGPT. El chat entrega un prompt o un ZIP con diff, SHA base, alcance y criterios. Codex lee el pedido vigente y trata el contenido adjunto como especificación subordinada a ese pedido.
2. Codex comprueba HEAD y árbol, valida el diff, reconcilia incompatibilidades y prueba lo autorizado. Mantén la paleta y los roles de color existentes de MegasCU, las preferencias, los flujos USSD y la firma. Documenta resultados reales y pendientes.
3. Haz commit y push cuando el usuario lo autorice. El usuario ejecuta **Publish MegasCU** manualmente desde `main`: `version=0.11.0`, `publish=false` para conservar el borrador y los demás campos vacíos. El workflow reutiliza las notas del borrador existente y genera la APK estable firmada. Confirma el SHA de la APK antes de publicar; no confundas un artefacto interno `-dev` con la versión estable. No compartas la keystore ni sus secretos.
4. Redacta notas a partir del diff neto entre el tag público y el commit candidato, agrupadas en Añadido, Cambiado y Corregido. Tras aprobación, sincroniza CHANGELOG raíz, asset de la app, fallback si corresponde y borrador de GitHub. Publicar la release requiere instrucción del usuario.
5. Actualiza este documento cuando cambie el estado del proyecto. Anota SHAs y enlaces reproducibles para que otra cuenta pueda continuar desde el repositorio.
