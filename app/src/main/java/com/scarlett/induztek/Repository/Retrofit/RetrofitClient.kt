package com.scarlett.induztek.Repository.Retrofit

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object BackendRetroFitClient {
    // 10.0.2.2 es tu computador visto desde el emulador. En un teléfono
    // real, cambia esto por la IP de tu PC (ipconfig -> "Dirección IPv4"),
    // y agrégala también en res/xml/network_security_config.xml.
    // Las rutas de ApiService ya empiezan con /api/, por eso aquí no va.
    private const val BASE_URL = "http://192.168.100.63:8080/"

    val instance: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
