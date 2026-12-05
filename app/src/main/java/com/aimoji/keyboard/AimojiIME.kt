package com.aimoji.keyboard
import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.*
class AimojiIME:InputMethodService(){var u=false
lateinit var k:LinearLayout
lateinit var e:GridView
var m=false
fun d(v:Int)=(v*resources.displayMetrics.density).toInt()
fun t(s:String){try{val x=if(u)s.uppercase()else s
currentInputConnection?.commitText(x,1)
if(u){u=false;q()}}catch(e:Exception){}}
fun r(c:List<String>){val w=LinearLayout(this)
w.orientation=0
for(x in c){val b=Button(this)
b.text=if(u)x.uppercase()else x
val l=LinearLayout.LayoutParams(0,d(58),1f)
l.setMargins(3,3,3,3)
b.layoutParams=l
b.textSize=18f
try{b.setBackgroundResource(R.drawable.key_bg)}catch(e:Exception){}
b.setOnClickListener{t(x)}
w.addView(b)}
k.addView(w)}
fun q(){try{k.removeAllViews()
for(s in listOf("qwertyuiop","asdfghjkl","zxcvbnm"))r(s.map{it.toString()})}catch(e:Exception){}}
fun g(){try{val l=ThemeConfig.pinnedTop10
e.adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,l)
e.setOnItemClickListener{_,_,p,_->{try{currentInputConnection?.commitText(l[p],1)}catch(e:Exception){}}}catch(e:Exception){}}
fun o(){try{m=!m
k.visibility=if(m)View.GONE else View.VISIBLE
e.visibility=if(m)View.VISIBLE else View.GONE}catch(e:Exception){}}
override fun onCreateInputView():View{val v=layoutInflater.inflate(R.layout.keyboard_view,null)
k=v.findViewById(R.id.keysContainer)
e=v.findViewById(R.id.emojiGrid)
try{v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)}catch(e:Exception){}
q()
g()
v.findViewById<Button>(R.id.btnEmoji).setOnClickListener{o()}
v.findViewById<Button>(R.id.btnSpace).setOnClickListener{t(" ")}
v.findViewById<Button>(R.id.btnDelete).setOnClickListener{try{currentInputConnection?.deleteSurroundingText(1,0)}catch(e:Exception){}}
v.findViewById<Button>(R.id.btnReturn).setOnClickListener{try{currentInputConnection?.commitText("\n",1)}catch(e:Exception){}}
v.findViewById<Button>(R.id.btnShift).setOnClickListener{u=!u;q()}
return v}}
