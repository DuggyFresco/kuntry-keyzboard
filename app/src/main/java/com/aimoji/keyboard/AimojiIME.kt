package com.aimoji.keyboard
import android.inputmethodservice.InputMethodService
import android.view.View
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.widget.*
import androidx.core.graphics.toColorInt
class AimojiIME:InputMethodService(){
var up=false
lateinit var kc:LinearLayout
lateinit var eg:GridView
var em=false
fun dp(v:Int):Int{return (v*resources.displayMetrics.density).toInt()}
fun buzz(){try{
if(ThemeConfig.vibrateMs<=0)return
val v=getSystemService(VIBRATOR_SERVICE) as Vibrator
if(Build.VERSION.SDK_INT>=26){v.vibrate(VibrationEffect.createOneShot(ThemeConfig.vibrateMs,100))}
}catch(ex:Exception){}}
fun tp(s:String){try{
val x=if(up)s.uppercase()else s
currentInputConnection?.commitText(x,1)
if(up){up=false;bq()}
}catch(ex:Exception){}}
fun bq(){try{
kc.removeAllViews()
if(ThemeConfig.showNumberRow){ar("1234567890".map{it.toString()})}
ar("qwertyuiop".map{it.toString()})
ar("asdfghjkl".map{it.toString()})
ar("zxcvbnm".map{it.toString()})
}catch(ex:Exception){}}
fun ar(c:List<String>){
val w=LinearLayout(this)
w.orientation=LinearLayout.HORIZONTAL
for(x in c){
val b=Button(this)
b.text=if(up)x.uppercase()else x
val l=LinearLayout.LayoutParams(0,dp(58),1f)
l.setMargins(3,3,3,3)
b.layoutParams=l
b.textSize=18f
try{
b.setBackgroundColor(ThemeConfig.accentHex.toColorInt())
b.setTextColor(android.graphics.Color.BLACK)
}catch(ex:Exception){}
b.setOnClickListener{tp(x)}
w.addView(b)}
kc.addView(w)}
fun be(){
try{
val l=ThemeConfig.pinnedTop10
eg.adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,l)
val li=AdapterView.OnItemClickListener{_,_,pp,id->
try{currentInputConnection?.commitText(l[pp],1)}catch(ex:Exception){}}
neg.setOnItemClickListener(li)
}catch(ex:Exception){}}
fun tg(){try{
em=!em
if(em){kc.visibility=View.GONE
eg.visibility=View.VISIBLE}else{kc.visibility=View.VISIBLE
eg.visibility=View.GONE}
}catch(ex:Exception){}}

val v=layoutInflater.inflate(R.layout.keyboard_view,null)
kc=v.findViewById(R.id.keysContainer)
eg=v.findViewById(R.id.emojiGrid)
try{v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())}catch(ex:Exception){}
bq()
be()
v.findViewById<Button>(R.id.btnEmoji).setOnClickListener{tg()}
v.findViewById<Button>(R.id.btnSpace).setOnClickListener{tp(" ")}
v.findViewById<Button>(R.id.btnDelete).setOnClickListener{try{currentInputConnection?.deleteSurroundingText(1,0)}catch(ex:Exception){}}
v.findViewById<Button>(R.id.btnReturn).setOnClickListener{try{currentInputConnection?.commitText("\n",1)}catch(ex:Exception){}}
v.findViewById<Button>(R.id.btnShift).setOnClickListener{up=!up;bq()}
return v}}
