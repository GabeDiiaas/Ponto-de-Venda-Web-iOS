package com.example.pondovenda.shared.platform

import androidx.lifecycle.ViewModel

actual open class ApplicationEnvironment : CacheEnvironment()

actual open class OrderViewModelBase actual constructor(application: ApplicationEnvironment) : ViewModel()
