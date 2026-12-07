package app.matumizi.data

import app.matumizi.core.Backup

/** The saved payment as it is written to a backup file (the row number is not kept; the receipt code is the key). */
fun TxEntity.toBackupRow(): Backup.Row = Backup.Row(
    receipt = receipt,
    time = time,
    kind = kind,
    direction = direction,
    amountCents = amountCents,
    feeCents = feeCents,
    counterparty = counterparty,
    account = account,
    category = category,
    reason = reason,
    reasonSource = reasonSource,
    counted = counted,
    balanceCents = balanceCents,
    source = source,
    raw = raw
)

/** A payment read from a backup file, ready to save as a new row. */
fun Backup.Row.toEntity(): TxEntity = TxEntity(
    receipt = receipt,
    time = time,
    kind = kind,
    direction = direction,
    amountCents = amountCents,
    feeCents = feeCents,
    counterparty = counterparty,
    account = account,
    category = category,
    reason = reason,
    reasonSource = reasonSource,
    counted = counted,
    balanceCents = balanceCents,
    source = source,
    raw = raw
)

fun PayeeMemory.toBackupMemory(): Backup.Memory = Backup.Memory(payeeKey, lastReason, lastCategory, streak, updated)

fun Backup.Memory.toEntity(): PayeeMemory = PayeeMemory(payeeKey, lastReason, lastCategory, streak, updated)
