package app.grapheneos.setupwizard.utils

import android.view.HapticFeedbackConstants
import android.view.View

fun View.hapticClick() {
    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
}

fun View.hapticConfirm() {
    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
}

fun View.hapticToggle(isChecked: Boolean) {
    performHapticFeedback(
        if (isChecked) HapticFeedbackConstants.TOGGLE_ON
        else HapticFeedbackConstants.TOGGLE_OFF
    )
}
