package app.grapheneos.setupwizard.view.activity

import android.os.Bundle
import android.view.View
import android.widget.Toast
import app.grapheneos.setupwizard.R
import app.grapheneos.setupwizard.action.BundledApp
import app.grapheneos.setupwizard.action.BundledAppsHelper
import app.grapheneos.setupwizard.action.SetupWizard
import app.grapheneos.setupwizard.utils.hapticClick
import app.grapheneos.setupwizard.utils.hapticConfirm
import app.grapheneos.setupwizard.utils.hapticToggle
import com.google.android.setupdesign.GlifRecyclerLayout
import com.google.android.setupdesign.items.Item
import com.google.android.setupdesign.items.ItemGroup
import com.google.android.setupdesign.items.RecyclerItemAdapter
import com.google.android.setupdesign.items.SwitchItem

class OptionalAppsActivity : SetupWizardActivity(
    R.layout.activity_optional_apps,
    R.drawable.ic_apps_glif,
    R.string.optional_apps_title,
    R.string.optional_apps_desc
) {
    private lateinit var availableApps: List<BundledApp>
    private val switchMap = LinkedHashMap<BundledApp, SwitchItem>()
    private lateinit var deleteItem: Item
    private var installing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        availableApps = BundledAppsHelper.getAvailableApps()
        if (availableApps.isEmpty()) {
            superOnCreateAtBaseClass(savedInstanceState)
            finish()
            SetupWizard.next(this)
            return
        }
        super.onCreate(savedInstanceState)
    }

    override fun bindViews() {
        val layout = requireViewById<GlifRecyclerLayout>(R.id.glif_layout)
        val itemGroup = ItemGroup()

        availableApps.forEach { app ->
            val switchItem = SwitchItem().apply {
                id = View.generateViewId()
                title = app.title
                summary = app.summary
                icon = app.icon
                isChecked = false
            }
            switchMap[app] = switchItem
            itemGroup.addChild(switchItem)
        }

        deleteItem = Item().apply {
            id = View.generateViewId()
            title = getString(R.string.delete_apps_from_downloads)
        }
        itemGroup.addChild(deleteItem)

        val adapter = RecyclerItemAdapter(itemGroup)
        adapter.setOnItemSelectedListener { item ->
            if (installing) return@setOnItemSelectedListener
            if (item is SwitchItem) {
                item.toggle(findViewById(item.viewId))
            } else if (item === deleteItem) {
                window.decorView.hapticClick()
                BundledAppsHelper.deleteFromDownloadsAsync()
                Toast.makeText(this, R.string.apps_deleted_from_downloads, Toast.LENGTH_SHORT).show()
            }
        }
        layout.adapter = adapter
    }

    override fun setupActions() {
        switchMap.values.forEach { switchItem ->
            switchItem.setOnCheckedChangeListener { _, isChecked ->
                window.decorView.hapticToggle(isChecked)
            }
        }

        secondaryButton.setOnClickListener {
            if (installing) return@setOnClickListener
            it.hapticClick()
            BundledAppsHelper.deleteFromDownloadsAsync()
            SetupWizard.next(this)
        }

        primaryButton.setOnClickListener {
            if (installing) return@setOnClickListener
            it.hapticConfirm()
            val selected = switchMap.entries
                .filter { (_, sw) -> sw.isChecked }
                .map { (app, _) -> app }

            if (selected.isEmpty()) {
                SetupWizard.next(this)
                return@setOnClickListener
            }

            installing = true
            primaryButton.isEnabled = false
            secondaryButton.isEnabled = false
            primaryButton.setText(this, R.string.installing_apps)

            Thread {
                selected.forEach { app ->
                    BundledAppsHelper.installBlocking(this, app)
                }
                runOnUiThread {
                    SetupWizard.next(this)
                }
            }.start()
        }
    }
}
