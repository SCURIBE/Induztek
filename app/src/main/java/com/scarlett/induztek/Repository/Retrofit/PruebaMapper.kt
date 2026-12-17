package com.scarlett.induztek.Repository.Retrofit

import com.scarlett.induztek.Repository.model.Medicion
import com.scarlett.induztek.Repository.model.Prueba
import com.scarlett.induztek.Repository.model.PruebaConMediciones
import com.scarlett.induztek.Repository.model.TipoEnsayo
import com.scarlett.induztek.Repository.model.UnidadMedida
import java.time.Instant

// Fecha de la prueba tal como viaja al backend: ISO-8601 en UTC.
// Siempre da el mismo texto para los mismos milisegundos, así que
// también sirve para reconocer la prueba en el servidor.
fun fechaServidor(fechaHora: Long): String = Instant.ofEpochMilli(fechaHora).toString()

// Room -> servidor. equipoIdServidor es el id del equipo EN EL SERVIDOR,
// que no es el mismo que su id en Room: se busca por código antes de
// llamar a esta función (ver PruebaRepository).
fun PruebaConMediciones.toDto(equipoIdServidor: Long): PruebaDto {

    val primeraMedicion = mediciones.firstOrNull()
        ?: throw IllegalArgumentException(
            "La prueba debe tener al menos una medición."
        )

    return PruebaDto(
        id = null,
        equipo = EquipoReferenciaDto(
            id = equipoIdServidor
        ),
        fechaHora = fechaServidor(prueba.fechaHora),
        ubicacion = prueba.ubicacion,
        medicion = primeraMedicion.valor,
        tipoEnsayo = prueba.tipoEnsayo.name,
        unidadMedida = prueba.unidadMedida.name,
        cliente = prueba.cliente,
        tecnicoResponsable = prueba.tecnicoResponsable,
        observaciones = prueba.observaciones,
        mediciones = mediciones.map { medicion ->
            MedicionDto(
                id = null,
                nombre = medicion.nombre,
                valor = medicion.valor,
                minimoAceptable = medicion.minimoAceptable,
                maximoAceptable = medicion.maximoAceptable
            )
        }
    )
}

// Servidor -> Room. Devuelve null si el ensayo, la unidad o la fecha no
// se pueden leer (por ejemplo, una prueba escrita a mano en Postman):
// esa prueba se salta.
fun PruebaDto.toLocal(equipoIdLocal: Int): Pair<Prueba, List<Medicion>>? {
    val ensayo = TipoEnsayo.entries.find { it.name == tipoEnsayo } ?: return null
    val unidad = UnidadMedida.entries.find { it.name == unidadMedida } ?: return null
    val milisegundos = runCatching { Instant.parse(fechaHora).toEpochMilli() }
        .getOrNull() ?: return null

    val prueba = Prueba(
        // id = 0 para que Room asigne uno propio.
        equipoId = equipoIdLocal,
        fechaHora = milisegundos,
        ubicacion = ubicacion,
        tipoEnsayo = ensayo,
        unidadMedida = unidad,
        cliente = cliente.orEmpty(),
        tecnicoResponsable = tecnicoResponsable.orEmpty(),
        observaciones = observaciones.orEmpty()
    )

    val medicionesLocales = mediciones.orEmpty().map {
        // pruebaId lo completa PruebaDao.insertarConMediciones.
        Medicion(
            pruebaId = 0,
            nombre = it.nombre,
            valor = it.valor,
            minimoAceptable = it.minimoAceptable,
            maximoAceptable = it.maximoAceptable
        )
    }

    return prueba to medicionesLocales
}
