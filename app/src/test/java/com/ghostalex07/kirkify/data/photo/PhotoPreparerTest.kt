package com.ghostalex07.kirkify.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.model.PhotoUpload
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoPreparerTest {

    private lateinit var context: Context
    private lateinit var preparedDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preparedDir = File(context.cacheDir, "prepared")
        preparedDir.deleteRecursively()
    }

    @After
    fun tearDown() {
        preparedDir.deleteRecursively()
    }

    private class FakeStore(
        var bytes: ByteArray? = null,
        var mime: String? = null,
        var failure: Exception? = null,
        var gate: CountDownLatch? = null,
        var entered: CountDownLatch? = null,
    ) : PhotoSourceStore {
        override fun open(uri: String): InputStream? {
            entered?.countDown()
            gate?.await(5, TimeUnit.SECONDS)
            failure?.let { throw it }
            return bytes?.let(::ByteArrayInputStream)
        }

        override fun mimeType(uri: String): String? = mime
    }

    private fun preparer(
        store: FakeStore,
        config: PhotoPreparerConfig = PhotoPreparerConfig(),
    ) = AndroidPhotoPreparer(
        context = context,
        sourceStore = store,
        config = config,
    )

    private suspend fun prepare(
        bytes: ByteArray,
        mime: String? = null,
        config: PhotoPreparerConfig = PhotoPreparerConfig(),
    ): PhotoPreparationOutcome =
        preparer(FakeStore(bytes = bytes, mime = mime), config).prepare("content://test/photo")

    private fun success(outcome: PhotoPreparationOutcome): PreparedPhoto {
        assertTrue("Expected success but was $outcome", outcome is PhotoPreparationOutcome.Success)
        return (outcome as PhotoPreparationOutcome.Success).photo
    }

    private fun error(outcome: PhotoPreparationOutcome): PhotoPreparationError {
        assertTrue("Expected failure but was $outcome", outcome is PhotoPreparationOutcome.Failure)
        return (outcome as PhotoPreparationOutcome.Failure).error
    }

    private fun encode(
        width: Int,
        height: Int,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        quality: Int = 90,
        draw: (Canvas) -> Unit = {},
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(34, 86, 132))
        draw(canvas)
        val out = ByteArrayOutputStream()
        assertTrue(bitmap.compress(format, quality, out))
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun noisyJpeg(width: Int, height: Int): ByteArray = encode(width, height) { canvas ->
        val paint = Paint()
        var seed = 7
        for (i in 0 until 400) {
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            paint.color = Color.rgb(seed and 0xFF, (seed shr 8) and 0xFF, (seed shr 16) and 0xFF)
            val x = (seed % width).toFloat()
            val y = ((seed shr 10) % height).toFloat()
            canvas.drawRect(x, y, x + 24f, y + 24f, paint)
        }
    }

    @Test
    fun `valid jpeg produces jpeg output within limit and cleans temp files`() = runBlocking {
        val outcome = prepare(encode(640, 480))
        val photo = success(outcome)

        assertEquals("image/jpeg", photo.draft.mimeType)
        assertEquals("photo.jpg", photo.draft.displayName)
        assertEquals(640, photo.widthPx)
        assertEquals(480, photo.heightPx)
        val file = File(photo.localPath)
        assertTrue(file.isFile)
        assertEquals(file.length(), photo.draft.sizeBytes)
        assertTrue(file.length() <= PhotoUpload.MAX_BYTES)
        val files = preparedDir.listFiles().orEmpty()
        assertEquals(1, files.size)
        assertTrue(files.single().name.endsWith(".jpg"))

        val exif = ExifInterface(photo.localPath)
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        assertTrue(
            orientation == ExifInterface.ORIENTATION_NORMAL ||
                orientation == ExifInterface.ORIENTATION_UNDEFINED,
        )
    }

    @Test
    fun `png with transparency is flattened onto white jpeg`() = runBlocking {
        val bytes = encode(64, 64, Bitmap.CompressFormat.PNG) { canvas ->
            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        }
        val photo = success(prepare(bytes, mime = "image/png"))
        val decoded = BitmapFactory.decodeFile(photo.localPath)
        assertNotNull(decoded)
        val pixel = decoded.getPixel(decoded.width / 2, decoded.height / 2)
        assertTrue(Color.alpha(pixel) == 255)
        assertTrue(Color.red(pixel) > 240 && Color.green(pixel) > 240 && Color.blue(pixel) > 240)
        decoded.recycle()
    }

    @Test
    fun `webp input is converted to jpeg`() = runBlocking {
        val bytes = encode(200, 120, Bitmap.CompressFormat.WEBP_LOSSY)
        val photo = success(prepare(bytes, mime = "image/webp"))
        assertEquals(200, photo.widthPx)
        assertEquals(120, photo.heightPx)
        assertTrue(photo.localPath.endsWith(".jpg"))
    }

    @Test
    fun `corrupt jpeg maps to invalid image`() = runBlocking {
        val good = encode(100, 100)
        val truncated = good.copyOf(12)
        assertEquals(PhotoPreparationError.InvalidImage, error(prepare(truncated)))
        assertTrue(preparedDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `empty bytes map to empty image`() = runBlocking {
        assertEquals(PhotoPreparationError.EmptyImage, error(prepare(ByteArray(0))))
    }

    @Test
    fun `unsupported text and gif map to unsupported format`() = runBlocking {
        assertEquals(
            PhotoPreparationError.UnsupportedFormat,
            error(prepare("not an image".toByteArray())),
        )
        assertEquals(
            PhotoPreparationError.UnsupportedFormat,
            error(prepare("GIF89a0000000000".toByteArray(), mime = "image/gif")),
        )
    }

    @Test
    fun `inaccessible source maps to source unavailable`() = runBlocking {
        val outcome = preparer(
            FakeStore(failure = SecurityException("denied")),
        ).prepare("content://test/denied")
        assertEquals(PhotoPreparationError.SourceUnavailable, error(outcome))

        val missing = preparer(FakeStore(bytes = null)).prepare("content://test/missing")
        assertEquals(PhotoPreparationError.SourceUnavailable, error(missing))
    }

    @Test
    fun `exif rotation is physically applied and metadata stripped`() = runBlocking {
        val source = File(context.cacheDir, "exif_source.jpg")
        source.writeBytes(encode(400, 200))
        ExifInterface(source.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setLatLong(40.4168, -3.7038)
            setAttribute(ExifInterface.TAG_MAKE, "TestCamera")
            saveAttributes()
        }
        val bytes = source.readBytes()
        source.delete()

        val photo = success(prepare(bytes, mime = "image/jpeg"))
        assertEquals(200, photo.widthPx)
        assertEquals(400, photo.heightPx)

        val outExif = ExifInterface(photo.localPath)
        val orientation = outExif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        assertTrue(
            orientation == ExifInterface.ORIENTATION_NORMAL ||
                orientation == ExifInterface.ORIENTATION_UNDEFINED,
        )
        org.junit.Assert.assertNull(outExif.latLong)
        assertEquals(null, outExif.getAttribute(ExifInterface.TAG_MAKE))
    }

    @Test
    fun `oversized photos are downscaled preserving aspect ratio`() = runBlocking {
        val photo = success(prepare(encode(3200, 2400)))
        assertEquals(2560, photo.widthPx)
        assertEquals(1920, photo.heightPx)
        assertTrue(File(photo.localPath).length() <= PhotoUpload.MAX_BYTES)
    }

    @Test
    fun `small photos are not upscaled`() = runBlocking {
        val photo = success(prepare(encode(320, 200)))
        assertEquals(320, photo.widthPx)
        assertEquals(200, photo.heightPx)
    }

    @Test
    fun `aspect ratio is preserved for non square images`() = runBlocking {
        val photo = success(prepare(encode(3000, 1000)))
        assertEquals(2560, photo.widthPx)
        assertEquals(853, photo.heightPx)
    }

    @Test
    fun `source dimension cap maps to dimensions too large`() = runBlocking {
        val config = PhotoPreparerConfig(maxSourceSidePx = 500, maxSourcePixels = 250_000)
        assertEquals(
            PhotoPreparationError.ImageDimensionsTooLarge,
            error(prepare(encode(600, 400), config = config)),
        )
    }

    @Test
    fun `pixel count cap is distinct from side cap`() = runBlocking {
        val config = PhotoPreparerConfig(maxSourceSidePx = 1000, maxSourcePixels = 100_000L)
        assertEquals(
            PhotoPreparationError.ImageDimensionsTooLarge,
            error(prepare(encode(500, 500), config = config)),
        )
    }

    @Test
    fun `all exif rotation and mirror orientations produce upright dimensions without metadata`() =
        runBlocking {
            val cases = mapOf(
                ExifInterface.ORIENTATION_ROTATE_180 to (400 to 200),
                ExifInterface.ORIENTATION_ROTATE_270 to (200 to 400),
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL to (400 to 200),
                ExifInterface.ORIENTATION_FLIP_VERTICAL to (400 to 200),
                ExifInterface.ORIENTATION_TRANSPOSE to (200 to 400),
                ExifInterface.ORIENTATION_TRANSVERSE to (200 to 400),
            )
            cases.forEach { (orientation, expected) ->
                val source = File(context.cacheDir, "exif_case.jpg")
                source.writeBytes(encode(400, 200))
                ExifInterface(source.absolutePath).apply {
                    setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                    saveAttributes()
                }
                val bytes = source.readBytes()
                source.delete()
                val photo = success(prepare(bytes, mime = "image/jpeg"))
                assertEquals("orientation $orientation width", expected.first, photo.widthPx)
                assertEquals("orientation $orientation height", expected.second, photo.heightPx)
                val out = ExifInterface(photo.localPath)
                val outOrientation = out.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
                assertTrue(
                    outOrientation == ExifInterface.ORIENTATION_NORMAL ||
                        outOrientation == ExifInterface.ORIENTATION_UNDEFINED,
                )
            }
        }

    @Test
    fun `default byte limit matches backend ten mebibytes`() {
        assertEquals(10L * 1024L * 1024L, PhotoPreparerConfig().maxBytes)
        assertEquals(PhotoUpload.MAX_BYTES, PhotoPreparerConfig().maxBytes)
    }

    @Test
    fun `compression ladder fits a tight byte budget`() = runBlocking {
        val config = PhotoPreparerConfig(
            maxSidePx = 512,
            minSidePx = 128,
            maxBytes = 25_000L,
            qualities = listOf(90, 70, 50, 30),
        )
        val photo = success(prepare(noisyJpeg(1200, 900), config = config))
        val length = File(photo.localPath).length()
        assertTrue("Expected <= 25000 but was $length", length <= 25_000L)
        assertEquals(length, photo.draft.sizeBytes)
        assertTrue(photo.widthPx <= 512 && photo.heightPx <= 512)
    }

    @Test
    fun `impossible size limit fails cleanly and leaves no temp files`() = runBlocking {
        val config = PhotoPreparerConfig(
            maxSidePx = 256,
            minSidePx = 256,
            maxBytes = 100L,
            qualities = listOf(90),
        )
        val outcome = prepare(noisyJpeg(640, 480), config = config)
        assertEquals(PhotoPreparationError.CannotFitSizeLimit, error(outcome))
        assertTrue(preparedDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `heic fixture converts when platform decoder supports it or fails typed`() = runBlocking {
        val bytes = javaClass.classLoader!!.getResourceAsStream("fixtures/tiny.heic")!!
            .use { it.readBytes() }
        val outcome = prepare(bytes, mime = "image/heic")
        when (outcome) {
            is PhotoPreparationOutcome.Success -> {
                val photo = outcome.photo
                assertEquals("image/jpeg", photo.draft.mimeType)
                assertEquals(64, photo.widthPx)
                assertEquals(48, photo.heightPx)
                assertTrue(photo.localPath.endsWith(".jpg"))
            }
            is PhotoPreparationOutcome.Failure -> {
                assertEquals(PhotoPreparationError.HeicConversionFailed, outcome.error)
            }
        }
    }

    @Test
    fun `cancellation propagates and cleans partial state`() = runBlocking {
        val gate = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val store = FakeStore(bytes = encode(200, 200), gate = gate, entered = entered)
        val job = async(Dispatchers.Default) {
            preparer(store).prepare("content://test/slow")
        }
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        job.cancel()
        gate.countDown()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertTrue(preparedDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `discard only deletes owned prepared files and cleanup removes orphans`() = runBlocking {
        val photo = success(prepare(encode(200, 200)))
        val file = File(photo.localPath)
        assertTrue(file.isFile)
        val preparerInstance = preparer(FakeStore())
        preparerInstance.discard(photo)
        assertFalse(file.exists())

        val outside = File(context.cacheDir, "outside.jpg")
        outside.writeBytes(byteArrayOf(1, 2, 3))
        preparerInstance.discard(PreparedPhoto(photo.draft, outside.absolutePath, 1, 1))
        assertTrue(outside.exists())
        outside.delete()

        preparedDir.mkdirs()
        File(preparedDir, "prepared_orphan.jpg").writeBytes(byteArrayOf(1))
        File(preparedDir, "prepared_orphan.tmp").writeBytes(byteArrayOf(1))
        preparerInstance.cleanupOrphans()
        assertTrue(preparedDir.listFiles().isNullOrEmpty())
    }
}
