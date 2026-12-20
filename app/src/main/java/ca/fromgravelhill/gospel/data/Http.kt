package ca.fromgravelhill.gospel.data

import ca.fromgravelhill.gospel.BuildConfig
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** One shared web client for the content list, PDFs and recordings. */
object Http {
    val userAgent = "GospelFromGravelHill-Android/${BuildConfig.VERSION_NAME}"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build())
            }
            .build()
    }
}
