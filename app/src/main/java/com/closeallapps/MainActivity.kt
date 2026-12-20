package com.closeallapps

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * The launcher icon. It shows no screen: if the accessibility switch is on, it asks
 * the service to clear Recents and closes itself; otherwise it opens the setup screen.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val service = ClearAllService.instance
        if (service != null) {
            finishAndRemoveTask()
            service.clearAll()
        } else {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
        }
    }
}
