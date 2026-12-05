package com.aimoji.keyboard

import android.app.Activity
import android.os.Bundle
import android.widget.*

class AvatarActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,48,32,32) }
        root.addView(TextView(this).apply { text = "Avatar Studio coming back tomorrow"; textSize = 20f })
        setContentView(root)
    }
}
