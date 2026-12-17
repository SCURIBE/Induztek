package com.scarlett.induztek.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scarlett.induztek.Repository.data.PruebaRepository
import com.scarlett.induztek.Repository.model.Prueba
import com.scarlett.induztek.Repository.model.PruebaConMediciones
import com.scarlett.induztek.Repository.model.TipoEnsayo
import com.scarlett.induztek.Repository.model.UnidadMedida
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PruebaViewModel(
    private val repository: PruebaRepository,
    // Dónde corren los envíos al servidor después de guardar. La pantalla
    // de nueva prueba se cierra apenas se guarda y su viewModelScope se
    // cancela, lo que cortaría el envío a medias; por eso la app pasa un
    // alcance que dura lo que dura la app (ver PruebaViewModelFactory).
    // En los tests queda null y se usa viewModelScope.
    private val alcanceServidor: CoroutineScope? = null
) : ViewModel() {

    private val _pruebas =
        MutableStateFlow<List<PruebaConMediciones>>(emptyList())

    val pruebas: StateFlow<List<PruebaConMediciones>> =
        _pruebas.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _guardado = MutableStateFlow(false)
    val guardado: StateFlow<Boolean> = _guardado.asStateFlow()

    // Resultado de la última operación con el servidor. Igual que en
    // EquipoViewModel, va aparte de "error": si el servidor falla, la
    // prueba igual quedó guardada en el teléfono.
    private val _estadoServidor = MutableStateFlow<String?>(null)
    val estadoServidor: StateFlow<String?> = _estadoServidor.asStateFlow()

    private val _sincronizando = MutableStateFlow(false)
    val sincronizando: StateFlow<Boolean> = _sincronizando.asStateFlow()

    init {
        viewModelScope.launch {
            repository.obtenerTodas().collect { lista ->
                _pruebas.value = lista
            }
        }
    }

    // REGISTRAR PRUEBA
    fun registrar(
        equipoId: Int?,
        ubicacion: String,
        tipoEnsayo: TipoEnsayo?,
        unidadMedida: UnidadMedida?,
        mediciones: List<MedicionIngresada>,
        cliente: String = "",
        tecnicoResponsable: String = "",
        observaciones: String = "",
        alResultado: (Boolean) -> Unit
    ) {
        viewModelScope.launch {

            val errorValidacion =
                PruebaValidacion.validarEquipo(equipoId)
                    ?: PruebaValidacion.validarUbicacion(ubicacion)
                    ?: PruebaValidacion.validarTipoEnsayo(tipoEnsayo)
                    ?: PruebaValidacion.validarUnidad(tipoEnsayo, unidadMedida)
                    ?: PruebaValidacion.validarMediciones(mediciones)

            if (errorValidacion != null) {
                _error.value = errorValidacion
                _guardado.value = false
                alResultado(false)
                return@launch
            }

            if (equipoId == null || tipoEnsayo == null || unidadMedida == null) {
                _error.value = "Revisa los datos de la prueba."
                _guardado.value = false
                alResultado(false)
                return@launch
            }

            try {
                // 1. Guardar primero en Room.
                val pruebaId = repository.registrar(
                    prueba = Prueba(
                        equipoId = equipoId,
                        fechaHora = System.currentTimeMillis(),
                        ubicacion = ubicacion.trim(),
                        tipoEnsayo = tipoEnsayo,
                        unidadMedida = unidadMedida,
                        cliente = cliente.trim(),
                        tecnicoResponsable = tecnicoResponsable.trim(),
                        observaciones = observaciones.trim()
                    ),
                    mediciones = PruebaValidacion.aMediciones(mediciones)
                )

                _error.value = null
                _guardado.value = true
                alResultado(true)

                // 2. Después, enviarla al backend. No se espera la
                // respuesta para cerrar la pantalla: sin red, el envío
                // tardaría varios segundos en fallar.
                alServidor { repository.enviarAlServidor(pruebaId) }

            } catch (e: Exception) {
                _error.value = "No se pudo guardar la prueba."
                _guardado.value = false
                alResultado(false)
            }
        }
    }

    // EDITAR PRUEBA
    fun editar(
        prueba: Prueba,
        equipoId: Int?,
        ubicacion: String,
        tipoEnsayo: TipoEnsayo?,
        unidadMedida: UnidadMedida?,
        mediciones: List<MedicionIngresada>,
        cliente: String = "",
        tecnicoResponsable: String = "",
        observaciones: String = "",
        alResultado: (Boolean) -> Unit
    ) {
        viewModelScope.launch {

            val errorValidacion =
                PruebaValidacion.validarEquipo(equipoId)
                    ?: PruebaValidacion.validarUbicacion(ubicacion)
                    ?: PruebaValidacion.validarTipoEnsayo(tipoEnsayo)
                    ?: PruebaValidacion.validarUnidad(tipoEnsayo, unidadMedida)
                    ?: PruebaValidacion.validarMediciones(mediciones)

            if (errorValidacion != null) {
                _error.value = errorValidacion
                _guardado.value = false
                alResultado(false)
                return@launch
            }

            if (equipoId == null || tipoEnsayo == null || unidadMedida == null) {
                _error.value = "Revisa los datos de la prueba."
                _guardado.value = false
                alResultado(false)
                return@launch
            }

            try {
                repository.actualizar(
                    prueba = prueba.copy(
                        equipoId = equipoId,
                        ubicacion = ubicacion.trim(),
                        tipoEnsayo = tipoEnsayo,
                        unidadMedida = unidadMedida,
                        cliente = cliente.trim(),
                        tecnicoResponsable = tecnicoResponsable.trim(),
                        observaciones = observaciones.trim()
                    ),
                    mediciones = PruebaValidacion.aMediciones(mediciones)
                )

                _error.value = null
                _guardado.value = true
                alResultado(true)

                // En el servidor se la busca con los datos ANTERIORES (su
                // equipo y su fecha), por si se cambió el equipo al editar.
                alServidor { repository.actualizarEnServidor(prueba) }

            } catch (e: Exception) {
                _error.value = "No se pudo actualizar la prueba."
                _guardado.value = false
                alResultado(false)
            }
        }
    }

    // ELIMINAR PRUEBA
    fun eliminar(
        pruebaId: Int,
        alResultado: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                // Se lee antes de borrar: después ya no se sabe a qué
                // equipo y fecha correspondía, que es como se la encuentra
                // en el servidor.
                val anterior = repository.obtenerPorId(pruebaId).first()

                repository.eliminar(pruebaId)
                _error.value = null
                alResultado(true)

                if (anterior != null) {
                    alServidor { repository.eliminarEnServidor(anterior.prueba) }
                }

            } catch (e: Exception) {
                _error.value = "No se pudo eliminar la prueba."
                alResultado(false)
            }
        }
    }

    // SERVIDOR

    // Botón "Sincronizar pruebas con el servidor" del historial.
    fun sincronizarConServidor() {
        if (!repository.usaServidor) return

        viewModelScope.launch {
            _sincronizando.value = true
            try {
                _estadoServidor.value = repository.sincronizarTodas()
            } finally {
                _sincronizando.value = false
            }
        }
    }

    private fun alServidor(envio: suspend () -> String?) {
        if (!repository.usaServidor) return
        (alcanceServidor ?: viewModelScope).launch {
            _estadoServidor.value = envio()
        }
    }

    // LIMPIAR MENSAJES
    fun limpiarError() {
        _error.value = null
    }

    fun limpiarGuardado() {
        _guardado.value = false
    }
}
