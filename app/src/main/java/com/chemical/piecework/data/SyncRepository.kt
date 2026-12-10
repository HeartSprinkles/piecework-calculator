package com.chemical.piecework.data

/**
 * 远程同步接口预留。第一版不强制实现，默认 NoOp。
 * [upload] 成功后再标记本地为 SYNCED；失败保持 PENDING 等待下次重试。
 */
interface SyncRepository {
    suspend fun upload(reports: List<WorkReportEntity>): Result<Unit>
}

class NoOpSyncRepository : SyncRepository {
    override suspend fun upload(reports: List<WorkReportEntity>): Result<Unit> =
        Result.success(Unit)
}

/** 报工仓库：统一本地 Room + 远程上传的协调。 */
class WorkRepository(
    private val db: AppDatabase,
    private val remote: SyncRepository = NoOpSyncRepository(),
) {
    val reports = db.reportDao().all()
    val prices = db.priceDao().all()
    val user = db.userDao().current()

    suspend fun submit(
        report: WorkReportEntity,
        teamSize: Int = 1,
        config: PriceConfigEntity? = null,
    ) {
        // 离线提交始终先落本地，timestamp 为实际报工时刻。
        db.reportDao().insert(report)
        trySync()
    }

    suspend fun trySync() {
        val pending = db.reportDao().pending()
        if (pending.isEmpty()) return
        if (remote.upload(pending).isSuccess) {
            pending.forEach { db.reportDao().markSynced(it.id) }
        }
    }

    suspend fun reportsBetween(from: Long, to: Long) = db.reportDao().between(from, to)

    suspend fun savePrice(price: PriceConfigEntity) {
        if (price.id == 0L) db.priceDao().insert(price) else db.priceDao().update(price)
    }

    suspend fun deletePrice(price: PriceConfigEntity) = db.priceDao().delete(price.id)
}
