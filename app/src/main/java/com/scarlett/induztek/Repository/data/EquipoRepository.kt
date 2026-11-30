package com.scarlett.induztek.Repository.data

import com.scarlett.induztek.Repository.model.Equipo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class EquipoRepository(
    private val equipoDao: EquipoDao
) {

    fun obtenerTodos(): Flow<List<Equipo>> {
        return equipoDao.obtenerTodos()
    }

    // La lista actual, leída una sola vez (para sincronizar).
    suspend fun obtenerLocales(): List<Equipo> {
        return equipoDao.obtenerTodos().first()
    }

    suspend fun insertar(equipo: Equipo) {
        equipoDao.insertar(equipo)
    }

    suspend fun actualizar(equipo: Equipo) {
        equipoDao.actualizar(equipo)
    }

    suspend fun existeCodigo(codigo: String): Boolean {
        return equipoDao.existeCodigo(codigo)
    }

    suspend fun existeCodigoEnOtroEquipo(
        codigo: String,
        id: Int
    ): Boolean {
        return equipoDao.existeCodigoEnOtroEquipo(codigo, id)
    }

    suspend fun eliminarPorId(id: Int) {
        equipoDao.eliminarPorId(id)
    }

    suspend fun buscarPorId(id: Int): Equipo? {
        return equipoDao.buscarPorId(id)
    }

    suspend fun rutasDeFotos(): List<String> {
        return equipoDao.rutasDeFotos()
    }
}
