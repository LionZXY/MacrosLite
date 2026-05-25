package uk.kulikov.macroslite

import android.app.Application

class MacrosApplication : Application() {
    lateinit var container: AppContainer
    override fun onCreate() {
        super.onCreate()
        container = AndroidAppContainer(this)
    }
}
