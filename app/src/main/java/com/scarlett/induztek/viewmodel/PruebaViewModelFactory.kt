package com.scarlett.induztek.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.scarlett.induztek.Repository.data.PruebaRepository
import kotlinx.coroutines.MainScope

class PruebaViewModelFactory(
    private val repository: PruebaRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (modelClass.isAssignableFrom(PruebaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PruebaViewModel(
                repository = repository,
                alcanceServidor = alcanceServidor
            ) as T
        }

        throw IllegalArgumentException("ViewModel desconocido")
    }

    companion object {
        // Vive mientras viva la app, así un envío al servidor termina
        // aunque la pantalla que lo pidió ya se haya cerrado.
        private val alcanceServidor = MainScope()
    }
}
