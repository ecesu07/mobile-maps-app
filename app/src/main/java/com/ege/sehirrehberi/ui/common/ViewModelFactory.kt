package com.ege.sehirrehberi.ui.common

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.ege.sehirrehberi.SehirRehberiApp

/**
 * ViewModel'ler parametre (repository) aldığı için Android'in onları nasıl oluşturacağını
 * bilmesi gerekir. Her ViewModel'in companion object'indeki Factory, bu yardımcıyla
 * Application sınıfına erişip gerekli repository'leri alır.
 */
val CreationExtras.app: SehirRehberiApp
    get() = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SehirRehberiApp
