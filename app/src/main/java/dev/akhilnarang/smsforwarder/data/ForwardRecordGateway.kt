package dev.akhilnarang.smsforwarder.data

interface ForwardRecordGateway {
    suspend fun markSendingIfEligible(
        id: Long,
        attemptedAtEpochMs: Long,
        staleSendingBeforeEpochMs: Long,
    ): Boolean
    suspend fun getById(id: Long): ForwardRecordEntity?
    suspend fun markSent(id: Long, sentAtEpochMs: Long, responseDetails: String?)
    suspend fun markFailed(id: Long, attemptedAtEpochMs: Long, error: String)
    suspend fun markRetrying(id: Long, attemptedAtEpochMs: Long, error: String)
    suspend fun countByStatus(status: dev.akhilnarang.smsforwarder.data.DeliveryStatus): Int
    suspend fun getRecoverableRecordIds(staleSendingBeforeEpochMs: Long): List<Long>
}
