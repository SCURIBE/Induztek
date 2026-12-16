package com.scarlett.induztek.Repository.Retrofit

import com.scarlett.induztek.Repository.model.Equipo
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ApiService {

    // CRUD de equipos
    @GET("/api/equipos")
    suspend fun obtenerEquipos(): Response<List<Equipo>>

    @GET("/api/equipos/{id}")
    suspend fun obtenerEquipo(@Path("id") id: Int): Response<Equipo>

    @POST("/api/equipos")
    suspend fun crearEquipo(@Body equipo: Equipo): Response<Equipo>

    @PUT("/api/equipos/{id}")
    suspend fun actualizarEquipo(
        @Path("id") id: Int,
        @Body equipo: Equipo
    ): Response<Equipo>

    @DELETE("/api/equipos/{id}")
    suspend fun eliminarEquipo(@Path("id") id: Int): Response<Unit>


    // CRUD de pruebas
    @GET("/api/pruebas")
    suspend fun obtenerPruebas(): Response<List<PruebaDto>>

    @GET("/api/pruebas/{id}")
    suspend fun obtenerPrueba(
        @Path("id") id: Long
    ): Response<PruebaDto>

    @POST("/api/pruebas")
    suspend fun crearPrueba(
        @Body prueba: PruebaDto
    ): Response<PruebaDto>

    @PUT("/api/pruebas/{id}")
    suspend fun actualizarPrueba(
        @Path("id") id: Long,
        @Body prueba: PruebaDto
    ): Response<PruebaDto>

    @DELETE("/api/pruebas/{id}")
    suspend fun eliminarPrueba(
        @Path("id") id: Long
    ): Response<Unit>
}
