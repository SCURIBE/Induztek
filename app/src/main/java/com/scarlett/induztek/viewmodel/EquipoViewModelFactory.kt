
package com.scarlett.induztek.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.scarlett.induztek.Repository.Retrofit.BackendRetroFitClient
import com.scarlett.induztek.Repository.data.EquipoRepository

class EquipoViewModelFactory(
    private val repository: EquipoRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (modelClass.isAssignableFrom(EquipoViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EquipoViewModel(
                repository = repository,
                api = BackendRetroFitClient.instance
            ) as T
        }

        throw IllegalArgumentException("ViewModel desconocido")
    }
}
