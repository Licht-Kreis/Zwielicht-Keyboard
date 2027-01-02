package com.metrowin.keyboard

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.settings.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    private val app get() = ApplicationProvider.getApplicationContext<KeyboardApp>()

    @Test fun allIconsRender() {
        val sheet = Bitmap.createBitmap(1040, 1510, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(18, 21, 28))
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        fun label(value: String, x: Int, y: Int, size: Float, ink: Int) {
            text.color = ink
            text.textSize = size
            canvas.drawText(value, x.toFloat(), y.toFloat(), text)
        }
        label("Zwielicht Keyboard", 520, 62, 40f, Color.WHITE)
        val blue = Color.rgb(124, 210, 255)
        var y = 115
        for ((group, items) in launcherIcons.groupBy { it.group }) {
            label(app.getString(group).uppercase(), 520, y, 21f, blue)
            y += 20
            for (row in items.chunked(6)) {
                for ((i, icon) in row.withIndex()) {
                    val x = 520 - (row.size - 1) * 83 + i * 166
                    val image = app.getDrawable(icon.image) as AdaptiveIconDrawable
                    assertNotNull(image.monochrome)
                    image.setBounds(x - 56, y, x + 56, y + 112)
                    image.draw(canvas)
                    label(app.getString(icon.title), x, y + 141, 20f, Color.WHITE)
                }
                y += 166
            }
            y += 27
        }
        val file = File("build/showcase/Launcher-icons.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet.recycle()
    }

    @Test fun aliasesTargetSettingsAndOnlyOneIsEnabled() {
        val pm = app.packageManager
        val manager = LauncherIcons(app)
        assertEquals(34, launcherIcons.map { it.alias }.distinct().size)
        assertEquals(launcherIcons.first(), manager.current())
        for (icon in launcherIcons) {
            @Suppress("DEPRECATION") // Robolectric 4.14 implements the integer flags overload.
            val info = pm.getActivityInfo(ComponentName(app.packageName, icon.alias),
                PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals(SettingsActivity::class.java.name, info.targetActivity)
            assertEquals(icon.image, info.icon)
        }
        for (target in listOf(launcherIcons[2], launcherIcons.last(), launcherIcons.first())) {
            assertTrue(manager.select(target))
            assertEquals(target, manager.current())
            val active = launcherIcons.filter {
                when (pm.getComponentEnabledSetting(ComponentName(app.packageName, it.alias))) {
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> it == launcherIcons.first()
                    else -> pm.getComponentEnabledSetting(ComponentName(app.packageName, it.alias)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                }
            }
            assertEquals(listOf(target), active)
            assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                pm.getComponentEnabledSetting(ComponentName(app, SettingsActivity::class.java)))
        }
    }

    @Test fun cancelLeavesTheOriginalChoice() {
        app.prefs.sp.edit().putBoolean(K.ONBOARDING_DONE, true).commit()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val picker = IconPicker()
        picker.showNow(controller.get().supportFragmentManager, "testIcons")
        val dialog = picker.requireDialog() as AlertDialog
        val label = launcherIcons.last().description(app)
        fun find(v: View): View? {
            if (v.contentDescription == label) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i))?.let { return it }
            return null
        }
        assertTrue(find(dialog.window!!.decorView)!!.performClick())
        dialog.cancel()
        assertEquals(launcherIcons.first(), LauncherIcons(app).current())
        controller.pause().stop().destroy()
    }
}
