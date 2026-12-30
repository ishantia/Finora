package com.example.data

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import com.example.entitlement.DeviceIdentity
import org.json.JSONObject
import java.io.File
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.IOException

internal const val COMMIT_GUARD_VERSION = 1
internal const val COMMIT_GUARD_FILE_NAME = "finora-ledger-guard-v1"
internal const val COMMIT_GUARD_TEMP_NAME = "finora-ledger-guard-v1.tmp"

internal enum class RecoveryDecision {
    BEFORE,
    AFTER,
    AMBIGUOUS
}

/**
 * Versioned, checksummed precommit guard record stored in `noBackupFilesDir`.
 * Contains ONLY digests, revisions, and boolean flags — never plaintext financial data.
 *
 * The SHA-256 checksum detects accidental corruption/truncation; it is not cryptographic
 * authentication against a local attacker.
 */
internal data class CommitGuardRecord(
    val version: Int = COMMIT_GUARD_VERSION,
    val operationIdHash: String,
    val operationFingerprint: String,
    val previousRevision: Long,
    val proposedRevision: Long,
    val beforeFingerprint: String,
    val afterFingerprint: String,
    val initializing: Boolean,
    val expectsMarker: Boolean,
    val expectedMarkers: Map<String, String> = emptyMap()
) {
    init {
        require(version == COMMIT_GUARD_VERSION) { "Unsupported guard version" }
        require(isHexSha256(operationIdHash)) { "Invalid operationIdHash" }
        require(isHexSha256(operationFingerprint)) { "Invalid operationFingerprint" }
        require(previousRevision >= 0L) { "previousRevision must be non-negative" }
        require(proposedRevision > previousRevision) { "proposedRevision must exceed previousRevision" }
        require(isHexSha256(beforeFingerprint)) { "Invalid beforeFingerprint" }
        require(isHexSha256(afterFingerprint)) { "Invalid afterFingerprint" }
        expectedMarkers.forEach { (idHash, payloadHash) ->
            require(isHexSha256(idHash)) { "Invalid expected marker id hash" }
            require(isHexSha256(payloadHash)) { "Invalid expected marker payload hash" }
        }
    }

    fun effectiveExpectedMarkers(): Map<String, String> = when {
        expectedMarkers.isNotEmpty() -> expectedMarkers
        expectsMarker -> mapOf(operationIdHash to operationFingerprint)
        else -> emptyMap()
    }

    fun encodeEnvelope(): String {
        val payload = JSONObject().apply {
            put("version", version)
            put("operationIdHash", operationIdHash)
            put("operationFingerprint", operationFingerprint)
            put("previousRevision", previousRevision)
            put("proposedRevision", proposedRevision)
            put("beforeFingerprint", beforeFingerprint)
            put("afterFingerprint", afterFingerprint)
            put("initializing", initializing)
            put("expectsMarker", expectsMarker)
            val markersObj = JSONObject()
            expectedMarkers.toSortedMap().forEach { (k, v) -> markersObj.put(k, v) }
            put("expectedMarkers", markersObj)
        }.toString()
        val checksum = DeviceIdentity.sha256(payload)
        return JSONObject().apply {
            put("payload", payload)
            put("checksum", checksum)
        }.toString()
    }

    companion object {
        private val ALLOWED_ENVELOPE_KEYS = setOf("payload", "checksum")
        private val ALLOWED_PAYLOAD_KEYS = setOf(
            "version",
            "operationIdHash",
            "operationFingerprint",
            "previousRevision",
            "proposedRevision",
            "beforeFingerprint",
            "afterFingerprint",
            "initializing",
            "expectsMarker",
            "expectedMarkers"
        )

        fun decodeEnvelope(raw: String): CommitGuardRecord {
            val env = JSONObject(raw)
            requireExactKeys(env, ALLOWED_ENVELOPE_KEYS, "guard envelope")
            val payload = env.get("payload") as? String ?: throw IllegalArgumentException("Invalid guard payload")
            val checksum = env.get("checksum") as? String ?: throw IllegalArgumentException("Invalid guard checksum")
            require(isHexSha256(checksum)) { "Malformed guard checksum" }
            require(DeviceIdentity.sha256(payload) == checksum) { "Guard checksum mismatch" }

            val obj = JSONObject(payload)
            requireExactKeys(obj, ALLOWED_PAYLOAD_KEYS, "guard payload")
            val version = requireExactInt(obj, "version")
            val opIdHash = obj.get("operationIdHash") as? String ?: throw IllegalArgumentException("Invalid operationIdHash")
            val opFingerprint = obj.get("operationFingerprint") as? String ?: throw IllegalArgumentException("Invalid operationFingerprint")
            val prevRev = requireExactLong(obj, "previousRevision")
            val propRev = requireExactLong(obj, "proposedRevision")
            val before = obj.get("beforeFingerprint") as? String ?: throw IllegalArgumentException("Invalid beforeFingerprint")
            val after = obj.get("afterFingerprint") as? String ?: throw IllegalArgumentException("Invalid afterFingerprint")
            val initializing = obj.get("initializing") as? Boolean ?: throw IllegalArgumentException("Invalid initializing flag")
            val expectsMarker = obj.get("expectsMarker") as? Boolean ?: throw IllegalArgumentException("Invalid expectsMarker flag")
            val markersObj = obj.get("expectedMarkers") as? JSONObject ?: throw IllegalArgumentException("Invalid expectedMarkers")
            val expectedMarkers = mutableMapOf<String, String>()
            val markerKeys = markersObj.keys()
            while (markerKeys.hasNext()) {
                val key = markerKeys.next()
                val value = markersObj.get(key) as? String ?: throw IllegalArgumentException("Invalid expected marker value")
                expectedMarkers[key] = value
            }

            return CommitGuardRecord(
                version = version,
                operationIdHash = opIdHash,
                operationFingerprint = opFingerprint,
                previousRevision = prevRev,
                proposedRevision = propRev,
                beforeFingerprint = before,
                afterFingerprint = after,
                initializing = initializing,
                expectsMarker = expectsMarker,
                expectedMarkers = expectedMarkers
            )
        }

        private fun requireExactKeys(obj: JSONObject, allowed: Set<String>, label: String) {
            val seen = mutableSetOf<String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key in allowed) { "Unexpected key '$key' in $label" }
                seen.add(key)
            }
            require(seen == allowed) { "Missing required keys in $label" }
        }

        private fun requireExactLong(obj: JSONObject, key: String): Long {
            val value = obj.get(key)
            require(value is Int || value is Long) { "Field '$key' must be an integer" }
            return (value as Number).toLong()
        }

        private fun requireExactInt(obj: JSONObject, key: String): Int {
            val value = requireExactLong(obj, key)
            require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Field '$key' out of Int range" }
            return value.toInt()
        }
    }
}

