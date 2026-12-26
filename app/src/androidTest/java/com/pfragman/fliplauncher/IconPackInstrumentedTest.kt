package com.pfragman.fliplauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.icons.CustomIconPacks
import com.pfragman.fliplauncher.icons.IconOverride
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.ui.AppIconCache
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses the test APK itself as the icon pack: see its manifest, res/xml/appfilter.xml and drawables. */
@RunWith(AndroidJUnit4::class)
class IconPackInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val pack: String = instrumentation.context.packageName
    private val settings = IconSettings(context)
    private val launcher = LaunchableApp("flip-launcher", context.packageName, MainActivity::class.java.name)

    @Before
    @After
    fun resetIconSettings() {
        settings.packPackage = null
        settings.shapeOtherIcons = true
        settings.clearOverrides()
        AppIconCache.clear()
    }

    private fun otherApp(): LaunchableApp {
        return AppRepository().getLaunchableApps(context).first { it.packageName != context.packageName }
    }

    private fun centerOf(app: LaunchableApp): Int = AppIconCache.get(context, app, SIZE)!!.getPixel(SIZE / 2, SIZE / 2)

    private fun cornerOf(app: LaunchableApp): Int = AppIconCache.get(context, app, SIZE)!!.getPixel(1, 1)

    @Test
    fun installedPacks_includeTheTestPack_butNotTheLauncher() {
        val packs = IconPacks.installed(context).map { it.packageName }
        assertTrue(pack in packs)
        assertTrue(context.packageName !in packs)
    }

    @Test
    fun appfilter_isReadForInstalledAppsOnly() {
        val filter = IconPacks.filter(context, pack)!!
        assertEquals("pack_red", filter.drawableFor(launcher.componentKey))
        assertNull(filter.drawableFor("not.installed.app/not.installed.app.Main"))
        assertEquals(0.5f, filter.scale, 0f)
        assertEquals("pack_back", filter.backFor(launcher.componentKey))
    }

    @Test
    fun missingPack_hasNoFilter() {
        assertNull(IconPacks.filter(context, "no.such.icon.pack"))
    }

    @Test
    fun pickerList_comesFromDrawableXml_withoutMissingDrawables() {
        assertEquals(listOf("pack_red", "pack_blue"), IconPacks.drawableNames(context, pack))
    }

    @Test
    fun chosenPack_replacesTheIconItCovers() {
        assertNotEquals(Color.RED, centerOf(launcher))
        settings.packPackage = pack
        AppIconCache.clear()
        assertEquals(Color.RED, centerOf(launcher))
    }

    @Test
    fun uncoveredIcon_getsThePacksBackground_unlessTurnedOff() {
        val other = otherApp()
        settings.packPackage = pack
        AppIconCache.clear()
        assertEquals(Color.GREEN, cornerOf(other))

        settings.shapeOtherIcons = false
        AppIconCache.clear()
        assertNotEquals(Color.GREEN, cornerOf(other))
    }

    @Test
    fun pickedIcon_winsOverThePack_andWorksWithoutOne() {
        val other = otherApp()
        settings.setOverride(other.componentKey, IconOverride(pack, "pack_blue"))
        AppIconCache.evict(other)
        assertEquals(Color.BLUE, centerOf(other))
        assertEquals(1, settings.overrideCount())

        settings.packPackage = pack
        settings.setOverride(launcher.componentKey, IconOverride(pack, "pack_blue"))
        AppIconCache.clear()
        assertEquals(Color.BLUE, centerOf(launcher))

        settings.clearOverrides()
        AppIconCache.clear()
        assertEquals(Color.RED, centerOf(launcher))
    }

    @Test
    fun missingPack_fallsBackToTheAppsOwnIcon() {
        val own = centerOf(launcher)
        settings.packPackage = "no.such.icon.pack"
        settings.setOverride(launcher.componentKey, IconOverride("no.such.icon.pack", "x"))
        AppIconCache.clear()
        assertEquals(own, centerOf(launcher))
    }

    @Test
    fun builtInPacks_areListedFirst_andOfferTheirIcons() {
        val packs = IconPacks.installed(context).map { it.packageName }
        assertEquals(listOf(IconPacks.RETRO, IconPacks.RETRO_BUTTONS), packs.take(2))
        assertTrue(IconPacks.RETRO_BUTTONS !in IconPacks.forPicking(IconPacks.installed(context)).map { it.packageName })

        val names = IconPacks.drawableNames(context, IconPacks.RETRO)
        assertTrue(names.containsAll(listOf("retro_phone", "retro_browser", "retro_trash")))
        names.forEach { assertTrue(it, IconPacks.loadIcon(context, IconPacks.RETRO, it, SIZE) != null) }
        (1..31).forEach { assertTrue(IconPacks.loadIcon(context, IconPacks.RETRO, "retro_calendar_$it", SIZE) != null) }
    }

    @Test
    fun retro_drawsItsIconAtTheAskedSize_andLeavesOtherAppsAlone() {
        val own = centerOf(launcher)
        settings.packPackage = IconPacks.RETRO
        AppIconCache.clear()
        val icon = AppIconCache.get(context, launcher, 84)!!
        assertEquals(84, icon.width)
        // The retro computer has a black outline with clear corners around it.
        assertEquals(Color.TRANSPARENT, icon.getPixel(0, 0))
        assertNotEquals(own, centerOf(launcher))
        assertEquals("retro_computer", IconPacks.filter(context, IconPacks.RETRO)!!.drawableFor(launcher.componentKey))
        assertFalse(IconPacks.filter(context, IconPacks.RETRO)!!.shapesOtherIcons)
    }

    @Test
    fun retroButtons_putsEveryIconOnTheGreyButton() {
        settings.packPackage = IconPacks.RETRO_BUTTONS
        AppIconCache.clear()
        val button = Color.rgb(192, 192, 192)
        // Just inside the bevel, the button's face shows around the icon.
        assertEquals(button, AppIconCache.get(context, launcher, SIZE)!!.getPixel(5, 5))
        assertEquals(button, AppIconCache.get(context, unlistedApp(), SIZE)!!.getPixel(5, 5))

        settings.setOverride(launcher.componentKey, IconOverride(IconPacks.RETRO, "retro_trash"))
        AppIconCache.clear()
        assertEquals(button, AppIconCache.get(context, launcher, SIZE)!!.getPixel(5, 5))
    }

    /** An installed app the Retro pack has no icon for. */
    @Test
    fun ownPacks_canBeSeveral_areReplacedByName_andRemovedOneByOne() {
        assumeTrue("the emulator has packs of its own", CustomIconPacks.all(context).isEmpty())
        val ids = ArrayList<String>()
        try {
            ids += CustomIconPacks.import(context, zip(Color.RED), "Red")!!
            ids += CustomIconPacks.import(context, zip(Color.BLUE), "Blue")!!
            ids.forEach(IconPacks::customPackChanged)
            assertEquals(listOf("Red", "Blue"), CustomIconPacks.all(context).map { it.label })
            assertTrue(IconPacks.installed(context).map { it.packageName }.containsAll(ids))

            settings.packPackage = ids[0]
            assertEquals(Color.RED, centerOf(launcher))
            settings.packPackage = ids[1]
            AppIconCache.clear()
            assertEquals(Color.BLUE, centerOf(launcher))

            assertEquals(ids[0], CustomIconPacks.import(context, zip(Color.GREEN), "Red"))
            assertEquals(Color.GREEN, IconPacks.loadIcon(context, ids[0], context.packageName, SIZE)!!.getPixel(SIZE / 2, SIZE / 2))
            assertNull(CustomIconPacks.import(context, "not a zip".byteInputStream(), "Broken"))

            CustomIconPacks.remove(context, ids[0])
            assertEquals(listOf("Blue"), CustomIconPacks.all(context).map { it.label })
        } finally {
            ids.forEach { CustomIconPacks.remove(context, it) }
            ids.forEach(IconPacks::customPackChanged)
        }
    }

    /** A pack with one picture, for the launcher itself. */
    private fun zip(color: Int): InputStream {
        val picture = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use {
            it.putNextEntry(ZipEntry("icons/${context.packageName}.png"))
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
            it.closeEntry()
        }
        return bytes.toByteArray().inputStream()
    }

    private fun unlistedApp(): LaunchableApp {
        val filter = IconPacks.filter(context, IconPacks.RETRO_BUTTONS)!!
        return AppRepository().getLaunchableApps(context).first { filter.drawableFor(it.componentKey) == null }
    }

    companion object {
        private const val SIZE = 48
    }
}
