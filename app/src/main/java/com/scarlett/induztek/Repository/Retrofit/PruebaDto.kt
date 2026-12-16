package com.scarlett.induztek.Repository.Retrofit

data class PruebaDto(
    val id: Long? = null,
    val equipo: EquipoReferenciaDto,
    val fechaHora: String,
    val ubicacion: String,
    val medicion: Double,
    val tipoEnsayo: String?,
    val unidadMedida: String?,
    val cliente: String,
    val tecnicoResponsable: String,
    val observaciones: String,
    val mediciones: List<MedicionDto>
)

data class EquipoReferenciaDto(
    val id: Long
)

data class MedicionDto(
    val id: Long? = null,
    val nombre: String,
    val valor: Double,
    val minimoAceptable: Double? = null,
    val maximoAceptable: Double? = null
)
