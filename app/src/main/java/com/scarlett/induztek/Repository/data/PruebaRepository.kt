package com.scarlett.induztek.Repository.data

import com.scarlett.induztek.Repository.Retrofit.BackendRetroFitClient
import com.scarlett.induztek.Repository.Retrofit.PruebaDto
import com.scarlett.induztek.Repository.Retrofit.toDto
import com.scarlett.induztek.Repository.model.Medicion
import com.scarlett.induztek.Repository.model.Prueba
import com.scarlett.induztek.Repository.model.PruebaConMediciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class PruebaRepository(
    private val pruebaDao: PruebaDao,
    private val apiService: com.scarlett.induztek.Repository.Retrofit.ApiService =
        BackendRetroFitClient.instance
) {

    // CONSULTAS LOCALES

    fun obtenerTodas(): Flow<List<PruebaConMediciones>> {
        return pruebaDao.obtenerTodasConMediciones()
    }

    fun obtenerPorId(id: Int): Flow<PruebaConMediciones?> {
        return pruebaDao.obtenerPorIdConMediciones(id)
    }

    fun obtenerPorEquipo(equipoId: Int): Flow<List<PruebaConMediciones>> {
        return pruebaDao.obtenerPorEquipoConMediciones(equipoId)
    }

    // REGISTRO LOCAL

    suspend fun registrar(
        prueba: Prueba,
        mediciones: List<Medicion>
    ): Int {
        return pruebaDao.insertarConMediciones(prueba, mediciones)
    }

    // ACTUALIZACIÓN LOCAL

    suspend fun actualizar(
        prueba: Prueba,
        mediciones: List<Medicion>
    ) {
        pruebaDao.actualizarConMediciones(prueba, mediciones)
    }

    // ELIMINACIÓN LOCAL

    suspend fun eliminar(id: Int) {
        pruebaDao.eliminarPorId(id)
    }

    // ENVÍO AL BACKEND

    suspend fun sincronizarConServidor(id: Int): Result<PruebaDto> {
        return try {
            val pruebaLocal = pruebaDao
                .obtenerPorIdConMediciones(id)
                .first()
                ?: return Result.failure(
                    Exception("No se encontró la prueba local.")
                )

            val respuesta = apiService.crearPrueba(
                pruebaLocal.toDto()
            )

            if (respuesta.isSuccessful) {
                val resultado = respuesta.body()

                if (resultado != null) {
                    Result.success(resultado)
                } else {
                    Result.failure(
                        Exception("El servidor no devolvió información.")
                    )
                }
            } else {
                Result.failure(
                    Exception("Error del servidor: ${respuesta.code()}")
                )
            }

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}