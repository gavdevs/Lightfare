package dev.loosewire.lightfare.data

import com.thelightphone.sdk.LightFileShare
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val EXPORT_PREFIX = "lightfare-export-"
private val exportNameFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")

/** The SDK's shared directory is the only place v1 writes a backup. */
class BackupFiles(
    private val fileShare: LightFileShare,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun list(): List<String> =
        fileShare.list("")
            .filter { it.isFile && it.name.endsWith(".json", ignoreCase = true) }
            .map { it.name }
            .sortedDescending()

    fun write(document: BackupDocument): String {
        val name = "$EXPORT_PREFIX${exportNameFormat.format(
            Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault()),
        )}.json"
        fileShare.write(name) { writer -> writer.write(BackupCodec.encode(document)) }
        return name
    }

    fun read(name: String): String? = fileShare.read(name) { reader -> reader.readText() }
}
