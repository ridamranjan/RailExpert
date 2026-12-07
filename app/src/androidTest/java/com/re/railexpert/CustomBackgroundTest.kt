package com.re.railexpert

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.re.railexpert.ui.BackgroundArtwork
import com.re.railexpert.ui.BackgroundMotion
import com.re.railexpert.ui.ThemePreferences
import com.re.railexpert.ui.ThemeAppearance
import com.re.railexpert.ui.ThemePalette
import com.re.railexpert.ui.applyStagedBackground
import com.re.railexpert.ui.stageBackground
import com.re.railexpert.ui.loadBackgroundImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class CustomBackgroundTest {
    @Test
    fun importsStillAndAnimatedImagesAndKeepsThePreviousImageIfAnImportFails() = runBlocking {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(target.cacheDir, "background-test-${System.nanoTime()}").apply { mkdir() }
        val context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir(): File = directory
        }
        try {
            val png = File(directory, "still.png")
            val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            png.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val pending = stageBackground(context, Uri.fromFile(png))
            val stored = File(directory, "imported-background")
            assertTrue(!stored.exists())
            assertEquals(ThemeAppearance.LIGHT, pending.appearance)
            assertEquals(ThemePalette.SLATE, pending.palette)
            val first = applyStagedBackground(context, pending.file)
            assertTrue(loadBackgroundImage(context, stored, moving = false) is BitmapDrawable)
            assertTrue(loadBackgroundImage(context, stored, moving = true) is BitmapDrawable)

            val gif = File(directory, "animated.gif")
            gif.writeBytes(Base64.decode(
                "R0lGODlhBAAEAIEAAP9GHgAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQADAAAACwAAAAABAAEAAAICQABCBxIsCCAgAAh+QQBDAABACwAAAAABAAEAIEelloAAAAAAAAAAAAICQABCBxIsCCAgAA7",
                Base64.DEFAULT
            ))
            val cancelled = stageBackground(context, Uri.fromFile(gif))
            assertEquals(ThemeAppearance.DARK, cancelled.appearance)
            assertTrue(cancelled.palette != ThemePalette.SLATE)
            cancelled.file.delete()
            assertArrayEquals(png.readBytes(), stored.readBytes())
            val second = applyStagedBackground(context, stageBackground(context, Uri.fromFile(gif)).file)
            assertTrue(first != second)
            assertTrue(loadBackgroundImage(context, stored, moving = false) is BitmapDrawable)
            val moving = loadBackgroundImage(context, stored, moving = true)
            if (Build.VERSION.SDK_INT >= 28) assertTrue(moving is Animatable)
            else assertTrue(moving is BitmapDrawable)

            val invalid = File(directory, "invalid.png").apply { writeText("invalid image") }
            val failedImport = runCatching { stageBackground(context, Uri.fromFile(invalid)) }
            assertTrue(failedImport.exceptionOrNull() is IOException)
            assertArrayEquals(gif.readBytes(), stored.readBytes())
            assertEquals(4, directory.listFiles()?.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun movingKeepsTheStoredMotionValueAndArtworkPersists() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("custom_background_test", 0)
        try {
            store.edit().putString("theme_background_motion", "ANIMATED").commit()
            assertEquals("Moving", ThemePreferences.load(store).motion.label)
            val theme = ThemePreferences(motion = BackgroundMotion.ANIMATED,
                artwork = BackgroundArtwork.IMPORTED, importedVersion = "test")
            theme.save(store)
            assertEquals(theme, ThemePreferences.load(store))
        } finally {
            context.deleteSharedPreferences("custom_background_test")
        }
    }
}
