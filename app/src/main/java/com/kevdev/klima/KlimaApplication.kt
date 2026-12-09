package com.kevdev.klima

import android.app.Application
import com.kevdev.klima.di.AppContainer

class KlimaApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
