package com.metrowin.keyboard.settings

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.metrowin.keyboard.KeyboardApp
import com.metrowin.keyboard.R

/** The settings: a pivot home page (see [HomeFragment]) and, under it, one preference fragment per screen under a big light title like a Windows Phone page. */
class SettingsActivity : SurfaceActivity(), PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {
    private var titleView: TextView? = null
    private var titleAnim: android.animation.Animator? = null
    private var titleText = ""        // what the big title says now (the header begins with the name of the app)
    private var titleDepth = 0
    private var titleReady = false     // the first change (the home page hiding it) is not animated: the whole screen is turning in

    private var bar: LinearLayout? = null
    private var appearance = ""
    private fun appearanceKey(): String {
        val p = KeyboardApp.of(this).prefs
        return listOf(p.themeStyle, p.themeMode, p.customAccent, p.dynamicColor, p.sp.contains(com.metrowin.keyboard.K.ACCENT_INDEX),
            p.accentIndex, p.oledBlack, p.highContrast, p.imageBackground, p.pictureAccent, p.usePictureAccent,
            if (p.themeMode == "schedule") com.metrowin.keyboard.theme.KeyboardTheme.inDarkHours(p.darkFrom, p.darkTo) else null).joinToString()
    }

    private val refresh = Runnable {
        if (!isFinishing && !isDestroyed && appearance != appearanceKey()) recreate()
    }
    private var backdropMode: com.metrowin.keyboard.theme.BackdropMode? = null

    private fun updateBackdrop() {
        val current = KeyboardApp.of(this).prefs.settingsBackdrop
        if (current != backdropMode) {
            backdropMode = current
            MetroUi.applyBackdrop(findViewById(R.id.settings_root))
        }
    }

    private val changes = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == com.metrowin.keyboard.K.SETTINGS_BACKDROP || key == null) updateBackdrop()
        if (appearance != appearanceKey()) {
            window.decorView.removeCallbacks(refresh)
            window.decorView.postDelayed(refresh, 90)
        }
    }

    override fun onStart() {
        super.onStart()
        KeyboardApp.of(this).prefs.sp.registerOnSharedPreferenceChangeListener(changes)
        updateBackdrop()
        if (appearance != appearanceKey()) window.decorView.post(refresh)
    }

    override fun onStop() {
        KeyboardApp.of(this).prefs.sp.unregisterOnSharedPreferenceChangeListener(changes)
        window.decorView.removeCallbacks(refresh)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appearance = appearanceKey()
        setContentView(R.layout.activity_settings)
        val root = findViewById<LinearLayout>(R.id.settings_root)
        MetroUi.applyInsets(root)
        backdropMode = KeyboardApp.of(this).prefs.settingsBackdrop
        val header = MetroUi.header(this, getString(R.string.app_name))
        bar = header
        titleView = header.findViewById(R.id.header_title)
        titleText = getString(R.string.app_name).lowercase()
        root.addView(header, 0)
        // A page that turns about a hinge outside its own edge swings past its container: nothing may clip it.
        root.clipChildren = false
        findViewById<android.view.ViewGroup>(R.id.settings_container).clipChildren = false
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction().replace(R.id.settings_container, HomeFragment()).commit()
            // The first time, a guided set-up comes first.
            if (!KeyboardApp.of(this).prefs.onboardingDone) startActivity(Intent(this, OnboardingActivity::class.java))
            // The settings open with the page turn of Windows Phone.
            Turnstile.playIn(this, root)
        }
    }

    override fun onTitleChanged(title: CharSequence?, color: Int) {
        super.onTitleChanged(title, color)
        val v = titleView ?: return
        if (palette.fluent) {
            bar?.visibility = if (title.isNullOrEmpty()) android.view.View.GONE else android.view.View.VISIBLE
            v.text = title
            return
        }
        val text = if (title.isNullOrEmpty()) "" else title.toString().lowercase()
        if (text == titleText) return
        titleText = text
        // After the transaction that changed it has finished, so that the depth of the back stack says which way the user went.
        v.post {
            val depth = supportFragmentManager.backStackEntryCount
            val forward = depth >= titleDepth
            titleDepth = depth
            // The home page draws its own titles (the pivot), so the big one is only for the screens under it.
            val first = !titleReady
            titleReady = true
            titleAnim = Turnstile.title(this, v, forward && !first, text, titleAnim, animate = !first) {
                v.text = text
                v.visibility = if (text.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
            }
        }
    }

    override fun onPreferenceStartFragment(caller: PreferenceFragmentCompat, pref: Preference): Boolean {
        val name = pref.fragment ?: return false
        Navigation.open(supportFragmentManager, name, this)
        return true
    }
}
