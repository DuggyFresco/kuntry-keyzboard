package com.aimoji.keyboard
import android.app.Activity
import android.content.*
import android.os.Bundle
import android.widget.*
class FontsActivity:Activity(){
override fun onCreate(b:Bundle?){
super.onCreate(b)
val r=LinearLayout(this)
r.orientation=1
r.setPadding(32,48,32,32)
r.addView(TextView(this).apply{text="Kuntry Fonts";textSize=22f})
val e=EditText(this)
e.hint="Type here"
e.setText("Kuntry")
r.addView(e)
for(s in listOf("Bubble","Wide","Leet")){
val btn=Button(this)
btn.text=s
btn.setOnClickListener{
var t=e.text.toString()
if(s=="Bubble")t=t.map{it+"\u20E3"}.joinToString("")
if(s=="Wide")t=t.map{it+" "}.joinToString("")
if(s=="Leet")t=t.replace("a","4",true).replace("e","3",true)
(getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("f",t))
Toast.makeText(this,t,1).show()
}
r.addView(btn)}
val sw=Button(this)
sw.text="Switch to Kuntry Keyboard"
sw.setOnClickListener{(getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showInputMethodPicker()}
r.addView(sw)
setContentView(ScrollView(this).apply{addView(r)})}}

