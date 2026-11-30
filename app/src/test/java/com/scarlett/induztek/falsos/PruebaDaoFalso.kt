
package com.scarlett.induztek.falsos

import com.scarlett.induztek.Repository.data.PruebaDao
import com.scarlett.induztek.Repository.model.Medicion
import com.scarlett.induztek.Repository.model.Prueba
import com.scarlett.induztek.Repository.model.PruebaConMediciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

class PruebaDaoFalso : PruebaDao {

    val pruebas = MutableStateFlow<List<Prueba>>(emptyList())
    val mediciones = MutableStateFlow<List<Medicion>>(emptyList())

    private var siguientePrueba = 1
    private var siguienteMedicion = 1

    override suspend fun insertarPrueba(prueba: Prueba): Long {
        val id = siguientePrueba++
        pruebas.value = pruebas.value + prueba.copy(id = id)
        return id.toLong()
    }

    override suspend fun insertarMediciones(mediciones: List<Medicion>) {
        this.mediciones.value = this.mediciones.value +
                mediciones.map { it.copy(id = siguienteMedicion++) }
    }

    override suspend fun actualizarPrueba(prueba: Prueba) {
        pruebas.value = pruebas.value.map {
            if (it.id == prueba.id) prueba else it
        }
    }

    override suspend fun eliminarMedicionesDePrueba(pruebaId: Int) {
        mediciones.value = mediciones.value.filter {
            it.pruebaId != pruebaId
        }
    }

    // Igual que el CASCADE de Room: al borrar la prueba se borran
    // también sus mediciones.
    override suspend fun eliminarPorId(id: Int) {
        pruebas.value = pruebas.value.filter { it.id != id }
        mediciones.value = mediciones.value.filter { it.pruebaId != id }
    }

    override fun obtenerTodasConMediciones(): Flow<List<PruebaConMediciones>> {
        return combine(pruebas, mediciones) { lista, todas ->
            lista.sortedByDescending { it.fechaHora }
                .map { prueba -> conMediciones(prueba, todas) }
        }
    }

    override fun obtenerPorIdConMediciones(
        id: Int
    ): Flow<PruebaConMediciones?> {
        return combine(pruebas, mediciones) { lista, todas ->
            lista.find { it.id == id }?.let {
                conMediciones(it, todas)
            }
        }
    }

    override fun obtenerPorEquipoConMediciones(
        equipoId: Int
    ): Flow<List<PruebaConMediciones>> {
        return combine(pruebas, mediciones) { lista, todas ->
            lista.filter { it.equipoId == equipoId }
                .sortedByDescending { it.fechaHora }
                .map { prueba -> conMediciones(prueba, todas) }
        }
    }

    private fun conMediciones(
        prueba: Prueba,
        todas: List<Medicion>
    ): PruebaConMediciones {
        return PruebaConMediciones(
            prueba = prueba,
            mediciones = todas.filter { it.pruebaId == prueba.id }
        )
    }

}
