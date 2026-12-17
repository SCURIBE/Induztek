package com.scarlett.induztek.Repository.data

import com.scarlett.induztek.Repository.Retrofit.ApiService
import com.scarlett.induztek.Repository.Retrofit.PruebaDto
import com.scarlett.induztek.Repository.Retrofit.fechaServidor
import com.scarlett.induztek.Repository.Retrofit.toDto
import com.scarlett.induztek.Repository.Retrofit.toLocal
import com.scarlett.induztek.Repository.model.Medicion
import com.scarlett.induztek.Repository.model.Prueba
import com.scarlett.induztek.Repository.model.PruebaConMediciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.IOException

class PruebaRepository(
    private val pruebaDao: PruebaDao,
    // Para hablar con el servidor hace falta el código de cada equipo
    // (su id de Room no sirve allá) y el cliente Retrofit. Los dos son
    // null en los tests que no usan el servidor: así nunca se llama a la
    // red. La app real los recibe de RepositoryProvider.
    private val equipoDao: EquipoDao? = null,
    private val apiService: ApiService? = null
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

    // ---------------------------------------------------------------
    // SERVIDOR (Spring Boot vía Retrofit)
    //
    // Los ids de Room y los del servidor no coinciden. Por eso:
    //  - el equipo se busca en el servidor por su CÓDIGO, y
    //  - la prueba se reconoce por su equipo + su fecha y hora, que no
    //    cambia al editar.
    // Cada función devuelve el mensaje para mostrar en pantalla, o null
    // si no hay servidor configurado (tests).
    // ---------------------------------------------------------------

    val usaServidor: Boolean
        get() = apiService != null && equipoDao != null

    // POST /api/pruebas
    suspend fun enviarAlServidor(id: Int): String? {
        val api = apiService ?: return null

        return conServidor {
            val local = pruebaDao.obtenerPorIdConMediciones(id).first()
                ?: return@conServidor "No se encontró la prueba en el teléfono."

            val equipoServidor = idEquipoEnServidor(api, local.prueba.equipoId)
                ?: return@conServidor EQUIPO_NO_SINCRONIZADO

            val respuesta = api.crearPrueba(local.toDto(equipoServidor))
            if (respuesta.code() == 201) {
                "Prueba enviada al servidor."
            } else {
                "El servidor rechazó la prueba (${respuesta.code()})."
            }
        }
    }

    // PUT /api/pruebas/{id}. "anterior" es la prueba antes de editarla:
    // con su equipo y fecha se la encuentra en el servidor. Si el servidor
    // no la tenía, la crea.
    suspend fun actualizarEnServidor(anterior: Prueba): String? {
        val api = apiService ?: return null

        return conServidor {
            val remota = buscarEnServidor(api, anterior)
                ?: return@conServidor enviarAlServidor(anterior.id)

            val local = pruebaDao.obtenerPorIdConMediciones(anterior.id).first()
                ?: return@conServidor "No se encontró la prueba en el teléfono."

            val equipoServidor = idEquipoEnServidor(api, local.prueba.equipoId)
                ?: return@conServidor EQUIPO_NO_SINCRONIZADO

            val respuesta = api.actualizarPrueba(remota.id!!, local.toDto(equipoServidor))
            if (respuesta.isSuccessful) {
                "Prueba actualizada en el servidor."
            } else {
                "El servidor no aceptó la edición (${respuesta.code()})."
            }
        }
    }

    // DELETE /api/pruebas/{id}. Recibe la prueba ya borrada de Room.
    suspend fun eliminarEnServidor(prueba: Prueba): String? {
        val api = apiService ?: return null

        return conServidor {
            val remota = buscarEnServidor(api, prueba)
                ?: return@conServidor "La prueba no estaba en el servidor."

            val respuesta = api.eliminarPrueba(remota.id!!)
            if (respuesta.code() == 204) {
                "Prueba eliminada del servidor."
            } else {
                "El servidor no eliminó la prueba (${respuesta.code()})."
            }
        }
    }

    // Botón "Sincronizar pruebas": envía las que el servidor no tiene
    // (POST) y trae al teléfono las que solo están en el servidor (GET).
    // Conviene sincronizar antes los equipos: una prueba solo se puede
    // enviar si su equipo ya existe en el servidor.
    suspend fun sincronizarTodas(): String? {
        val api = apiService ?: return null
        val equipoDao = equipoDao ?: return null

        return conServidor {
            val respuestaEquipos = api.obtenerEquipos()
            val respuestaPruebas = api.obtenerPruebas()
            if (!respuestaEquipos.isSuccessful || !respuestaPruebas.isSuccessful) {
                return@conServidor "El servidor respondió con un error."
            }

            val equiposServidor = respuestaEquipos.body().orEmpty()
            val pruebasServidor = respuestaPruebas.body().orEmpty()
            val equiposLocales = equipoDao.obtenerTodos().first()
            val locales = pruebaDao.obtenerTodasConMediciones().first()

            // Traducciones entre los dos lados, siempre por el código.
            val codigoPorIdLocal = equiposLocales.associate { it.id to it.codigo.lowercase() }
            val codigoPorIdServidor = equiposServidor.associate { it.id.toLong() to it.codigo.lowercase() }
            val idServidorPorCodigo = equiposServidor.associate { it.codigo.lowercase() to it.id.toLong() }
            val idLocalPorCodigo = equiposLocales.associate { it.codigo.lowercase() to it.id }

            // Clave común de una prueba: (código del equipo, fecha).
            val clavesServidor = pruebasServidor.mapNotNull { remota ->
                codigoPorIdServidor[remota.equipo.id]?.let { it to remota.fechaHora }
            }.toSet()
            val clavesLocales = locales.mapNotNull { local ->
                codigoPorIdLocal[local.prueba.equipoId]
                    ?.let { it to fechaServidor(local.prueba.fechaHora) }
            }.toSet()

            // 1. Subir las que faltan en el servidor.
            var enviadas = 0
            var sinEquipo = 0
            for (local in locales) {
                val codigo = codigoPorIdLocal[local.prueba.equipoId] ?: continue
                if ((codigo to fechaServidor(local.prueba.fechaHora)) in clavesServidor) continue

                val equipoServidor = idServidorPorCodigo[codigo]
                if (equipoServidor == null) {
                    sinEquipo++
                    continue
                }
                if (local.mediciones.isEmpty()) continue

                if (api.crearPrueba(local.toDto(equipoServidor)).isSuccessful) enviadas++
            }

            // 2. Bajar las que faltan en el teléfono.
            var recibidas = 0
            for (remota in pruebasServidor) {
                val codigo = codigoPorIdServidor[remota.equipo.id] ?: continue
                if ((codigo to remota.fechaHora) in clavesLocales) continue

                // Si el equipo no está en el teléfono se salta: primero
                // hay que sincronizar los equipos.
                val equipoLocal = idLocalPorCodigo[codigo] ?: continue
                val (prueba, mediciones) = remota.toLocal(equipoLocal) ?: continue

                pruebaDao.insertarConMediciones(prueba, mediciones)
                recibidas++
            }

            buildString {
                append("Sincronizado: $enviadas enviadas y $recibidas recibidas.")
                if (sinEquipo > 0) {
                    append(" $sinEquipo sin enviar porque su equipo no está en el servidor.")
                }
            }
        }
    }

    // Id en el servidor del equipo de la prueba, buscado por su código.
    // null si el equipo no está en el servidor.
    private suspend fun idEquipoEnServidor(api: ApiService, equipoIdLocal: Int): Long? {
        val codigo = equipoDao?.buscarPorId(equipoIdLocal)?.codigo ?: return null
        val respuesta = api.obtenerEquipos()
        if (!respuesta.isSuccessful) return null
        return respuesta.body().orEmpty()
            .firstOrNull { it.codigo.equals(codigo, ignoreCase = true) }
            ?.id?.toLong()
    }

    // La misma prueba en el servidor: mismo equipo y misma fecha.
    private suspend fun buscarEnServidor(api: ApiService, prueba: Prueba): PruebaDto? {
        val equipoServidor = idEquipoEnServidor(api, prueba.equipoId) ?: return null
        val fecha = fechaServidor(prueba.fechaHora)
        val respuesta = api.obtenerPruebas()
        if (!respuesta.isSuccessful) return null
        return respuesta.body().orEmpty().firstOrNull {
            it.equipo.id == equipoServidor && it.fechaHora == fecha
        }
    }

    // Convierte los fallos de red en un mensaje: la prueba igual quedó
    // guardada en el teléfono.
    private suspend fun conServidor(bloque: suspend () -> String?): String? {
        return try {
            bloque()
        } catch (e: IOException) {
            "$SIN_CONEXION (${e.javaClass.simpleName}: ${e.message})"
        } catch (e: RuntimeException) {
            // Por ejemplo, una respuesta que Gson no puede leer.
            "Error al leer la respuesta del servidor: ${e.message}"
        }
    }

    companion object {
        const val SIN_CONEXION =
            "Guardada solo en el teléfono: no hay conexión con el servidor."
        const val EQUIPO_NO_SINCRONIZADO =
            "Guardada solo en el teléfono: su equipo aún no está en el servidor. " +
                "Sincroniza los equipos y después las pruebas."
    }
}
