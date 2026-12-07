package com.re.railexpert.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MaxImportBytes = 20L * 1024 * 1024
private const val MaxImageSide = 1600
private const val PendingPrefix = "pending-background-"

internal data class StagedBackground(val file: File, val appearance: ThemeAppearance, val palette: ThemePalette)

private fun backgroundFile(context: Context): File = File(context.noBackupFilesDir, "imported-background")

internal fun hasImportedBackground(context: Context): Boolean = backgroundFile(context).isFile

internal fun stagedBackgroundFile(context: Context, name: String): File? {
    if (!name.startsWith(PendingPrefix) || !name.endsWith(".tmp") || File(name).name != name) return null
    return File(context.noBackupFilesDir, name).takeIf(File::isFile)
}

internal suspend fun stageBackground(context: Context, uri: Uri): StagedBackground = withContext(Dispatchers.IO) {
    val directory = context.noBackupFilesDir
    val staleBefore = System.currentTimeMillis() - 24 * 60 * 60_000L
    directory.listFiles()?.filter { it.name.startsWith(PendingPrefix) && it.lastModified() < staleBefore }
        ?.forEach { it.delete() }
    val temp = File.createTempFile(PendingPrefix, ".tmp", directory)
    var ready = false
    try {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Could not open that image.")
        stream.use { input ->
            temp.outputStream().use { output ->
                val buffer = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MaxImportBytes) throw IOException("Choose an image up to 20 MB.")
                    output.write(buffer, 0, count)
                }
            }
        }
        val mime = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(temp.path, mime)
        if (mime.outMimeType !in setOf("image/jpeg", "image/png", "image/gif", "image/webp")) {
            throw IOException("Choose a readable JPEG, PNG, GIF, or WebP image.")
        }
        val preview = loadBackgroundImage(context, temp, moving = false) as? BitmapDrawable
            ?: throw IOException("Choose a readable JPEG, PNG, GIF, or WebP image.")
        val recommendation = try {
            recommendBackground(preview.bitmap)
        } finally {
            preview.bitmap.recycle()
        }
        ensureActive()
        ready = true
        StagedBackground(temp, recommendation.first, recommendation.second)
    } finally {
        if (!ready) temp.delete()
    }
}

internal fun applyStagedBackground(context: Context, staged: File): String {
    val source = stagedBackgroundFile(context, staged.name) ?: throw IOException("The preview has expired. Import the image again.")
    if (source != staged) throw IOException("Could not apply that background.")
    Files.move(source.toPath(), backgroundFile(context).toPath(),
        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    return UUID.randomUUID().toString()
}

private fun recommendBackground(bitmap: Bitmap): Pair<ThemeAppearance, ThemePalette> {
    val palettes = ThemePalette.entries.associateWith { palette ->
        FloatArray(3).also { AndroidColor.colorToHSV(palette.color.toArgb(), it) }
    }
    val scores = FloatArray(palettes.size)
    val hsv = FloatArray(3)
    val columns = minOf(bitmap.width, 24)
    val rows = minOf(bitmap.height, 24)
    var brightness = 0f
    var visible = 0
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val pixel = bitmap.getPixel(column * bitmap.width / columns, row * bitmap.height / rows)
            if (AndroidColor.alpha(pixel) < 128) continue
            brightness += AndroidColor.luminance(pixel)
            visible++
            AndroidColor.colorToHSV(pixel, hsv)
            if (hsv[1] < .18f || hsv[2] < .16f) continue
            val closest = palettes.minBy { (_, color) ->
                val hue = abs(hsv[0] - color[0])
                minOf(hue, 360f - hue) / 180f + .18f * abs(hsv[1] - color[1]) + .08f * abs(hsv[2] - color[2])
            }.key
            scores[closest.ordinal] += hsv[1] * hsv[2]
        }
    }
    val best = ThemePalette.entries.maxBy { scores[it.ordinal] }
    val appearance = when {
        visible == 0 -> ThemeAppearance.SYSTEM
        brightness / visible < .32f -> ThemeAppearance.DARK
        else -> ThemeAppearance.LIGHT
    }
    return appearance to (best.takeIf { scores[it.ordinal] > 0f } ?: ThemePalette.SLATE)
}

