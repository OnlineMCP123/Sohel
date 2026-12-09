package com.example.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.HardwareBackend
import com.example.data.model.ModelLoadState
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * 100% On-Device Local LLM Engine backed by Google MediaPipe Tasks GenAI.
 * All model loads and inference requests are serialized with a Mutex on Dispatchers.IO.
 */
class LocalLlmEngine(private val context: Context) {

    private val mutex = Mutex()
    private var llmInference: LlmInference? = null
    private var activePath: String = ""
    private var activeBackend: HardwareBackend = HardwareBackend.CPU

    private val _loadState = MutableStateFlow<ModelLoadState>(ModelLoadState.Unloaded)
    val loadState: StateFlow<ModelLoadState> = _loadState.asStateFlow()

    val isLoaded: Boolean
        get() = llmInference != null && _loadState.value is ModelLoadState.Loaded

    /**
     * Copies a user-picked .task, .litertlm, or .bin file via Android Storage Access Framework
     * into private internal storage (context.filesDir/models/) to avoid scoped storage errors.
     */
    suspend fun importModelFromUri(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val displayName = resolveDisplayName(uri)
                val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
                val destFile = File(modelsDir, sanitized)

                val totalBytes = resolveFileSize(uri)
                _loadState.value = ModelLoadState.Copying(sanitized, 0)

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        var copied = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                val pct = ((copied * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    _loadState.value = ModelLoadState.Copying(sanitized, pct)
                                }
                            }
                        }
                        output.flush()
                    }
                } ?: error("Unable to open selected model stream.")

                destFile
            }.onFailure { err ->
                _loadState.value = ModelLoadState.Error(
                    err.message ?: "Failed to copy local model file."
                )
            }
        }
    }

    /**
     * Imports a local wake-word or Piper/Sherpa voice file into private storage.
     */
    suspend fun importAuxiliaryModel(uri: Uri, folderName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = resolveDisplayName(uri)
                val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val targetDir = File(context.filesDir, folderName).apply { mkdirs() }
                val destFile = File(targetDir, sanitized)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Unable to read selected file.")
                destFile
            }
        }

    suspend fun loadModel(
        modelPath: String,
        preferredBackend: HardwareBackend
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = File(modelPath)
            if (!file.exists() || !file.canRead()) {
                _loadState.value = ModelLoadState.Error("Local model file not found in private storage.")
                return@withLock Result.failure(IllegalStateException("Model file not found: $modelPath"))
            }

            if (llmInference != null && activePath == modelPath && activeBackend == preferredBackend) {
                return@withLock Result.success(Unit)
            }

            closeInternal()
            _loadState.value = ModelLoadState.Loading(file.name, preferredBackend)

            val result = createEngineWithFallback(file, preferredBackend)
            result.fold(
                onSuccess = { (engine, resolvedBackend) ->
                    llmInference = engine
                    activePath = file.absolutePath
                    activeBackend = resolvedBackend
                    val sizeMb = (file.length() / (1024L * 1024L)).coerceAtLeast(1L)
                    _loadState.value = ModelLoadState.Loaded(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        sizeMb = sizeMb,
                        backend = resolvedBackend
                    )
                    Result.success(Unit)
                },
                onFailure = { err ->
                    _loadState.value = ModelLoadState.Error(
                        err.message ?: "Failed to initialize MediaPipe GenAI model."
                    )
                    Result.failure(err)
                }
            )
        }
    }

    private fun createEngineWithFallback(
        file: File,
        requestedBackend: HardwareBackend
    ): Result<Pair<LlmInference, HardwareBackend>> {
        val primaryBackend = when (requestedBackend) {
            HardwareBackend.CPU -> LlmInference.Backend.CPU
            HardwareBackend.GPU -> LlmInference.Backend.GPU
        }

        val primaryAttempt = runCatching {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(512)
                .setPreferredBackend(primaryBackend)
                .build()
            LlmInference.createFromOptions(context.applicationContext, options) to requestedBackend
        }

        if (primaryAttempt.isSuccess) return primaryAttempt

        // Safe automatic fallback to CPU if GPU/OpenCL fails on unsupported hardware
        if (requestedBackend == HardwareBackend.GPU) {
            return runCatching {
                val cpuOptions = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(file.absolutePath)
                    .setMaxTokens(512)
                    .setPreferredBackend(LlmInference.Backend.CPU)
                    .build()
                LlmInference.createFromOptions(context.applicationContext, cpuOptions) to HardwareBackend.CPU
            }
        }
        return primaryAttempt
    }

    suspend fun generateResponse(prompt: String): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val engine = llmInference
                ?: return@withLock Result.failure(IllegalStateException("Local model is not loaded."))
            runCatching {
                engine.generateResponse(prompt)?.trim().orEmpty()
            }
        }
    }

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        mutex.withLock {
            closeInternal()
            _loadState.value = ModelLoadState.Unloaded
        }
    }

    fun closeBlocking() {
        runCatching { closeInternal() }
    }

    private fun closeInternal() {
        runCatching { llmInference?.close() }
        llmInference = null
        activePath = ""
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "local_model.task" }
            ?: "local_model.task"
    }

    private fun resolveFileSize(uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) return cursor.getLong(idx)
                }
            }
        return -1L
    }
}
