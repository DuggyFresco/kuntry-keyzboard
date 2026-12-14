package com.aimoji.keyboard
import android.app.Activity
import android.os.Bundle
import android.widget.*
class ColorsActivity:Activity(){
override fun onCreate(b:Bundle?){
super.onCreate(b)
val r=LinearLayout(this)
r.orientation=1
r.setPadding(32,48,32,32)
r.addView(TextView(this).apply{text="Kuntry Colors";textSize=22f})
r.addView(TextView(this).apply{text="Changes save to your keyboard.";textSize=13f})
val presets=listOf("Carolina #4B9CD3","Sky #87CEEB","Kuntry Red #C41E3A","Midnight #0A0A0A","Snow #EAF6FD")
for(p in presets){
val btn=Button(this)
btn.text=p
btn.setOnClickListener{
val hex=p.substringAfter("#")
ThemeConfig.accentHex="#"+hex
ThemeConfig.save(this)
Toast.makeText(this,p+" set - reopen keyboard",1).show()
}
r.addView(btn)}
setContentView(ScrollView(this).apply{addView(r)})}}

