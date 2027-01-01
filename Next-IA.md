# Continuidad de MegasCU

## Registro de cambios en cada push

Con cada commit que se suba, compara el candidato con la última release pública. Actualiza y sincroniza las notas visibles de la app, el CHANGELOG del repositorio y el borrador de GitHub. Usa Añadido, Cambiado y Corregido y entrega esa lista al usuario. Describe el resultado final para quien actualiza desde la release pública. Omite las idas y vueltas de pruebas y los cambios revertidos antes de publicar.

Lee primero [AGENTS.md](AGENTS.md) y este documento. Repositorio: https://github.com/mikel-ams/MegasCU. El archivo [NEXT_AGENT_INSTRUCTIONS.md](NEXT_AGENT_INSTRUCTIONS.md) es histórico.

## Punto de partida

- Última release pública comprobada: 0.11.1, build 271, tag `v0.11.1`, commit `ef0f788375e650918a6dafe03f69bddd1b2bcae6`.
- Base R17 comprobada: `0e6668a2e32bab6c4a2c678209e2486987e9b114`. R18 incluye refinamientos visuales y migración SemVer. Consulta HEAD antes de aplicar el diff.
- R30 A2/B1/B2/C1/D1: base `1f0dc3a7964928d4a0aa23a3d58e7dcbde28de0b`. Categoría del catálogo, transiciones de navegación/bienvenida, máscara nativa Cookie9Sided y crónica ANTENA documentada en docs/R30-ANTENA-HISTORY.md. Validar compilación Android, gesto Atrás, seis pasos, accesibilidad, ahorro de batería y revelado al finalizar antes de publicar.
- R29 A–F sobre `415eaec347e835063a63c18e666f4d525fd30f0d`. Insignias del README, inicio compartido, fondos giratorios, bordes alfa, tutorial y categorías de Configuración. Verificar en Android la apertura y el regreso, los modos simple y experto y el ahorro de batería. Se mantiene la candidata 0.11.2 (272).
- Base del DIFF R25: `d460cc6cb2f405b16d12226e5b5771ed78044b28`.
- Base de R26: `2547dc35b17ccafe0dfc992dc4d4e1d89d218883`. El perfil corporativo y su consulta candidata *111# son experimentales. Deben validarse con una SIM real antes de anunciar compatibilidad completa. R26 incorpora la órbita circular aprobada de Acerca de.
- Próxima candidata: 0.11.2, build 272; tag previsto `v0.11.2`, título `MegasCU 0.11.2 — Build 272`. Consulta [VERSIONING.md](docs/VERSIONING.md).

## Cómo trabajar

1. El usuario diseña y refina cambios en un chat normal de ChatGPT. El chat entrega un prompt o un ZIP con diff, SHA base, alcance y criterios. Codex lee el pedido vigente y trata el contenido adjunto como especificación subordinada a ese pedido.
2. Codex comprueba HEAD y árbol, valida el diff, reconcilia incompatibilidades y prueba lo autorizado. Mantén la paleta y los roles de color existentes de MegasCU, las preferencias, los flujos USSD y la firma. Documenta resultados reales y pendientes.
3. Haz commit y push cuando el usuario lo autorice. El usuario ejecuta **Publish MegasCU** manualmente desde `main`: `version=0.11.2`, `publish=false` para conservar el borrador y los demás campos vacíos. El workflow reutiliza las notas del borrador existente y genera la APK firmada. Confirma el SHA de la APK antes de publicar; no confundas un artefacto interno `-dev` con la versión estable. No compartas la keystore ni sus secretos.
4. Redacta notas a partir del diff neto entre el tag público y el commit candidato, agrupadas en Añadido, Cambiado y Corregido. Tras aprobación, sincroniza CHANGELOG raíz, asset de la app, fallback si corresponde y borrador de GitHub. Publicar la release requiere instrucción del usuario.
5. Actualiza este documento cuando cambie el estado del proyecto. Anota SHAs y enlaces reproducibles para que otra cuenta pueda continuar desde el repositorio.
