package com.scarlett.induztek.Repository.Retrofit

data class PruebaDto(
    val id: Long? = null,
    val equipo: EquipoReferenciaDto,
    val fechaHora: String,
    val ubicacion: String,
    val medicion: Double?,
    val tipoEnsayo: String?,
    val unidadMedida: String?,
    // Nullables porque Gson puede dejarlos en null si el servidor no los
    // envía (por ejemplo, pruebas creadas con la versión anterior).
    val cliente: String?,
    val tecnicoResponsable: String?,
    val observaciones: String?,
    val mediciones: List<MedicionDto>?
)

// En el envío basta el id; el servidor responde con el equipo completo,
// del que la app solo lee id y código.
data class EquipoReferenciaDto(
    val id: Long,
    val codigo: String? = null
)

data class MedicionDto(
    val id: Long? = null,
    val nombre: String,
    val valor: Double,
    val minimoAceptable: Double? = null,
    val maximoAceptable: Double? = null
)
