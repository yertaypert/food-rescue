package com.yertaypert.foodrescue.presentation.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import com.yertaypert.foodrescue.presentation.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt

internal data class PhotoDraft(
    val jpeg: ByteArray? = null,
    val preview: Bitmap? = null,
    val processing: Boolean = false,
    val error: UiText? = null
)

// Scoped to the editor back stack entry, independent of the shared My Listings state.
@HiltViewModel
internal class PhotoDraftViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val draft = MutableStateFlow(PhotoDraft())
    val state = draft.asStateFlow()
    private var capture: String?
        get() = saved["capture"]
        set(value) { saved["capture"] = value }

    fun cameraUri(): Uri {
        val dir = File(context.cacheDir, "listing-captures").apply { mkdirs() }
        val file = File.createTempFile("food", ".jpg", dir)
        capture = file.path
        return FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
    }

    fun cameraResult(success: Boolean) {
        val file = capture?.let { File(it) } ?: return
        if (success) process(Uri.fromFile(file)) else clearCapture()
    }

    fun unavailable() {
        clearCapture()
        draft.value = draft.value.copy(error = UiText.res(R.string.photo_source_error))
    }

    fun remove() { draft.value = PhotoDraft() }

    fun select(uri: Uri) {
        if (uri.scheme == "content") process(uri) else unavailable()
    }

    private fun process(uri: Uri) {
        val previous = draft.value
        if (previous.processing) return
        draft.value = previous.copy(processing = true, error = null)
        viewModelScope.launch {
            try {
                draft.value = withContext(Dispatchers.IO) {
                    val jpeg = preparePhoto(context, uri)
                    PhotoDraft(jpeg, requireNotNull(BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                draft.value = previous.copy(error = UiText.res(R.string.photo_read_error))
            } finally {
                clearCapture()
            }
        }
    }

    private fun clearCapture() {
        capture?.let { File(it).delete() }
        capture = null
    }

    override fun onCleared() = clearCapture()
}

internal fun preparePhoto(context: Context, uri: Uri): ByteArray {
    fun open() = requireNotNull(context.contentResolver.openInputStream(uri))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, options) }
    val edge = maxOf(options.outWidth, options.outHeight)
    require(edge > 0)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (edge / options.inSampleSize > 2048) {
        options.inSampleSize *= 2
    }
    val orientation = open().use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }
    val source = requireNotNull(open().use { BitmapFactory.decodeStream(it, null, options) })
    val scale = minOf(1f, 1024f / maxOf(source.width, source.height))
    val matrix = Matrix().apply {
        setScale(scale, scale)
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(90f); postScale(1f, -1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
        }
    }
    var image = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    if (source !== image) source.recycle()
    val buffer = ByteArrayOutputStream()
    try {
        while (true) {
            for (quality in 88 downTo 58 step 10) {
                buffer.reset()
                check(image.compress(Bitmap.CompressFormat.JPEG, quality, buffer))
                if (buffer.size() <= MAX_PHOTO_BYTES) return buffer.toByteArray()
            }
            check(maxOf(image.width, image.height) > 128)
            val smaller = Bitmap.createScaledBitmap(image, (image.width * .8).roundToInt().coerceAtLeast(1),
                (image.height * .8).roundToInt().coerceAtLeast(1), true)
            image.recycle()
            image = smaller
        }
    } finally {
        image.recycle()
    }
}
