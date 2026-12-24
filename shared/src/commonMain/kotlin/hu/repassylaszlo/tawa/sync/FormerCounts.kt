package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity
import hu.repassylaszlo.tawa.tracking.MANTRAS_PER_MALA

/** Kinds of [SYNC_VERSION] 1: single mantras each device added, and the malas they filled together. */
private const val LOOSE = "LOOSE"
private const val FILLED = "FILLED"

/** In a [LOOSE], what two devices had both, not a device. */
private const val COPIED = "copied by "

/**
 * What `sync_items` of [SYNC_VERSION] 1 says without the single mantras: the malas they filled stay malas of their day,
 * and each device keeps the loose ones it shows. It follows from the items alone, so devices that knew the same go on
 * knowing the same.
 */
internal fun List<SyncItemEntity>.withoutSharedMantras(): List<SyncItemEntity> {
    val (former, others) = partition { it.kind == LOOSE || it.kind == FILLED }
    if (former.isEmpty()) return this
    val result = others.associateByTo(mutableMapOf()) { Triple(it.kind, it.practice, it.uid) }
    fun put(item: SyncItem) = item.toEntity(localId = null).let { result[Triple(it.kind, it.practice, it.uid)] = it }

    val (loose, filled) = former.partition { it.kind == LOOSE }
    loose.filterNot { it.uid.startsWith(COPIED) }.forEach { put(SyncItem(originKey(it.practice, it.uid), at = 0)) }
    filled.forEach { row ->
        val mala = row.decoded() as? EntryContent ?: return@forEach
        put(SyncItem(dayKey(row.practice, mala.date, "filled ${row.uid}"), at = 0, AmountContent(mala.value ?: 1)))
    }
    loose.groupBy { it.practice }.forEach { (practice, rows) ->
        // Malas broken for mantras taken back on several devices were taken off the starting total.
        val broken = Math.floorDiv(rows.sumOf { (it.decoded() as? AmountContent)?.amount ?: 0 }, MANTRAS_PER_MALA)
        if (broken >= 0) return@forEach
        val offset = others.find { it.kind == SyncKind.OFFSET.name && it.practice == practice }?.toItem()
            ?: SyncItem(offsetKey(practice), at = 0)
        put(offset.changed(AmountContent(offset.amount + broken)))
    }
    return result.values.toList()
}

private fun SyncItemEntity.decoded(): SyncContent? =
    content?.let { SYNC_JSON.decodeFromString(SyncContent.serializer(), it) }
