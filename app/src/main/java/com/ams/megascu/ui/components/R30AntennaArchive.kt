package com.ams.megascu.ui.components

/**
 * Historical facts are kept separate from fictional terminal diagnostics.
 * The archive is intentionally descriptive: ANTENA should feel like a boot log
 * discovering and restoring a real telecommunications timeline, not a short list.
 */
internal fun r30AntennaArchive(version: String): List<String> = listOf(
    "[BIOS] MegasCU Core Engine v$version · build profile detected ... [OK]",
    "[POST] Memory check: local archive mounted · volatile cache clean ... [OK]",
    "[INIT] Room DB: megascu.db | USSD Engine: Direct Dial ... [OK]",
    "[MODEM] Cubacel/ETECSA LTE Baseband Driver · compatibility layer loaded",
    "[SEC] SMS Interceptor & Balance Parser ... [ACTIVE]",
    "[I/O] Reading historical sectors 001–018 ...",
    "[I/O] Verifying timestamps, carrier records and legacy protocol markers ... [OK]",
    "",
    "C:\\MS-DOS\\MEGAS> EXEC_ANTENA_E-TCS.EXE --HISTORIC-BOOST --RESTORE-ARCHIVE",
    "[CORE] CUBACEL: HISTORICAL CHANGELOG",
    "[ARCHIVE] Registro conmemorativo local · datos históricos, comandos ficticios.",
    "[ARCHIVE] No modifica la red, el saldo, las recargas ni las tarifas.",
    "",
    "[NET_1867] SUBMARINE · Se establece un enlace telegráfico por cable entre La Habana y Florida.",
    "[TRACE] Primeras rutas internacionales de comunicación por cable; la distancia deja de ser una barrera puramente marítima.",
    "[SYS_1909] SPARK · Estaciones cubanas de radiotelegrafía sin hilos amplían la comunicación marítima.",
    "[TRACE] Señales de radio de largo alcance comienzan a complementar la infraestructura cableada.",
    "[NET_1921] KEYWEST · Entra en servicio el enlace telefónico submarino entre La Habana y Cayo Hueso.",
    "[TRACE] La conexión telefónica internacional gana una ruta directa a través del estrecho.",
    "[SYS_1922] 2LC · Comienza la era de la radiodifusión cubana.",
    "[TRACE] La voz pasa a transmitirse por ondas y llega de forma simultánea a miles de receptores.",
    "[PATCH_1957] TROPOS · Se despliega el enlace troposférico Cuba–Florida.",
    "[TRACE] Infraestructura de microondas sobre el horizonte; capacidad reportada de 120 circuitos telefónicos y televisión.",
    "[SYS_1991] CUBACEL GENESIS · El 11 de diciembre comienza a operar Cubacel.",
    "[TRACE] Nace la telefonía celular comercial en Cuba; se inicializa el primer núcleo de red móvil.",
    "[NET_2000] GSM MIGRATION · Comienza el despliegue de la segunda generación en 900 MHz.",
    "[TRACE] La voz móvil entra en la era digital y la red adopta una arquitectura celular GSM.",
    "[SYS_2003] UNIFIED CORE · Se autoriza la integración de Cubacel y C-Com en ETECSA.",
    "[TRACE] Consolidación institucional de servicios y recursos de telecomunicaciones bajo un mismo operador.",
    "[PATCH_2008] PUBLIC ACCESS · En abril se amplía la comercialización de líneas móviles a la población.",
    "[TRACE] Se elimina la restricción de acceso que limitaba la contratación de líneas a determinados usuarios.",
    "[DATA_2014] NAUTA MAIL · El correo @nauta.cu llega a los teléfonos celulares.",
    "[TRACE] El acceso al correo electrónico se integra al terminal móvil mediante configuración de datos.",
    "[SYS_2015] TRANSFERMÓVIL · El 10 de febrero comienza la operación de la plataforma.",
    "[TRACE] Se habilitan operaciones de pago y consulta desde el teléfono, conectando servicios financieros y telecomunicaciones.",
    "[NET_2015] HOTSPOT · Se ponen en servicio 35 zonas públicas Wi-Fi.",
    "[TRACE] La conectividad inalámbrica pública amplía los puntos de acceso fuera de la red móvil.",
    "[PATCH_2017] VOICE+SMS · Se incorporan ofertas prepago de minutos y mensajes.",
    "[TRACE] Nuevos paquetes comerciales permiten separar voz, mensajería y saldo principal.",
    "[DATA_2018] PACKET UNLOCK · El 6 de diciembre comienza la comercialización de Internet móvil mediante 3G.",
    "[TRACE] Los datos móviles pasan a estar disponibles comercialmente a escala nacional.",
    "[NET_2019] LTE BOOST · Pruebas durante marzo; el 9 de octubre se habilita el acceso 4G/LTE para clientes prepago con USIM.",
    "[TRACE] La banda de 1800 MHz incorpora una nueva capa de capacidad y velocidad a la red móvil.",
    "[ERR_11J21] ROUTE_TIMEOUT · 11.07.21 · Handshake externo interrumpido.",
    "[WARN] Gateway móvil sin respuesta; sesión de datos no disponible durante la ventana de diagnóstico.",
    "[SYS] Reintentando sincronización de reloj... paquete de estado incompleto.",
    "[RECOVERY] Registro local preservado · evento de conectividad archivado.",
    "[SYS_2021] CUP MIGRATION · Las tarifas y los saldos de telecomunicaciones pasan a pesos cubanos.",
    "[TRACE] La unificación monetaria modifica referencias de saldo, precios y sistemas de cobro.",
    "[NET_2023] ARIMAO · Comienzan las pruebas del enlace submarino de fibra óptica entre Cuba y Martinica.",
    "[TRACE] Nueva ruta internacional de fibra destinada a reforzar la capacidad de conectividad del país.",
    "[ALERT_2025] TARIFF RESTRUCTURE · 30.05.2025 · Se anuncia una nueva arquitectura comercial para el prepago móvil.",
    "[WARN] Recargas nacionales sujetas a un límite de 360 CUP por ciclo de 30 días.",
    "[WARN] Paquetes adicionales de datos y ofertas en USD incorporados al catálogo comercial.",
    "[SYS] Perfil tarifario anterior marcado como LEGACY; condiciones de acceso y precios modificados.",
    "[RECOVERY] Tabla histórica preservada para consulta · no representa precios vigentes.",
    "",
    "[CORE] Recalculando índice cronológico...",
    "[I/O] Comprobando integridad de sectores históricos...",
    "[PATCH] Restaurando referencias y metadatos de archivo...",
    "[MEM] Archive integrity: 100% · 18+ milestones indexed.",
    "[OK] ARCHIVE RESTORED · Secuencia histórica disponible.",
    "",
    ">>> ¡OVERCLOCK DE RED ACTIVADO! <<<",
    "[SIM] Secuencia conmemorativa. No altera la velocidad, saldo ni tarifas de Cubacel."
)

/** Only fictional command prefixes get typing mistakes. Historical facts stay intact. */
internal fun r30AntennaTypo(line: String): Pair<String, String>? = when {
    line.startsWith("C:\\MS-DOS\\MEGAS> EXEC_ANTENA") -> "C:\\MS-DOS\\MEGAS> EXEC_AN" to "MTEN"
    line.startsWith("[ALERT_2025] TARIFF") -> "[ALERT_2025] TARI" to "FX"
    line.startsWith("[CORE] Recalculando") -> "[CORE] Recalculan" to "d0"
    line.startsWith("[RECOVERY] Tabla histórica") -> "[RECOVERY] Tabla historica" to "a"
    else -> null
}
