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
