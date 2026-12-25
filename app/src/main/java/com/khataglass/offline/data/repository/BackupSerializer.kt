package com.khataglass.offline.data.repository

import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Pure JVM backup payload serializer & SHA-256 integrity verifier.
 */
object BackupSerializer {
    const val SCHEMA_VERSION = 1
    const val DATA_ENTRY_NAME = "data.json"
    const val META_ENTRY_NAME = "metadata.json"
    const val RECEIPTS_PREFIX = "receipts/"

    data class Payload(
        val parties: List<PartyEntity>,
        val transactions: List<TransactionEntity>,
        val bookName: String
    )

    data class Metadata(
        val schemaVersion: Int,
        val appVersion: String,
        val createdAtMillis: Long,
        val bookName: String,
        val partyCount: Int,
        val transactionCount: Int,
        val receiptCount: Int,
        val dataSha256: String
    )

    fun serializeData(payload: Payload): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("bookName", payload.bookName)

        val partiesArr = JSONArray()
        for (p in payload.parties) {
            partiesArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("phone", p.phone)
                    put("type", p.type.name)
                    put("address", p.address)
                    put("note", p.note)
                    if (p.dueDateMillis != null) put("dueDateMillis", p.dueDateMillis) else put("dueDateMillis", JSONObject.NULL)
                    put("createdAtMillis", p.createdAtMillis)
                    put("updatedAtMillis", p.updatedAtMillis)
                }
            )
        }
        root.put("parties", partiesArr)

        val txArr = JSONArray()
        for (t in payload.transactions) {
            txArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("partyId", t.partyId)
                    put("type", t.type.name)
                    put("amountPaise", t.amountPaise)
                    put("note", t.note)
                    if (t.receiptFileName != null) put("receiptFileName", t.receiptFileName) else put("receiptFileName", JSONObject.NULL)
                    put("timestampMillis", t.timestampMillis)
                    put("createdAtMillis", t.createdAtMillis)
                    put("updatedAtMillis", t.updatedAtMillis)
                }
            )
        }
        root.put("transactions", txArr)
        return root.toString()
    }

    fun deserializeData(json: String): Payload {
        val root = JSONObject(json)
        val bookName = root.optString("bookName", "")

        val partiesArr = root.getJSONArray("parties")
        val parties = ArrayList<PartyEntity>(partiesArr.length())
        val validPartyIds = HashSet<Long>(partiesArr.length())

        for (i in 0 until partiesArr.length()) {
            val o = partiesArr.getJSONObject(i)
            val id = o.getLong("id")
            val name = o.getString("name").trim()
            if (name.isEmpty()) continue
            validPartyIds.add(id)
            parties.add(
                PartyEntity(
                    id = id,
                    name = name,
                    phone = o.optString("phone", ""),
                    type = runCatching { PartyType.valueOf(o.getString("type")) }
                        .getOrDefault(PartyType.CUSTOMER),
                    address = o.optString("address", ""),
                    note = o.optString("note", ""),
                    dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"),
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            )
        }

        val txArr = root.getJSONArray("transactions")
        val transactions = ArrayList<TransactionEntity>(txArr.length())
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            val partyId = o.getLong("partyId")
            if (partyId !in validPartyIds) continue
            val amountPaise = o.getLong("amountPaise")
            if (amountPaise <= 0L) continue
            val rawReceipt = if (o.isNull("receiptFileName")) null else o.optString("receiptFileName", "").ifBlank { null }
            val safeReceipt = rawReceipt?.let { ReceiptStorage.sanitizeFileName(it) }
            transactions.add(
                TransactionEntity(
                    id = o.getLong("id"),
                    partyId = partyId,
                    type = runCatching { TransactionType.valueOf(o.getString("type")) }
                        .getOrDefault(TransactionType.GAVE),
                    amountPaise = amountPaise,
                    note = o.optString("note", ""),
                    receiptFileName = safeReceipt,
                    timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            )
        }

        return Payload(parties = parties, transactions = transactions, bookName = bookName)
    }

    fun serializeMetadata(meta: Metadata): String {
        return JSONObject().apply {
            put("schemaVersion", meta.schemaVersion)
            put("appVersion", meta.appVersion)
            put("createdAtMillis", meta.createdAtMillis)
            put("bookName", meta.bookName)
            put("partyCount", meta.partyCount)
            put("transactionCount", meta.transactionCount)
            put("receiptCount", meta.receiptCount)
            put("dataSha256", meta.dataSha256)
        }.toString()
    }

    fun deserializeMetadata(json: String): Metadata {
        val o = JSONObject(json)
        return Metadata(
            schemaVersion = o.optInt("schemaVersion", SCHEMA_VERSION),
            appVersion = o.optString("appVersion", "1.0.0"),
            createdAtMillis = o.optLong("createdAtMillis", 0L),
            bookName = o.optString("bookName", ""),
            partyCount = o.optInt("partyCount", 0),
            transactionCount = o.optInt("transactionCount", 0),
            receiptCount = o.optInt("receiptCount", 0),
            dataSha256 = o.optString("dataSha256", "")
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}
