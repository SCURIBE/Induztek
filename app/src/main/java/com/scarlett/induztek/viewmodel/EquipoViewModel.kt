package com.scarlett.induztek.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scarlett.induztek.Repository.Retrofit.ApiService
import com.scarlett.induztek.Repository.data.EquipoRepository
import com.scarlett.induztek.Repository.model.Equipo
import com.scarlett.induztek.Repository.model.TipoEquipo
import com.scarlett.induztek.util.AlmacenFotos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class EquipoViewModel(
    private val repository: EquipoRepository,
    // Cliente del backend (Retrofit). Es null en los tests que no lo
    // necesitan: así nunca se llama a la red. La app real lo recibe de
    // EquipoViewModelFactory.
    private val api: ApiService? = null,
    // Borrar la foto se recibe como parámetro para que los tests puedan
    // comprobar qué archivo se borra sin tocar archivos de verdad.
    private val borrarFoto: (String?) -> Unit = { AlmacenFotos.borrar(it) }
) : ViewModel() {

    private val _equipos = MutableStateFlow<List<Equipo>>(emptyList())
    val equipos: StateFlow<List<Equipo>> = _equipos.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Resultado de la última operación con el servidor, para mostrarlo
    // en pantalla. Es aparte de "error": que falle el servidor no impide
    // trabajar, porque Room ya guardó el cambio en el teléfono.
    private val _estadoServidor = MutableStateFlow<String?>(null)
    val estadoServidor: StateFlow<String?> = _estadoServidor.asStateFlow()

    private val _sincronizando = MutableStateFlow(false)
    val sincronizando: StateFlow<Boolean> = _sincronizando.asStateFlow()

    init {
        viewModelScope.launch {
            repository.obtenerTodos().collect { lista ->
                _equipos.value = lista
            }
        }
    }

    fun insertar(
        equipo: Equipo,
        alResultado: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val codigo = equipo.codigo.trim()

            // El tipo ya no se valida: es un enum elegido de una lista,
            // así que no puede venir vacío ni mal escrito.
            if (codigo.isBlank()) {
                _error.value = "Ingresa el código del equipo."
                alResultado(false)
                return@launch
            }

            if (repository.existeCodigo(codigo)) {
                _error.value = "Ya existe un equipo con ese código."
                alResultado(false)
                return@launch
            }

            val guardado = equipo.copy(codigo = codigo)
            repository.insertar(guardado)

            _error.value = null
            alResultado(true)

            // Primero se guarda en el teléfono; después se intenta
            // enviar al servidor.
            enviarAlServidor(guardado)
        }
    }

    fun actualizar(
        equipo: Equipo,
        alResultado: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val codigo = equipo.codigo.trim()

            if (codigo.isBlank()) {
                _error.value = "Ingresa el código del equipo."
                alResultado(false)
                return@launch
            }

            if (
                repository.existeCodigoEnOtroEquipo(
                    codigo = codigo,
                    id = equipo.id
                )
            ) {
                _error.value = "Ese código ya pertenece a otro equipo."
                alResultado(false)
                return@launch
            }

            val anterior = repository.buscarPorId(equipo.id)
            val editado = equipo.copy(codigo = codigo)

            repository.actualizar(editado)

            // La foto reemplazada se borra solo después de guardar: si el
            // update fallara, el equipo seguiría apuntando a ella.
            if (anterior != null && anterior.fotoUri != equipo.fotoUri) {
                borrarFoto(anterior.fotoUri)
            }

            _error.value = null
            alResultado(true)

            // En el servidor se busca por el código ANTERIOR, por si se
            // cambió el código al editar.
            actualizarEnServidor(anterior?.codigo ?: codigo, editado)
        }
    }

    fun eliminar(id: Int) {
        viewModelScope.launch {
            // Se lee antes de borrar, porque después ya no se sabe cuál
            // era su foto. La cascada de la base borra sus pruebas, pero
            // el archivo de la foto no está en la base: hay que borrarlo
            // aparte.
            val equipo = repository.buscarPorId(id)

            repository.eliminarPorId(id)
            borrarFoto(equipo?.fotoUri)

            if (equipo != null) {
                eliminarEnServidor(equipo.codigo)
            }
        }
    }

    // ---------------------------------------------------------------
    // Servidor (Spring Boot vía Retrofit)
    //
    // El id de un equipo en el servidor no es el mismo que su id en
    // Room, así que en el servidor se lo busca por el código, que es
    // único en los dos lados.
    // ---------------------------------------------------------------

    // Botón "Sincronizar con el servidor": envía los equipos que el
    // servidor no tiene (POST) y trae al teléfono los que solo están en
    // el servidor (GET).
    fun sincronizarConServidor() {
        val api = api ?: return

        viewModelScope.launch {
            _sincronizando.value = true

            try {
                val enServidor = obtenerDelServidor(api)
                if (enServidor == null) {
                    _estadoServidor.value = "El servidor respondió con un error."
                    return@launch
                }

                val codigosServidor = enServidor.map { it.codigo.lowercase() }.toSet()
                val locales = repository.obtenerLocales()

                // 1. Subir los que faltan en el servidor.
                var enviados = 0
                for (equipo in locales) {
                    if (equipo.codigo.lowercase() !in codigosServidor) {
                        if (api.crearEquipo(equipo).isSuccessful) enviados++
                    }
                }

                // 2. Bajar los que faltan en el teléfono.
                val codigosLocales = locales.map { it.codigo.lowercase() }.toSet()
                var recibidos = 0
                for (remoto in enServidor) {
                    if (remoto.codigo.lowercase() !in codigosLocales) {
                        // Gson deja el tipo en null si el servidor manda
                        // un texto que no es una constante de TipoEquipo
                        // (por ejemplo "Transformador" en vez de
                        // "TRANSFORMADOR"). Esos se saltan.
                        val tipo: TipoEquipo? = remoto.tipo
                        if (tipo == null) continue

                        repository.insertar(
                            // id = 0 para que Room asigne uno propio, y
                            // sin foto: la ruta del servidor apunta a un
                            // archivo de otro teléfono.
                            remoto.copy(id = 0, fotoUri = null)
                        )
                        recibidos++
                    }
                }

                _estadoServidor.value =
                    "Sincronizado: $enviados enviados y $recibidos recibidos."

            } catch (e: IOException) {
                _estadoServidor.value = sinConexion(e)
            } catch (e: RuntimeException) {
                // Por ejemplo, una respuesta que Gson no puede leer.
                _estadoServidor.value = "Error al leer la respuesta del servidor: ${e.message}"
            } finally {
                _sincronizando.value = false
            }
        }
    }

    // POST /api/equipos
    private suspend fun enviarAlServidor(equipo: Equipo) {
        val api = api ?: return

        try {
            val respuesta = api.crearEquipo(equipo)
            _estadoServidor.value = when (respuesta.code()) {
                201 -> "Equipo ${equipo.codigo} enviado al servidor."
                409 -> "El equipo ${equipo.codigo} ya estaba en el servidor."
                else -> "El servidor rechazó el equipo (${respuesta.code()})."
            }
        } catch (e: IOException) {
            _estadoServidor.value = sinConexion(e)
        }
    }

    // PUT /api/equipos/{id}. Si el servidor no lo tenía, lo crea.
    private suspend fun actualizarEnServidor(codigoAnterior: String, equipo: Equipo) {
        val api = api ?: return

        try {
            val remoto = buscarEnServidor(api, codigoAnterior)

            if (remoto == null) {
                enviarAlServidor(equipo)
                return
            }

            val respuesta = api.actualizarEquipo(remoto.id, equipo)
            _estadoServidor.value = if (respuesta.isSuccessful) {
                "Equipo ${equipo.codigo} actualizado en el servidor."
            } else {
                "El servidor no aceptó la edición (${respuesta.code()})."
            }
        } catch (e: IOException) {
            _estadoServidor.value = sinConexion(e)
        }
    }

    // DELETE /api/equipos/{id}
    private suspend fun eliminarEnServidor(codigo: String) {
        val api = api ?: return

        try {
            val remoto = buscarEnServidor(api, codigo) ?: return

            val respuesta = api.eliminarEquipo(remoto.id)
            _estadoServidor.value = if (respuesta.code() == 204) {
                "Equipo $codigo eliminado del servidor."
            } else {
                "El servidor no eliminó el equipo (${respuesta.code()})."
            }
        } catch (e: IOException) {
            _estadoServidor.value = sinConexion(e)
        }
    }

    // GET /api/equipos. Devuelve null si el servidor respondió con error.
    private suspend fun obtenerDelServidor(api: ApiService): List<Equipo>? {
        val respuesta = api.obtenerEquipos()
        return if (respuesta.isSuccessful) respuesta.body().orEmpty() else null
    }

    private suspend fun buscarEnServidor(api: ApiService, codigo: String): Equipo? {
        return obtenerDelServidor(api)
            ?.firstOrNull { it.codigo.equals(codigo, ignoreCase = true) }
    }

    // Incluye la causa real (tipo de excepción y mensaje) para poder
    // saber si el problema es la red, el permiso http o el servidor.
    private fun sinConexion(e: IOException): String {
        return "$SIN_CONEXION (${e.javaClass.simpleName}: ${e.message})"
    }

    fun limpiarError() {
        _error.value = null
    }

    companion object {
        const val SIN_CONEXION =
            "Guardado solo en el teléfono: no hay conexión con el servidor."
    }
}
