package ca.fromgravelhill.gospel

import android.app.Application
import android.content.Context

/**
 * The Gospel from Gravel Hill.
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
class GospelApp : Application() {

    lateinit var services: AppServices
        private set

    override fun onCreate() {
        super.onCreate()
        services = AppServices(AndroidPlatform(this))
        services.start()
    }
}

val Context.gospelApp: GospelApp get() = applicationContext as GospelApp

val Context.services: AppServices get() = gospelApp.services