private val HEX_SHA256_REGEX = Regex("[0-9a-f]{64}")

internal fun isHexSha256(value: String): Boolean = HEX_SHA256_REGEX.matches(value)

/**
 * Computes a deterministic SHA-256 fingerprint of the complete protected preference map.
 * Length-prefixed key/value encoding eliminates ambiguity from delimiters or empty values.
 */
internal fun computeStateFingerprint(values: Map<String, *>): String {
    val sorted = values.toSortedMap()
    val builder = StringBuilder()
    builder.append("v1|").append(sorted.size).append('|')
    for ((key, value) in sorted) {
        require(value is String) { "Unexpected protected preference value type for key '$key'" }
        builder.append(key.length).append(':').append(key)
        builder.append('=').append(value.length).append(':').append(value).append(';')
    }
    return DeviceIdentity.sha256(builder.toString())
}

/**
 * Pure cold-recovery decision against a validated [CommitGuardRecord].
 * Accepts only a complete, validated before-state or after-state; everything else is [RecoveryDecision.AMBIGUOUS].
 */
internal fun resolveRecoveryDecision(
    currentFingerprint: String,
    currentRevision: Long,
    guard: CommitGuardRecord
): RecoveryDecision = when {
    guard.proposedRevision <= guard.previousRevision -> RecoveryDecision.AMBIGUOUS
    currentFingerprint == guard.beforeFingerprint && currentRevision == guard.previousRevision -> RecoveryDecision.BEFORE
    currentFingerprint == guard.afterFingerprint && currentRevision == guard.proposedRevision -> RecoveryDecision.AFTER
    else -> RecoveryDecision.AMBIGUOUS
}

/**
 * Persistence abstraction for the commit guard under `noBackupFilesDir`.
 *
 * Does NOT rely on `AtomicFile.finishWrite()` because `AtomicFile` can swallow sync/rename failures.
 * Every write performs: temp file write -> checked file `fsync` -> atomic `rename` ->
 * parent-directory `fsync` (where supported) -> readback verification.
 */
