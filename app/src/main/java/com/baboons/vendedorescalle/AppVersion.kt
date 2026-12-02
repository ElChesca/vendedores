package com.baboons.vendedorescalle

/** Texto visible de la versión instalada. En qa, versionName ya trae el sufijo "-testing". */
fun textoVersionApp(
    versionName: String = BuildConfig.VERSION_NAME,
    versionCode: Int = BuildConfig.VERSION_CODE
): String = "Versión $versionName ($versionCode)"
