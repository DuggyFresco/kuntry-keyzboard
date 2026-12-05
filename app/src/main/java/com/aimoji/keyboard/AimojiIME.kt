package com.aimoji.keyboard
import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.*
class AimojiIME:InputMethodService(){var up=false
lateinit var kc:LinearLayout
lateinit var eg:GridView
var em=false
fun bg(v:View){try{v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)}catch(e:Exception){}}
fun mkRow(ch:List<String>){val r=LinearLayout(this)
r.orientation=0
for(c in ch){val b=Button(this)
b.text=if(up)c.uppercase()else c
val lp=LinearLayout.LayoutParams(0,dp(58),1f)
lp.setMargins(3,3,3,3)
b.layoutParams=lp
b.textSize=18f
try{b.setBackgroundResource(R.drawable.key_bg)}catch(e:Exception){}
b.setOnClickListener{tp(c)}
r.addView(b)}
kc.addView(r)}
fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
fun tp(s:String){try{val t=if(up)s.uppercase()else s
currentInputConnection?.commitText(t,1)
if(up){up=false;bq()}}catch(e:Exception){}}
fun bq(){try{kc.removeAllViews()
for(r in listOf("1234567890","qwertyuiop","asdfghjkl","zxcvbnm"))mkRow(r.map{it.toString()})}catch(e:Exception){}}
fun be(){try{val l=ThemeConfig.pinnedTop10
eg.adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,l)
eg.setOnItemClickListener{_,_,p,_->{try{currentInputConnection?.commitText(l[p],1)}catch(e:Exception){}}}catch(e:Exception){}}
fun tg(){try{em=!em
kc.visibility=if(em)View.GONE else View.VISIBLE
eg.visibility=if(em)View.VISIBLE else View.GONE}catch(e:Exception){}}
Goldy1958@gmail.comonCreateInputView():View{val v=layoutInflater.inflate(R.layout.keyboard_view,null)
kc=v.findViewById(R.id.keysContainer)
eg=v.findViewById(R.id.emojiGrid)
bg(v)
bq()
be()
v.findViewById<Button>(R.id.btnEmoji).setOnClickListener{tg()}
v.findViewById<Button>(R.id.btnSpace).setOnClickListener{tp(" ")}
v.findViewById<Button>(R.id.btnDelete).setOnClickListener{try{currentInputConnection?.deleteSurroundingText(1,0)}catch(e:Exception){}}
v.findViewById<Button>(R.id.btnReturn).setOnClickListener{try{currentInputConnection?.commitText("\n",1)}catch(e:Exception){}}
v.findViewById<Button>(R.id.btnShift).setOnClickListener{up=!up;bq()}
return v}}
