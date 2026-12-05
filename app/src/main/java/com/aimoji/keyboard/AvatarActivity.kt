package com.aimoji.keyboard


import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity


// Animated avatar studio: pick YOUR photo → creates dark-tone sticker pack + bounce animation.
// Fully on-device. True 3D rigging (like Bitmoji) needs a licensed SDK — this gives you
// photo-based animated stickers you can use TODAY in any chat app.
class AvatarActivity : Activity() {


    private var photo: Bitmap? = null
    private lateinit var preview: ImageView
    private lateinit var animView: ImageView


    private val pick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        val bmp = MediaStore.Images.Media.getBitmap(contentResolver, uri)
        photo = bmp
        preview.setImageBitmap(circleCrop(bmp))
        makeStickers(bmp)
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 32) }
        root.addView(TextView(this).apply { text = "🤠 Kuntry Avatar Studio"; textSize = 22f })
        root.addView(TextView(this).apply { text = "1. Pick a photo of YOU\n2. We make dark-tone stickers + animated bounce\n3. Tap any sticker to copy & paste anywhere"; textSize = 13f })
        val btn = Button(this).apply { text = "📸 Pick your photo" }
        btn.setOnClickListener { pick.launch("image/*") }