internal interface GuardStorage {
    val directorySyncSupported: Boolean
    fun hasGuard(): Boolean
    fun hasTempArtifact(): Boolean
    fun readGuard(): String
    fun writeGuardDurable(content: String)
    fun deleteGuardIdempotent()
}

internal interface DirectorySyncOps {
    fun rename(oldPath: String, newPath: String)
    fun openReadOnly(path: String): FileDescriptor
    fun isDirectory(fd: FileDescriptor): Boolean
    fun fsync(fd: FileDescriptor)
    fun close(fd: FileDescriptor)
}

internal object PlatformDirectorySyncOps : DirectorySyncOps {
    override fun rename(oldPath: String, newPath: String) {
        Os.rename(oldPath, newPath)
    }

    override fun openReadOnly(path: String): FileDescriptor =
        Os.open(path, OsConstants.O_RDONLY, 0)

    override fun isDirectory(fd: FileDescriptor): Boolean =
        OsConstants.S_ISDIR(Os.fstat(fd).st_mode)

    override fun fsync(fd: FileDescriptor) {
        Os.fsync(fd)
    }

    override fun close(fd: FileDescriptor) {
        Os.close(fd)
    }
}

internal class AndroidGuardStorage(
    private val directory: File,
    private val dirSyncOps: DirectorySyncOps = PlatformDirectorySyncOps
) : GuardStorage {
    private val guardFile = File(directory, COMMIT_GUARD_FILE_NAME)
    private val tempFile = File(directory, COMMIT_GUARD_TEMP_NAME)

    @Volatile
    override var directorySyncSupported: Boolean = true
        private set

    override fun hasGuard(): Boolean = guardFile.exists()

    override fun hasTempArtifact(): Boolean = tempFile.exists()

    override fun readGuard(): String = guardFile.readText(Charsets.UTF_8)

    override fun writeGuardDurable(content: String) {
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Unable to create guard directory")
        }
        val bytes = content.toByteArray(Charsets.UTF_8)
        FileOutputStream(tempFile, false).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        try {
            dirSyncOps.rename(tempFile.absolutePath, guardFile.absolutePath)
        } catch (e: ErrnoException) {
            throw IOException("Atomic guard rename failed: ${e.errno}", e)
        }
        syncDirectoryIfSupported()
        val verified = guardFile.readBytes()
        if (!verified.contentEquals(bytes)) {
            throw IOException("Guard readback verification failed")
        }
        if (tempFile.exists()) {
            throw IOException("Leftover guard temp file detected after rename")
        }
    }

    override fun deleteGuardIdempotent() {
        if (guardFile.exists() && !guardFile.delete() && guardFile.exists()) {
            throw IOException("Failed to delete commit guard")
        }
        syncDirectoryIfSupported()
        if (guardFile.exists()) {
            throw IOException("Commit guard still present after delete")
        }
    }

    private fun syncDirectoryIfSupported() {
        if (!directory.isDirectory) {
            throw IOException("Guard path is not a directory")
        }
        val fd = try {
            dirSyncOps.openReadOnly(directory.absolutePath)
        } catch (e: ErrnoException) {
            throw IOException("Failed to open guard directory for fsync: ${e.errno}", e)
        }
        try {
            val isDir = try {
                dirSyncOps.isDirectory(fd)
            } catch (e: ErrnoException) {
                throw IOException("Failed to stat guard directory fd before fsync: ${e.errno}", e)
            }
            if (!isDir) {
                throw IOException("Opened guard path is not a directory")
            }
            dirSyncOps.fsync(fd)
        } catch (e: ErrnoException) {
            if (isUnsupportedDirSyncErrno(e.errno)) {
                directorySyncSupported = false
                return
            }
            throw IOException("Guard directory fsync failed: ${e.errno}", e)
        } finally {
            try {
                dirSyncOps.close(fd)
            } catch (_: ErrnoException) {
                // Closing a read-only directory fd after fsync cannot invalidate the completed sync.
            }
        }
    }

    private fun isUnsupportedDirSyncErrno(errno: Int): Boolean =
        errno == OsConstants.EINVAL || errno == OsConstants.ENOSYS || errno == OsConstants.EROFS
}
