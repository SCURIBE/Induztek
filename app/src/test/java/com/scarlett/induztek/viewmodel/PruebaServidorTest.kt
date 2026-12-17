package com.scarlett.induztek.viewmodel

import com.scarlett.induztek.Repository.Retrofit.EquipoReferenciaDto
import com.scarlett.induztek.Repository.Retrofit.MedicionDto
import com.scarlett.induztek.Repository.Retrofit.PruebaDto
import com.scarlett.induztek.Repository.Retrofit.fechaServidor
import com.scarlett.induztek.Repository.data.PruebaRepository
import com.scarlett.induztek.Repository.model.Equipo
import com.scarlett.induztek.Repository.model.TipoEnsayo
import com.scarlett.induztek.Repository.model.TipoEquipo
import com.scarlett.induztek.Repository.model.UnidadMedida
import com.scarlett.induztek.falsos.ApiServiceFalso
import com.scarlett.induztek.falsos.EquipoDaoFalso
import com.scarlett.induztek.falsos.PruebaDaoFalso
import com.scarlett.induztek.falsos.ReglaDespachadorPrincipal
import com.scarlett.induztek.falsos.medicion
import com.scarlett.induztek.falsos.pruebaCon
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// La parte de pruebas que habla con el backend (Retrofit), con un
// servidor falso en memoria. En el teléfono el equipo TR-001 tiene id 1;
// en el servidor, id 40.
class PruebaServidorTest {

    @get:Rule
    val regla = ReglaDespachadorPrincipal()

    private val equipoLocal = Equipo(id = 1, tipo = TipoEquipo.TRANSFORMADOR, codigo = "TR-001")
    private val equipoServidor = equipoLocal.copy(id = 40)

    private val pruebaDao = PruebaDaoFalso()

    private fun crear(api: ApiServiceFalso): PruebaViewModel {
        val repository = PruebaRepository(
            pruebaDao = pruebaDao,
            equipoDao = EquipoDaoFalso(listOf(equipoLocal)),
            apiService = api
        )
        return PruebaViewModel(repository)
    }

    private fun registrar(viewModel: PruebaViewModel): Boolean? {
        var resultado: Boolean? = null
        viewModel.registrar(
            equipoId = 1,
            ubicacion = "Planta A",
            tipoEnsayo = TipoEnsayo.RESISTENCIA_AISLAMIENTO,
            unidadMedida = UnidadMedida.MEGAOHM,
            mediciones = listOf(
                MedicionIngresada("Fase A", "1200", minimoTexto = "1000"),
                MedicionIngresada("Fase B", "950", minimoTexto = "1000")
            )
        ) { resultado = it }
        return resultado
    }

    // Prueba que ya está en el teléfono y en el servidor (id 70).
    private val enTelefono = pruebaCon(1, 1_000L, medicion("Fase A", 1200.0))
    private val enServidor = PruebaDto(
        id = 70,
        equipo = EquipoReferenciaDto(id = 40),
        fechaHora = fechaServidor(1_000L),
        ubicacion = "Planta A",
        medicion = 1200.0,
        tipoEnsayo = "RESISTENCIA_AISLAMIENTO",
        unidadMedida = "MEGAOHM",
        cliente = "",
        tecnicoResponsable = "",
        observaciones = "",
        mediciones = listOf(MedicionDto(nombre = "Fase A", valor = 1200.0))
    )

    private suspend fun guardarEnTelefono() {
        pruebaDao.insertarConMediciones(enTelefono.prueba, enTelefono.mediciones)
    }

    @Test
    fun `al registrar envia la prueba con el id del equipo en el servidor`() = runTest {
        val api = ApiServiceFalso(listOf(equipoServidor))
        val viewModel = crear(api)

        registrar(viewModel)

        assertEquals(1, api.pruebas.size)
        assertEquals(40L, api.pruebas[0].equipo.id)
        assertEquals("MEGAOHM", api.pruebas[0].unidadMedida)
        assertEquals(2, api.pruebas[0].mediciones!!.size)
        assertEquals("Prueba enviada al servidor.", viewModel.estadoServidor.value)
    }

    @Test
    fun `si el equipo no esta en el servidor la prueba queda en el telefono`() = runTest {
        val api = ApiServiceFalso()
        val viewModel = crear(api)

        assertEquals(true, registrar(viewModel))
        assertEquals(1, pruebaDao.pruebas.value.size)
        assertTrue(api.pruebas.isEmpty())
        assertEquals(PruebaRepository.EQUIPO_NO_SINCRONIZADO, viewModel.estadoServidor.value)
    }

    @Test
    fun `sin conexion guarda igual en el telefono`() = runTest {
        val viewModel = crear(ApiServiceFalso(sinConexion = true))

        assertEquals(true, registrar(viewModel))
        assertEquals(1, pruebaDao.pruebas.value.size)
        assertTrue(viewModel.estadoServidor.value!!.startsWith(PruebaRepository.SIN_CONEXION))
    }

    @Test
    fun `al editar actualiza la prueba del servidor usando su id del servidor`() = runTest {
        guardarEnTelefono()
        val api = ApiServiceFalso(listOf(equipoServidor), pruebasIniciales = listOf(enServidor))
        val viewModel = crear(api)

        viewModel.editar(
            prueba = pruebaDao.pruebas.value.single(),
            equipoId = 1,
            ubicacion = "Planta B",
            tipoEnsayo = TipoEnsayo.RESISTENCIA_AISLAMIENTO,
            unidadMedida = UnidadMedida.MEGAOHM,
            mediciones = listOf(MedicionIngresada("Fase C", "1500"))
        ) {}

        assertTrue("PUT prueba 70" in api.llamadas)
        assertEquals("Planta B", api.pruebas.single().ubicacion)
        assertEquals("Fase C", api.pruebas.single().mediciones!!.single().nombre)
        assertEquals("Prueba actualizada en el servidor.", viewModel.estadoServidor.value)
    }

    @Test
    fun `al eliminar la borra tambien del servidor`() = runTest {
        guardarEnTelefono()
        val api = ApiServiceFalso(listOf(equipoServidor), pruebasIniciales = listOf(enServidor))
        val viewModel = crear(api)

        viewModel.eliminar(pruebaDao.pruebas.value.single().id)

        assertTrue(pruebaDao.pruebas.value.isEmpty())
        assertTrue(api.pruebas.isEmpty())
        assertEquals("Prueba eliminada del servidor.", viewModel.estadoServidor.value)
    }

    @Test
    fun `sincronizar envia las que faltan y trae las del servidor`() = runTest {
        // En el teléfono: la de 1000 ms. En el servidor: otra, de 2000 ms.
        guardarEnTelefono()
        val soloEnServidor = enServidor.copy(
            id = 71,
            fechaHora = fechaServidor(2_000L),
            ubicacion = "Planta C"
        )
        val api = ApiServiceFalso(listOf(equipoServidor), pruebasIniciales = listOf(soloEnServidor))
        val viewModel = crear(api)

        viewModel.sincronizarConServidor()

        assertEquals(
            setOf(fechaServidor(1_000L), fechaServidor(2_000L)),
            api.pruebas.map { it.fechaHora }.toSet()
        )
        assertEquals(setOf(1_000L, 2_000L), pruebaDao.pruebas.value.map { it.fechaHora }.toSet())
        // La recibida queda ligada al equipo local (id 1), no al 40.
        assertEquals(1, pruebaDao.pruebas.value.first { it.fechaHora == 2_000L }.equipoId)
        assertEquals("Sincronizado: 1 enviadas y 1 recibidas.", viewModel.estadoServidor.value)
    }
}
