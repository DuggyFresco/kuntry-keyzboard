package com.aimoji.keyboard

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this)
        tv.text = "Kuntry Keyzboard works"
        tv.textSize = 24f
        tv.setPadding(48,100,48,48)
        setContentView(tv)
    }
}
