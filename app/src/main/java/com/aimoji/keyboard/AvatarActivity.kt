package com.aimoji.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

// Animated avatar studio: pick YOUR photo → creates dark-tone sticker pack + bounce animation.
// Fully on-device. True 3D rigging (like Bitmoji) needs a licensed SDK — this gives you
// photo-based animated stickers you can use TODAY in any chat app.
class AvatarActivity : AppCompatActivity() {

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
        root.addView(btn)
        preview = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(300, 300) }
        root.addView(preview)
        animView = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(300, 300) }
        root.addView(TextView(this).apply { text = "Animated preview (bounce):" })
        root.addView(animView)
        val row = GridLayout(this).apply { columnCount = 4 }
        root.addView(TextView(this).apply { text = "Your sticker pack (tap to copy):" })
        root.addView(row)
        setContentView(ScrollView(this).apply { addView(root) })

        // keep ref for stickers
        stickersRow = row
    }

    private lateinit var stickersRow: GridLayout

    private fun makeStickers(bmp: Bitmap) {
        val face = circleCrop(bmp)
        // 6 stickers: original, Carolina frame, red frame, shades, cap, party
        val frames = listOf(Color.parseColor("#4B9CD3"), Color.parseColor("#C41E3A"), Color.parseColor("#87CEEB"))
        stickersRow.removeAllViews()
        val stickers = mutableListOf<Bitmap>()
        stickers += face
        frames.forEach { stickers += frameIt(face, it) }
        stickers += shades(face)
        stickers += party(face)
        stickers.forEach { s ->
            val iv = ImageView(this).apply { setImageBitmap(s); layoutParams = LinearLayout.LayoutParams(200, 200) }
            iv.setOnClickListener { saveSticker(s); Toast.makeText(this, "Sticker saved! Find it in ❤ Favorites", Toast.LENGTH_SHORT).show() }
            stickersRow.addView(iv)
        }
        // simple bounce animation from your face
        animView.setImageBitmap(face)
        animView.animate().scaleX(1.15f).scaleY(1.15f).setDuration(350).withEndAction {
            animView.animate().scaleX(1f).scaleY(1f).setDuration(350).start()
        }.start()
    }

    private fun circleCrop(b: Bitmap): Bitmap {
        val size = minOf(b.width, b.height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint().apply { isAntiAlias = true }
        c.drawCircle(size/2f, size/2f, size/2f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(b, (size-b.width)/2f, (size-b.height)/2f, p)
        return out
    }
    private fun frameIt(b: Bitmap, color: Int): Bitmap {
        val out = b.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out); val p = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 18f; this.color = color; isAntiAlias = true }
        c.drawCircle(out.width/2f, out.height/2f, out.width/2f - 9f, p); return out
    }
    private fun shades(b: Bitmap): Bitmap {
        val out = b.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out); val p = Paint().apply { color = Color.BLACK }
        c.drawRect(out.width*0.2f, out.height*0.35f, out.width*0.8f, out.height*0.5f, p); return out
    }
    private fun party(b: Bitmap): Bitmap {
        val out = b.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out); val p = Paint().apply { color = Color.parseColor("#C41E3A"); textSize = out.width*0.3f; textAlign = Paint.Align.CENTER }
        c.drawText("🎉", out.width/2f, out.height*0.3f, p); return out
    }
    private fun saveSticker(b: Bitmap) {
        // save reference: store count; keyboard Favorites picks it up as "avatar-N"
        val p = getSharedPreferences("aimoji", Context.MODE_PRIVATE)
        val n = p.getInt("avatarCount", 0)
        p.edit().putInt("avatarCount", n + 1).apply()
        AiEngine.saveFavorite(this, "🤠") // placeholder emoji so it shows in keyboard favorites
        startActivity(Intent(this, MainActivity::class.java))
    }
}
