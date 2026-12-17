package com.scarlett.induztek.falsos

import com.scarlett.induztek.Repository.Retrofit.ApiService
import com.scarlett.induztek.Repository.Retrofit.PruebaDto
import com.scarlett.induztek.Repository.model.Equipo
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException

// Backend en memoria: responde con los mismos códigos que el Spring Boot
// real (201, 204, 404, 409). Con sinConexion = true, cada llamada lanza
// IOException, como cuando el servidor está apagado.
class ApiServiceFalso(
    iniciales: List<Equipo> = emptyList(),
    var sinConexion: Boolean = false,
    pruebasIniciales: List<PruebaDto> = emptyList()
) : ApiService {

    val equipos = iniciales.toMutableList()
    private var siguienteId = (iniciales.maxOfOrNull { it.id } ?: 0) + 1

    val pruebas = pruebasIniciales.toMutableList()
    private var siguientePrueba = (pruebasIniciales.maxOfOrNull { it.id ?: 0L } ?: 0L) + 1

    // Para revisar en los tests qué llamadas se hicieron.
    val llamadas = mutableListOf<String>()

    private fun revisarConexion() {
        if (sinConexion) throw IOException("Servidor apagado")
    }

    private fun <T> error(codigo: Int): Response<T> =
        Response.error(codigo, ResponseBody.create(null, "{\"error\":\"falso\"}"))

    override suspend fun obtenerEquipos(): Response<List<Equipo>> {
        revisarConexion()
        llamadas += "GET"
        return Response.success(equipos.toList())
    }

    override suspend fun obtenerEquipo(id: Int): Response<Equipo> {
        revisarConexion()
        llamadas += "GET $id"
        val equipo = equipos.find { it.id == id } ?: return error(404)
        return Response.success(equipo)
    }

    override suspend fun crearEquipo(equipo: Equipo): Response<Equipo> {
        revisarConexion()
        llamadas += "POST ${equipo.codigo}"
        if (equipos.any { it.codigo.equals(equipo.codigo, ignoreCase = true) }) {
            return error(409)
        }
        val creado = equipo.copy(id = siguienteId++)
        equipos += creado
        return Response.success(201, creado)
    }

    override suspend fun actualizarEquipo(id: Int, equipo: Equipo): Response<Equipo> {
        revisarConexion()
        llamadas += "PUT $id"
        val indice = equipos.indexOfFirst { it.id == id }
        if (indice < 0) return error(404)
        val editado = equipo.copy(id = id)
        equipos[indice] = editado
        return Response.success(editado)
    }

    override suspend fun eliminarEquipo(id: Int): Response<Unit> {
        revisarConexion()
        llamadas += "DELETE $id"
        if (equipos.none { it.id == id }) return error(404)
        equipos.removeAll { it.id == id }
        return Response.success(204, Unit)
    }

    // ---------------- Pruebas ----------------
    // Igual que el backend: 404 si el equipo de la prueba no existe.

    override suspend fun obtenerPruebas(): Response<List<PruebaDto>> {
        revisarConexion()
        llamadas += "GET pruebas"
        return Response.success(pruebas.toList())
    }

    override suspend fun obtenerPrueba(id: Long): Response<PruebaDto> {
        revisarConexion()
        llamadas += "GET prueba $id"
        val prueba = pruebas.find { it.id == id } ?: return error(404)
        return Response.success(prueba)
    }

    override suspend fun crearPrueba(prueba: PruebaDto): Response<PruebaDto> {
        revisarConexion()
        llamadas += "POST prueba"
        if (equipos.none { it.id.toLong() == prueba.equipo.id }) return error(404)
        val creada = prueba.copy(id = siguientePrueba++)
        pruebas += creada
        return Response.success(201, creada)
    }

    override suspend fun actualizarPrueba(id: Long, prueba: PruebaDto): Response<PruebaDto> {
        revisarConexion()
        llamadas += "PUT prueba $id"
        val indice = pruebas.indexOfFirst { it.id == id }
        if (indice < 0 || equipos.none { it.id.toLong() == prueba.equipo.id }) return error(404)
        val editada = prueba.copy(id = id)
        pruebas[indice] = editada
        return Response.success(editada)
    }

    override suspend fun eliminarPrueba(id: Long): Response<Unit> {
        revisarConexion()
        llamadas += "DELETE prueba $id"
        if (pruebas.none { it.id == id }) return error(404)
        pruebas.removeAll { it.id == id }
        return Response.success(204, Unit)
    }
}
