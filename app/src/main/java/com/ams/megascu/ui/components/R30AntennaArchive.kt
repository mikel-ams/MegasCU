package com.ams.megascu.ui.components

/** Historical facts are separate from the fictional command and completion messages. */
internal fun r30AntennaArchive(version: String): List<String> = listOf(
    "[BOOT] MegasCU Core Engine v$version ... [OK]",
    "[INIT] Room DB: megascu.db | USSD Engine: Direct Dial ... [OK]",
    "[MODEM] LTE/4G Baseband Driver (Cubacel/ETECSA) ... [LOADED]",
    "[SEC] SMS Interceptor & Balance Parser ... [ACTIVE]",
    "",
    "C:\\MS-DOS\\MEGAS> EXEC_ANTENA_E-TCS.EXE --HISTORIC-BOOST --OVERRIDE-TARIFF-2025",
    "[CORE] CUBACEL: HISTORICAL CHANGELOG",
    "[ARCHIVE] Secuencia conmemorativa local. No modifica la red, el saldo ni las tarifas.",
    "",
    "[NET_1867] SUBMARINE · Se establece un enlace telegráfico por cable entre La Habana y Florida.",
    "[SYS_1909] SPARK · Estaciones cubanas de radiotelegrafía sin hilos amplían la comunicación marítima.",
    "[NET_1921] KEYWEST · Enlace telefónico submarino entre La Habana y Cayo Hueso.",
    "[SYS_1922] 2LC · Comienza la era de la radiodifusión cubana.",
    "[PATCH_1957] TROPOS · Enlace troposférico Cuba–Florida, con capacidad para 120 circuitos telefónicos y televisión.",
    "[SYS_1991] CUBACEL GENESIS · El 11 de diciembre comienza a operar Cubacel. Nace la telefonía celular en Cuba.",
    "[NET_2000] GSM · Comienza el despliegue de la segunda generación en 900 MHz. La voz móvil entra en la era digital.",
    "[SYS_2003] UNIFIED CORE · Se autoriza la integración de Cubacel y C-Com en ETECSA.",
    "[PATCH_2008] PUBLIC ACCESS · En abril se amplía la comercialización de líneas móviles a la población.",
    "[DATA_2014] NAUTA MAIL · El correo @nauta.cu llega a los teléfonos celulares.",
    "[SYS_2015] TRANSFER · El 10 de febrero comienza la operación de Transfermóvil.",
    "[NET_2015] HOTSPOT · Se ponen en servicio 35 zonas públicas Wi-Fi.",
    "[PATCH_2017] VOICE+SMS · Se incorporan ofertas prepago de minutos y mensajes.",
    "[DATA_2018] PACKET UNLOCK · El 6 de diciembre se comercializa Internet móvil mediante 3G.",
    "[NET_2019] LTE BOOST · Pruebas en marzo. Desde el 9 de octubre los clientes prepago pueden solicitar acceso 4G/LTE en 1800 MHz con USIM.",
    "[SYS_2021] CUP MIGRATION · Las tarifas y los saldos de telecomunicaciones pasan a pesos cubanos.",
    "[NET_2023] ARIMAO · Comienzan las pruebas del enlace submarino de fibra óptica entre Cuba y Martinica.",
    "[ALERT_2025] TARIFF LOCK · El 30 de mayo se introduce un límite de recargas nacionales de 360 CUP en 30 días y planes de datos extra.",
    "[WARN] Economy module: acceso condicionado por el costo y la capacidad disponible.",
    "[SEC_OVERRIDE] Ejecutando protocolo ficticio de liberación de impedimentos tarifarios...",
    "[OK] ARCHIVE RESTORED · Todas las épocas cargadas.",
    "",
    ">>> ¡OVERCLOCK DE RED ACTIVADO! <<<",
    "[SIM] Secuencia conmemorativa. No altera la velocidad, saldo ni tarifas de Cubacel."
)

/** Only fictional command prefixes get typing mistakes. The final text is never changed. */
internal fun r30AntennaTypo(line: String): Pair<String, String>? = when {
    line.startsWith("C:\\MS-DOS\\MEGAS> EXEC_ANTENA") -> "C:\\MS-DOS\\MEGAS> EXEC_AN" to "MTEN"
    line.startsWith("[ALERT_2025] TARIFF") -> "[ALERT_2025] TARI" to "FX"
    line.startsWith("[SEC_OVERRIDE] Ejecutando") -> "[SEC_OVERRIDE] Ejecu" to "nt"
    else -> null
}
