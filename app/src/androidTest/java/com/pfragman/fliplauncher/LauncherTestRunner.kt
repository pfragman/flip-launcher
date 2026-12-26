package com.pfragman.fliplauncher

import androidx.test.runner.AndroidJUnitRunner
import com.pfragman.fliplauncher.setup.SetupStore

/** Tests run on a fresh install, where the first-start setup would cover home. SetupWizardTest starts it itself. */
class LauncherTestRunner : AndroidJUnitRunner() {
    override fun onStart() {
        SetupStore(targetContext).finish()
        super.onStart()
    }
}
