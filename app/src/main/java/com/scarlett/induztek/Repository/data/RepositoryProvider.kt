package com.scarlett.induztek.Repository.data

import android.content.Context
import com.scarlett.induztek.Repository.Retrofit.BackendRetroFitClient

object RepositoryProvider {

    fun obtenerPruebaRepository(context: Context): PruebaRepository {
        val baseDatos = DatabaseProvider.obtenerBaseDatos(context)
        return PruebaRepository(
            pruebaDao = baseDatos.pruebaDao(),
            equipoDao = baseDatos.equipoDao(),
            apiService = BackendRetroFitClient.instance
        )
    }

    fun obtenerEquipoRepository(context: Context): EquipoRepository {
        val baseDatos = DatabaseProvider.obtenerBaseDatos(context)
        return EquipoRepository(baseDatos.equipoDao())
    }

    fun obtenerUsuarioRepository(context: Context): UsuarioRepository {
        val baseDatos = DatabaseProvider.obtenerBaseDatos(context)
        return UsuarioRepository(baseDatos.usuarioDao())
    }
}
