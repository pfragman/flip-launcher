package com.pfragman.fliplauncher

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.ImageView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.wallpaper.SystemWallpaper
import com.pfragman.fliplauncher.wallpaper.WallpaperController
import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import com.pfragman.fliplauncher.wallpaper.WallpaperSource
import com.pfragman.fliplauncher.wallpaper.WallpaperWorker
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The wallpaper folder is only listed when that can change the picture, not on every return to home. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class WallpaperRelistTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val appContext: Context = instrumentation.targetContext.applicationContext
    private val settings = SettingsRepository(appContext)
    private val folder = CountingFolder().apply {
        attachInfo(appContext, ProviderInfo().apply { authority = AUTHORITY })
    }
    private lateinit var controller: WallpaperController

    @Before
    fun setUp() {
        val tree = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "root")
        val current = DocumentsContract.buildDocumentUriUsingTree(tree, "a.jpg")
        settings.setWallpaperSource(WallpaperSource.Folder(tree))
        settings.setWallpaperOptions(WallpaperOptions(intervalMinutes = 15))
        settings.setWallpaperCurrent(current, System.currentTimeMillis())
        settings.setWallpaperUpcomingUri(DocumentsContract.buildDocumentUriUsingTree(tree, "b.jpg"))
        settings.setWallpaperAppliedKey(SystemWallpaper(appContext).keyFor(current, settings.getWallpaperOptions().fit))

        val context = object : ContextWrapper(appContext) {
            private val resolver = ContentResolver.wrap(folder)
            override fun getApplicationContext(): Context = this
            override fun getContentResolver(): ContentResolver = resolver
        }
        instrumentation.runOnMainSync { controller = WallpaperController(context, ImageView(appContext), settings) }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { controller.release() }
        settings.setWallpaperOptions(WallpaperOptions())
        settings.setWallpaperAppliedKey(null)
        LauncherUiTestHelper.resetWallpaper(appContext)
    }

    @Test
    fun comingBackWithNoChangeDue_doesNotListTheFolder() {
        repeat(3) { onMain { controller.start() } }
        assertEquals(0, folder.listings.get())
    }

    @Test
    fun comingBackWhenAChangeIsDue_listsTheFolder() {
        settings.setWallpaperCurrent(settings.getWallpaperCurrentUri()!!, System.currentTimeMillis() - 16 * 60_000L)
        onMain { controller.start() }
        assertTrue(folder.listings.get() > 0)
    }

    @Test
    fun changedSettings_listTheFolder() {
        onMain { controller.refresh(relist = true) }
        assertTrue(folder.listings.get() > 0)
    }

    /** Runs [action] on the main thread, then waits until the wallpaper thread has done the work it queued. */
    private fun onMain(action: () -> Unit) {
        instrumentation.runOnMainSync(action)
        val done = CountDownLatch(1)
        WallpaperWorker.execute { done.countDown() }
        assertTrue(done.await(5, TimeUnit.SECONDS))
    }

    /** An empty folder that counts how often it is listed. */
    private class CountingFolder : ContentProvider() {
        val listings = AtomicInteger()

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            listings.incrementAndGet()
            return MatrixCursor(projection ?: emptyArray())
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }

    private companion object {
        const val AUTHORITY = "com.pfragman.fliplauncher.test.wallpapers"
    }
}
