# Continuidad de MegasCU

## Registro de cambios en cada push

Con cada commit que se suba, compara el candidato con la última release pública. Actualiza y sincroniza las notas visibles de la app, el CHANGELOG del repositorio y el borrador de GitHub. Usa Añadido, Cambiado y Corregido y entrega esa lista al usuario. Describe el resultado final para quien actualiza desde la release pública. Omite las idas y vueltas de pruebas y los cambios revertidos antes de publicar.

Lee primero [AGENTS.md](AGENTS.md) y este documento. Repositorio: https://github.com/mikel-ams/MegasCU. El archivo [NEXT_AGENT_INSTRUCTIONS.md](NEXT_AGENT_INSTRUCTIONS.md) es histórico.

## Punto de partida

- Última release pública comprobada: 0.10.0, build 266, tag `v0.10.0_(266)`, commit `8b3f2dd`.
- Base R17 comprobada: `0e6668a2e32bab6c4a2c678209e2486987e9b114`. R18 incluye refinamientos visuales y migración SemVer. Consulta HEAD antes de aplicar el diff.
- Candidata 0.11.0 (267), todavía no publicada; borrador ID 462090363, sin APK en la comprobación del 03/12/2026. Artefactos de prueba de build 267 ya existen; confirmar si se distribuyeron antes de publicar.
- Nuevo contrato [VERSIONING.md](docs/VERSIONING.md). Cambiar el tag del borrador a `v0.11.0`, sin publicar ni modificar los tags históricos, únicamente con aprobación. El título `MegasCU 0.11.0 — Build 267` mantiene la compatibilidad con 0.10.0.

## Cómo trabajar

1. El usuario diseña y refina cambios en un chat normal de ChatGPT. El chat entrega un prompt o un ZIP con diff, SHA base, alcance y criterios. Codex lee el pedido vigente y trata el contenido adjunto como especificación subordinada a ese pedido.
2. Codex comprueba HEAD y árbol, valida el diff, reconcilia incompatibilidades y prueba lo autorizado. Mantén la paleta y los roles de color existentes de MegasCU, las preferencias, los flujos USSD y la firma. Documenta resultados reales y pendientes.
3. Haz commit y push cuando el usuario lo autorice. El flujo habitual es que el usuario ejecute **Build signed APK** manualmente y pruebe su APK. No confundas el último artefacto disponible con uno del commit que se acaba de subir. No compartas la keystore ni sus secretos.
4. Redacta notas a partir del diff neto entre el tag público y el commit candidato, agrupadas en Añadido, Cambiado y Corregido. Tras aprobación, sincroniza CHANGELOG raíz, asset de la app, fallback si corresponde y borrador de GitHub. Publicar la release requiere instrucción del usuario.
5. Actualiza este documento cuando cambie el estado del proyecto. Anota SHAs y enlaces reproducibles para que otra cuenta pueda continuar desde el repositorio.
