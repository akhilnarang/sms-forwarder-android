package dev.akhilnarang.smsforwarder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardRecordDao {
    @Insert
    suspend fun insert(entity: ForwardRecordEntity): Long

    @Query("SELECT * FROM forward_records ORDER BY receivedAtEpochMs DESC")
    fun observeAll(): Flow<List<ForwardRecordEntity>>

    @Query("SELECT * FROM forward_records WHERE id = :id")
    suspend fun getById(id: Long): ForwardRecordEntity?

    @Query(
        """
        UPDATE forward_records
        SET status = 'PENDING',
            lastError = NULL
        WHERE id = :id
          AND (
            status IN ('PENDING', 'RETRYING', 'FAILED')
            OR (
                status = 'SENDING'
                AND (
                    lastAttemptedAtEpochMs IS NULL
                    OR lastAttemptedAtEpochMs < :staleSendingBeforeEpochMs
                )
            )
          )
        """,
    )
    suspend fun markPendingIfEligible(id: Long, staleSendingBeforeEpochMs: Long): Int

    @Query(
        """
        UPDATE forward_records
        SET status = :status,
            attemptCount = attemptCount + 1,
            lastAttemptedAtEpochMs = :attemptedAtEpochMs,
            lastError = NULL
        WHERE id = :id
          AND (
            status IN ('PENDING', 'FAILED', 'RETRYING')
            OR (
                status = 'SENDING'
                AND (
                    lastAttemptedAtEpochMs IS NULL
                    OR lastAttemptedAtEpochMs < :staleSendingBeforeEpochMs
                )
            )
          )
        """,
    )
    suspend fun markSendingIfEligible(
        id: Long,
        staleSendingBeforeEpochMs: Long,
        status: DeliveryStatus = DeliveryStatus.SENDING,
        attemptedAtEpochMs: Long,
    ): Int

    // The attempt time shows which run owns the row. A late run must not change the
    // result of the run that took the row over.
    @Query(
        """
        UPDATE forward_records
        SET status = :status,
            lastError = :error
        WHERE id = :id
          AND status = 'SENDING'
          AND lastAttemptedAtEpochMs = :attemptedAtEpochMs
        """,
    )
    suspend fun updateStatusWithError(
        id: Long,
        attemptedAtEpochMs: Long,
        error: String,
        status: DeliveryStatus,
    )

    @Query(
        """
        UPDATE forward_records
        SET status = :status,
            lastError = :responseDetails,
            sentAtEpochMs = :sentAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun markSent(
        id: Long,
        sentAtEpochMs: Long,
        responseDetails: String?,
        status: DeliveryStatus = DeliveryStatus.SENT,
    )

    @Query("DELETE FROM forward_records")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM forward_records WHERE status = :status")
    suspend fun countByStatus(status: dev.akhilnarang.smsforwarder.data.DeliveryStatus): Int

    @Query(
        """
        SELECT id FROM forward_records
        WHERE status IN ('PENDING', 'RETRYING')
          OR (
            status = 'SENDING'
            AND (
                lastAttemptedAtEpochMs IS NULL
                OR lastAttemptedAtEpochMs < :staleSendingBeforeEpochMs
            )
          )
        """,
    )
    suspend fun getRecoverableRecordIds(staleSendingBeforeEpochMs: Long): List<Long>

    @Query(
        """
        SELECT
            COUNT(*) AS totalCount,
            COALESCE(SUM(CASE WHEN status != 'IGNORED' THEN 1 ELSE 0 END), 0) AS matchedCount,
            COALESCE(SUM(CASE WHEN status = 'SENT' THEN 1 ELSE 0 END), 0) AS sentCount,
            COALESCE(SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failedCount,
            COALESCE(SUM(CASE WHEN status IN ('PENDING', 'RETRYING', 'SENDING') THEN 1 ELSE 0 END), 0) AS pendingCount,
            COALESCE(SUM(CASE WHEN status = 'IGNORED' THEN 1 ELSE 0 END), 0) AS ignoredCount
        FROM forward_records
        """,
    )
    fun observeSummary(): Flow<ForwardSummary>
}
