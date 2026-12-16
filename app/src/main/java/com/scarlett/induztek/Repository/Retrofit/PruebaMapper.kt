package com.scarlett.induztek.Repository.Retrofit

import com.scarlett.induztek.Repository.model.PruebaConMediciones
import java.time.Instant

fun PruebaConMediciones.toDto(): PruebaDto {

    val primeraMedicion = mediciones.firstOrNull()
        ?: throw IllegalArgumentException(
            "La prueba debe tener al menos una medición."
        )

    return PruebaDto(
        id = null,
        equipo = EquipoReferenciaDto(
            id = prueba.equipoId.toLong()
        ),
        fechaHora = Instant.ofEpochMilli(
            prueba.fechaHora
        ).toString(),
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
