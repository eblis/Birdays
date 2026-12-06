package com.eblis.whenwasit.activities

import android.app.Activity
import android.os.Bundle
import com.eblis.whenwasit.ui.Extras

/**
 * Notifications and widgets created by earlier versions open this class; forwards them to
 * the person's details in [MainActivity]. Has no UI.
 */
class DetailActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recordId = intent.getLongExtra(Extras.RECORD_ID, 0).takeIf { it > 0 }
        startActivity(MainActivity.openPersonIntent(this, recordId))
        finish()
    }
}
