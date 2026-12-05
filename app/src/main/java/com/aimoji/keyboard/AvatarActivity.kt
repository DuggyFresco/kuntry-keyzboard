package com.aimoji.keyboard




import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity




// Animated avatar studio: pick YOUR photo → creates dark-tone sticker pack + bounce animation.
// Fully on-device. True 3D rigging (like Bitmoji) needs a licensed SDK — this gives you
// photo-based animated stickers you can use TODAY in any chat app.
class AvatarActivity : ComponentActivity() {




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
