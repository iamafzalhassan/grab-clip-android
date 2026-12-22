package com.example.grabclip

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class ShareLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as GrabClipApplication).graph.sharedLinks.put(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        startActivity(MainActivity.launchIntent(this).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
