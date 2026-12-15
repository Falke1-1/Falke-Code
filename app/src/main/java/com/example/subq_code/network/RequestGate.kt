package com.example.subq_code.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CircuitOpenException(val remainingMs: Long) :
    Exception("Circuit breaker открыт ещё ${remainingMs / 1000} с")

/**
 * Последовательный пропуск запросов: не чаще одного запроса в minIntervalMs
 * и автоматический circuit breaker после серии ошибок провайдера.
 */
class RequestGate(
    private val minIntervalMs: Long = 1600L,
    private val failureThreshold: Int = 3,
    private val openDurationMs: Long = 60_000L
) {
    private val mutex = Mutex()
    private var lastRequestAt = 0L
    private var consecutiveFailures = 0
    private var openUntil = 0L

    suspend fun acquire() {
        mutex.withLock {
            val now = System.currentTimeMillis()
            if (now < openUntil) throw CircuitOpenException(openUntil - now)
            val wait = minIntervalMs - (now - lastRequestAt)
            if (wait > 0) delay(wait)
            lastRequestAt = System.currentTimeMillis()
        }
    }

    @Synchronized
    fun onSuccess() {
        consecutiveFailures = 0
        openUntil = 0L
    }

    @Synchronized
    fun onFailure() {
        consecutiveFailures++
        if (consecutiveFailures >= failureThreshold) {
            openUntil = System.currentTimeMillis() + openDurationMs
        }
    }

    @Synchronized
    fun isOpen(): Boolean = System.currentTimeMillis() < openUntil

    @Synchronized
    fun openRemainingMs(): Long = (openUntil - System.currentTimeMillis()).coerceAtLeast(0L)
}
