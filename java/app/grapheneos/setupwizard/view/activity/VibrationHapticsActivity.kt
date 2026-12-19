package app.grapheneos.setupwizard.view.activity

import android.provider.Settings
import android.view.View
import app.grapheneos.setupwizard.R
import app.grapheneos.setupwizard.action.SetupWizard
import app.grapheneos.setupwizard.utils.hapticConfirm
import app.grapheneos.setupwizard.utils.hapticToggle
import com.google.android.setupdesign.GlifRecyclerLayout
import com.google.android.setupdesign.items.ItemGroup
import com.google.android.setupdesign.items.RecyclerItemAdapter
import com.google.android.setupdesign.items.SwitchItem

class VibrationHapticsActivity : SetupWizardActivity(
    R.layout.activity_vibration_haptics,
    R.drawable.ic_vibration_glif,
    R.string.sound_and_vibration,
    R.string.sound_and_vibration_desc
) {
    private lateinit var hapticFeedback: SwitchItem
    private lateinit var vibrateWhenRinging: SwitchItem
    private lateinit var chargingVibration: SwitchItem
    private lateinit var touchSounds: SwitchItem

    override fun bindViews() {
        val layout = requireViewById<GlifRecyclerLayout>(R.id.glif_layout)
        val itemGroup = ItemGroup()

        hapticFeedback = SwitchItem().apply {
            id = View.generateViewId()
            title = getString(R.string.haptic_feedback_title)
            summary = getString(R.string.haptic_feedback_desc)
            isChecked = getSystemInt(Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1
        }
        itemGroup.addChild(hapticFeedback)

        vibrateWhenRinging = SwitchItem().apply {
            id = View.generateViewId()
            title = getString(R.string.vibrate_when_ringing_title)
            summary = getString(R.string.vibrate_when_ringing_desc)
            isChecked = getSystemInt(Settings.System.VIBRATE_WHEN_RINGING, 0) == 1
        }
        itemGroup.addChild(vibrateWhenRinging)

        chargingVibration = SwitchItem().apply {
            id = View.generateViewId()
            title = getString(R.string.charging_vibration_title)
            summary = getString(R.string.charging_vibration_desc)
            isChecked = getSecureInt(Settings.Secure.CHARGING_VIBRATION_ENABLED, 1) == 1
        }
        itemGroup.addChild(chargingVibration)

        touchSounds = SwitchItem().apply {
            id = View.generateViewId()
            title = getString(R.string.touch_sounds_title)
            summary = getString(R.string.touch_sounds_desc)
            isChecked = getSystemInt(Settings.System.SOUND_EFFECTS_ENABLED, 0) == 1
        }
        itemGroup.addChild(touchSounds)

        val adapter = RecyclerItemAdapter(itemGroup)
        adapter.setOnItemSelectedListener { item ->
            if (item is SwitchItem) {
                item.toggle(findViewById(item.viewId))
            }
        }
        layout.adapter = adapter
    }

    override fun setupActions() {
        hapticFeedback.setOnCheckedChangeListener { _, isChecked ->
            Settings.System.putInt(
                contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                if (isChecked) 1 else 0
            )
            window.decorView.hapticToggle(isChecked)
        }

        vibrateWhenRinging.setOnCheckedChangeListener { _, isChecked ->
            Settings.System.putInt(
                contentResolver,
                Settings.System.VIBRATE_WHEN_RINGING,
                if (isChecked) 1 else 0
            )
            window.decorView.hapticToggle(isChecked)
        }

        chargingVibration.setOnCheckedChangeListener { _, isChecked ->
            Settings.Secure.putInt(
                contentResolver,
                Settings.Secure.CHARGING_VIBRATION_ENABLED,
                if (isChecked) 1 else 0
            )
            window.decorView.hapticToggle(isChecked)
        }

        touchSounds.setOnCheckedChangeListener { _, isChecked ->
            Settings.System.putInt(
                contentResolver,
                Settings.System.SOUND_EFFECTS_ENABLED,
                if (isChecked) 1 else 0
            )
            window.decorView.hapticToggle(isChecked)
        }

        primaryButton.setOnClickListener {
            it.hapticConfirm()
            SetupWizard.next(this)
        }
    }

    private fun getSystemInt(key: String, defaultValue: Int): Int {
        return Settings.System.getInt(contentResolver, key, defaultValue)
    }

    private fun getSecureInt(key: String, defaultValue: Int): Int {
        return Settings.Secure.getInt(contentResolver, key, defaultValue)
    }
}
