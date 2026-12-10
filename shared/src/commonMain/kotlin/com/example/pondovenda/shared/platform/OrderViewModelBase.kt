package com.example.pondovenda.shared.platform

import androidx.lifecycle.ViewModel

expect open class ApplicationEnvironment : CacheEnvironment

expect open class OrderViewModelBase(application: ApplicationEnvironment) : ViewModel
