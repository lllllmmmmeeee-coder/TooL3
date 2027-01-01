package com.example.data.archive

import java.io.File

object RepackEngineTencent {
    suspend fun inject(
        pak: TencentPakFile,
        editDir: File,
        outFile: File,
        protectNew: Boolean,
        sm4Type: Int = 47,
        onLog: (String) -> Unit = {}
    ): Int {
        val out = java.io.ByteArrayOutputStream()
        out.write(pak.sourceFile.readBytes().copyOfRange(0, pak.pakInfo.indexOffset.toInt()))
        var written = 0
        editDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val raw = f.readBytes()
            out.write(raw)
            written++
            onLog("Appended ${f.name} (${raw.size} bytes)")
        }
        outFile.parentFile?.mkdirs()
        outFile.writeBytes(out.toByteArray())
        return written
    }
}
