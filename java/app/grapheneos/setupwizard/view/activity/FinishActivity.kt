package app.grapheneos.setupwizard.view.activity

import android.view.View
import android.widget.CheckBox
import android.widget.TextView
import app.grapheneos.setupwizard.R
import app.grapheneos.setupwizard.action.FinishActions
import app.grapheneos.setupwizard.action.SetupWizard.isPrimaryUser
import app.grapheneos.setupwizard.data.FinishData
import app.grapheneos.setupwizard.data.FinishData.disableOemUnlockingVisible
import app.grapheneos.setupwizard.utils.hapticConfirm
import app.grapheneos.setupwizard.utils.hapticToggle

class FinishActivity : SetupWizardActivity(R.layout.activity_finish) {
    private lateinit var finishDescription: TextView
    private lateinit var disableOemUnlockingContainer: View
    private lateinit var disableOemUnlocking: CheckBox
    private lateinit var startButton: View

    override fun bindViews() {
        finishDescription = requireViewById(R.id.finish_description)
        disableOemUnlockingContainer = requireViewById(R.id.disable_oem_unlocking_container)
        disableOemUnlocking = requireViewById(R.id.disable_oem_unlocking)
        startButton = requireViewById(R.id.start_button)

        finishDescription.setText(
            if (isPrimaryUser) R.string.device_setup_done_desc else R.string.profile_setup_done_desc
        )

        if (disableOemUnlockingVisible) {
            disableOemUnlocking.isChecked = FinishData.disableOemUnlockingChecked
            FinishData.oemUnlockingEnabled.observe(this) {
                disableOemUnlockingContainer.visibility = if (it) View.VISIBLE else View.GONE
            }
        } else {
            disableOemUnlockingContainer.visibility = View.GONE
            disableOemUnlocking.isChecked = false
        }
    }

    override fun setupActions() {
        disableOemUnlockingContainer.setOnClickListener {
            disableOemUnlocking.isChecked = !disableOemUnlocking.isChecked
            disableOemUnlocking.hapticToggle(disableOemUnlocking.isChecked)
        }
        startButton.setOnClickListener {
            it.hapticConfirm()
            val disableOemUnlocking = disableOemUnlockingVisible && disableOemUnlocking.isChecked
            FinishActions.finish(this, disableOemUnlocking)
        }
    }
}
