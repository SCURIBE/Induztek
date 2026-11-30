package com.scarlett.induztek.viewmodel

import com.scarlett.induztek.Repository.data.EquipoRepository
import com.scarlett.induztek.Repository.model.Equipo
import com.scarlett.induztek.Repository.model.TipoEquipo
import com.scarlett.induztek.falsos.ApiServiceFalso
import com.scarlett.induztek.falsos.EquipoDaoFalso
import com.scarlett.induztek.falsos.ReglaDespachadorPrincipal
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// La parte de EquipoViewModel que habla con el backend (Retrofit), con un
// servidor falso en memoria.
class EquipoServidorTest {

    @get:Rule
    val regla = ReglaDespachadorPrincipal()

    private val local = Equipo(id = 1, tipo = TipoEquipo.TRANSFORMADOR, codigo = "TR-001")

    private fun crear(dao: EquipoDaoFalso, api: ApiServiceFalso): EquipoViewModel {
        return EquipoViewModel(EquipoRepository(dao), api) {}
    }

    @Test
    fun `al crear un equipo lo envia al servidor`() = runTest {
        val api = ApiServiceFalso()
        val viewModel = crear(EquipoDaoFalso(), api)

        viewModel.insertar(Equipo(tipo = TipoEquipo.CABLE, codigo = "CB-001")) {}

        assertEquals(listOf("CB-001"), api.equipos.map { it.codigo })
        assertEquals("Equipo CB-001 enviado al servidor.", viewModel.estadoServidor.value)
    }

    @Test
    fun `sin conexion guarda igual en el telefono`() = runTest {
        val dao = EquipoDaoFalso()
        val viewModel = crear(dao, ApiServiceFalso(sinConexion = true))
        var resultado: Boolean? = null

        viewModel.insertar(Equipo(tipo = TipoEquipo.CABLE, codigo = "CB-001")) {
            resultado = it
        }

        assertEquals(true, resultado)
        assertEquals(1, dao.equipos.value.size)
        assertTrue(viewModel.estadoServidor.value!!.startsWith(EquipoViewModel.SIN_CONEXION))
    }

    @Test
    fun `al editar actualiza en el servidor usando el id del servidor`() = runTest {
        // En el servidor el mismo equipo tiene otro id (40).
        val api = ApiServiceFalso(listOf(local.copy(id = 40)))
        val viewModel = crear(EquipoDaoFalso(listOf(local)), api)

        viewModel.actualizar(local.copy(codigo = "TR-001B")) {}

        assertTrue("PUT 40" in api.llamadas)
        assertEquals("TR-001B", api.equipos.single().codigo)
    }

    @Test
    fun `al eliminar lo borra tambien del servidor`() = runTest {
        val api = ApiServiceFalso(listOf(local.copy(id = 40)))
        val viewModel = crear(EquipoDaoFalso(listOf(local)), api)

        viewModel.eliminar(local.id)

        assertTrue("DELETE 40" in api.llamadas)
        assertTrue(api.equipos.isEmpty())
    }

    @Test
    fun `sincronizar envia los que faltan y trae los del servidor`() = runTest {
        val soloEnServidor = Equipo(id = 7, tipo = TipoEquipo.CELDA, codigo = "CE-007", fotoUri = "/otro/telefono.jpg")
        val api = ApiServiceFalso(listOf(soloEnServidor))
        val dao = EquipoDaoFalso(listOf(local))
        val viewModel = crear(dao, api)

        viewModel.sincronizarConServidor()

        assertEquals(setOf("TR-001", "CE-007"), api.equipos.map { it.codigo }.toSet())
        val traido = dao.equipos.value.single { it.codigo == "CE-007" }
        assertEquals(null, traido.fotoUri)
        assertEquals("Sincronizado: 1 enviados y 1 recibidos.", viewModel.estadoServidor.value)
        assertEquals(false, viewModel.sincronizando.value)
    }

    @Test
    fun `sincronizar sin conexion avisa y no cambia nada`() = runTest {
        val dao = EquipoDaoFalso(listOf(local))
        val viewModel = crear(dao, ApiServiceFalso(sinConexion = true))

        viewModel.sincronizarConServidor()

        assertTrue(viewModel.estadoServidor.value!!.startsWith(EquipoViewModel.SIN_CONEXION))
        assertEquals(1, dao.equipos.value.size)
        assertEquals(false, viewModel.sincronizando.value)
    }
}
