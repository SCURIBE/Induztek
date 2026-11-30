package com.scarlett.induztek.Repository.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "equipos")
data class Equipo(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val tipo: TipoEquipo,
    val codigo: String,
    // En el backend este campo se llama fotoUrl. La anotación es solo
    // para Gson (Retrofit); Room la ignora, así que no cambia la base.
    @SerializedName("fotoUrl")
    val fotoUri: String? = null
)
