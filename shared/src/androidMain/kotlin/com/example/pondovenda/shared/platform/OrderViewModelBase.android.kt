package com.example.pondovenda.shared.platform

import android.app.Application
import androidx.lifecycle.AndroidViewModel

actual typealias ApplicationEnvironment = Application

actual open class OrderViewModelBase actual constructor(application: ApplicationEnvironment) :
    AndroidViewModel(application)