internal fun loadBackgroundImage(context: Context, file: File, moving: Boolean): Drawable? {
    if (!file.isFile) return null
    return try {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(file)
            val resize = ImageDecoder.OnHeaderDecodedListener { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val fraction = MaxImageSide.toFloat() / maxOf(width, height)
                if (fraction < 1f) decoder.setTargetSize(
                    (width * fraction).roundToInt().coerceAtLeast(1),
                    (height * fraction).roundToInt().coerceAtLeast(1)
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            if (moving) ImageDecoder.decodeDrawable(source, resize)
            else BitmapDrawable(context.resources, ImageDecoder.decodeBitmap(source, resize))
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > MaxImageSide) {
                options.inSampleSize *= 2
            }
            BitmapFactory.decodeFile(file.path, options)?.let { BitmapDrawable(context.resources, it) }
        }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
internal fun BackgroundFrame(
    preferences: ThemePreferences,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    stagedFile: File? = null,
    content: @Composable () -> Unit
) {
    val drift = LocalBackgroundDrift.current
    val colors = MaterialTheme.colorScheme
    Box(modifier.clipToBounds().appBackground(preferences.background, colors, preferences.design, drift = drift)) {
        if (preferences.artwork != BackgroundArtwork.THEME) {
            if (preferences.artwork == BackgroundArtwork.IMPORTED) {
                ImportedBackground(preferences.importedVersion, stagedFile, drift, Modifier.matchParentSize())
            } else {
                StarterScene(preferences.artwork, drift, Modifier.matchParentSize())
            }
            Box(Modifier.matchParentSize().background(colors.background.copy(alpha = if (preview) .48f else .74f)))
        }
        content()
    }
}

@Composable
private fun ImportedBackground(version: String?, stagedFile: File?, drift: (() -> Offset)?, modifier: Modifier) {
    val context = LocalContext.current
    val moving = drift != null
    val drawable by produceState<Drawable?>(null, context, version, moving, stagedFile) {
        value = withContext(Dispatchers.IO) { loadBackgroundImage(context, stagedFile ?: backgroundFile(context), moving) }
    }
    val image = drawable ?: return
    DisposableEffect(image) {
        onDispose { (image as? Animatable)?.stop() }
    }
    AndroidView(
        factory = {
            ImageView(it).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        modifier = modifier.graphicsLayer {
            val panning = drift != null && image !is Animatable
            val offset = if (panning) drift?.invoke() ?: Offset.Zero else Offset.Zero
            scaleX = if (panning) 1.20f else 1f
            scaleY = scaleX
            translationX = offset.x * size.width
            translationY = offset.y * size.height
        },
        update = { view ->
            if (view.drawable !== image) {
                (view.drawable as? Animatable)?.stop()
                view.setImageDrawable(image)
                if (Build.VERSION.SDK_INT >= 28 && image is AnimatedImageDrawable) {
                    image.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                }
            }
            (image as? Animatable)?.let { if (moving) it.start() else it.stop() }
        }
    )
}

@Composable
private fun StarterScene(artwork: BackgroundArtwork, drift: (() -> Offset)?, modifier: Modifier) {
    val palette = when (artwork) {
        BackgroundArtwork.COAST -> listOf(0xFF274F74, 0xFFE8A46D, 0xFFFFE2A1, 0xFF5295A0, 0xFF1D5A72, 0xFF1C3E50)
        BackgroundArtwork.HIGHLANDS -> listOf(0xFF416D88, 0xFFCBD9A0, 0xFFFFF3B4, 0xFF76956F, 0xFF426C62, 0xFF244840)
        BackgroundArtwork.NIGHT -> listOf(0xFF181B40, 0xFF69577F, 0xFFF3DAB7, 0xFF52537D, 0xFF303958, 0xFF1C263C)
        else -> return
    }.map(::Color)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val motion = drift?.invoke() ?: Offset.Zero
        drawRect(Brush.verticalGradient(listOf(palette[0], palette[1]), endY = h * .72f))
        if (artwork == BackgroundArtwork.NIGHT) {
            for (star in 1..22) {
                val x = (star * 37 % 101) / 101f
                val y = (star * 29 % 41) / 100f
                drawCircle(palette[2].copy(alpha = .5f + (star % 3) * .14f), radius = w * .0025f,
                    center = Offset(w * (x + motion.x * .32f), h * (y + motion.y * .34f)))
            }
        }
        val light = Offset(w * (.74f + motion.x * .55f), h * (.32f + motion.y * .45f))
        drawCircle(Brush.radialGradient(listOf(palette[2].copy(alpha = .65f), Color.Transparent), light,
            w * .26f), w * .26f, light)
        drawCircle(palette[2], w * .075f, light)

        for (layer in 0..2) {
            val parallax = layer + 1f
            val x = motion.x * w * parallax
            val y = h * (.54f + layer * .12f + motion.y * parallax)
            val height = h * if (artwork == BackgroundArtwork.HIGHLANDS) .19f else .09f
            val hill = Path().apply {
                moveTo(-w, y)
                cubicTo(-w * .22f, y + height, x + w * .18f, y - height * 1.65f, x + w * .48f, y - height * .42f)
                cubicTo(x + w * .75f, y + height * .54f, w, y - height * .72f, w * 2, y)
                lineTo(w * 2, h * 2)
                lineTo(-w, h * 2)
                close()
            }
            drawPath(hill, palette[layer + 3])
        }

        if (artwork == BackgroundArtwork.COAST) {
            for (wave in 0..7) {
                val x = w * (.27f + (wave * 11 % 17) / 43f + motion.x)
                val y = h * (.64f + wave * .022f + motion.y)
                drawLine(palette[2].copy(alpha = .32f), Offset(x, y),
                    Offset(x + w * (.17f - wave * .012f), y), strokeWidth = 2f)
            }
        } else if (artwork == BackgroundArtwork.HIGHLANDS) {
            for (tree in 0..8) {
                val x = w * (.06f + tree * .07f + motion.x * 1.8f)
                val y = h * (.73f + (tree * 3 % 11) * .009f + motion.y)
                val height = h * (.049f + (tree % 3) * .011f)
                drawPath(Path().apply {
                    moveTo(x, y - height)
                    lineTo(x - w * .019f, y)
                    lineTo(x + w * .019f, y)
                    close()
                }, palette[5].copy(alpha = .82f))
            }
        }
        val horizon = Offset(w * (.61f + motion.x), h * (.73f + motion.y))
        for (side in listOf(-1f, 1f)) {
            drawLine(palette[2].copy(alpha = .72f), horizon + Offset(w * .012f * side, 0f),
                Offset(w * (.43f + .17f * side + motion.x * .35f), h), strokeWidth = 2.5f)
        }
    }
}
