package com.example.subq_code.network

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Единый пул соединений OkHttpClient на всё приложение.
 *
 * Все сетевые клиенты (LLM, инструменты, голос, GitHub, обновления) строятся через
 * [shared.newBuilder], поэтому переиспользуют один [ConnectionPool] и [Dispatcher].
 * Это экономит батарею и не плодит лишние потоки на телефоне.
 * Параллелизм сети ограничен: максимум 3 запроса на хост (Semaphore(3) в
 * SubagentRuntime — дополнительный логический предел на уровне корутин).
 */
object HttpConnectionPool {
    const val MAX_REQUESTS = 8
    const val MAX_REQUESTS_PER_HOST = 3

    private val dispatcher = Dispatcher().apply {
        maxRequests = MAX_REQUESTS
        maxRequestsPerHost = MAX_REQUESTS_PER_HOST
    }

    private val connectionPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

    val shared: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(dispatcher)
        .connectionPool(connectionPool)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}
