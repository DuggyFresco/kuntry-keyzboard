package com.aimoji.keyboard
import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.*
class AimojiIME:InputMethodService(){var u=false
lateinit var k:LinearLayout
lateinit var g:GridView
var m=false
fun d(v:Int)=(v*resources.displayMetrics.density).toInt()
fun t(s:String){try{val x=if(u)s.uppercase()else s
currentInputConnection?.commitText(x,1)
if(u){u=false;q()}}catch(ex:Exception){}}
fun r(c:List<String>){val w=LinearLayout(this)
w.orientation=LinearLayout.HORIZONTAL
for(x in c){val b=Button(this)
b.text=if(u)x.uppercase()else x
val l=LinearLayout.LayoutParams(0,d(58),1f)
l.setMargins(3,3,3,3)
b.layoutParams=l
b.textSize=18f
try{b.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
b.setOnClickListener{t(x)}
w.addView(b)}
k.addView(w)}
fun q(){try{k.removeAllViews()
for(s in listOf("qwertyuiop","asdfghjkl","zxcvbnm"))r(s.map{it.toString()})}catch(ex:Exception){}}
fun e(){
try{
val l=ThemeConfig.pinnedTop10
g.adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,l)
g.setOnItemClickListener{_,_,p,_->
try{currentInputConnection?.commitText(l[p],1)}catch(ex:Exception){}
}
}catch(ex:Exception){}
}
fun o(){try{m=!m
k.visibility=if(m)View.GONE else View.VISIBLE
g.visibility=if(m)View.VISIBLE else View.GONE}catch(ex:Exception){}}

k=v.findViewById(R.id.keysContainer)
g=v.findViewById(R.id.emojiGrid)
try{v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)}catch(ex:Exception){}
q()
e()
val be=v.findViewById<Button>(R.id.btnEmoji)
be.text="\uD83D\uDE00"
try{be.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
be.setOnClickListener{o()}
val bs=v.findViewById<Button>(R.id.btnShift)
bs.text="\u21E7"
try{bs.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bs.setOnClickListener{u=!u;q()}
val bp=v.findViewById<Button>(R.id.btnSpace)
try{bp.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bp.setOnClickListener{t(" ")}
val gz=v.findViewById<Button>(R.id.btnGear)
try{gz.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
gz.setOnClickListener{try{val i=android.content.Intent(this,MainActivity::class.java)
i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
startActivity(i)}catch(ex:Exception){}}
val bd=v.findViewById<Button>(R.id.btnDelete)
bd.text="\u232B"
try{bd.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bd.setOnClickListener{try{currentInputConnection?.deleteSurroundingText(1,0)}catch(ex:Exception){}}
val br=v.findViewById<Button>(R.id.btnReturn)
br.text="\u23CE"
try{br.setBackgroundResource(R.drawable.key_action_bg)}catch(ex:Exception){}
br.setOnClickListener{try{currentInputConnection?.commitText("\n",1)}catch(ex:Exception){}}
return v}}

k=v.findViewById(R.id.keysContainer)
g=v.findViewById(R.id.emojiGrid)
try{v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)}catch(ex:Exception){}
q()
e()
val be=v.findViewById<Button>(R.id.btnEmoji)
be.text="\uD83D\uDE00"
try{be.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
be.setOnClickListener{o()}
val bs=v.findViewById<Button>(R.id.btnShift)
bs.text="\u21E7"
try{bs.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bs.setOnClickListener{u=!u;q()}
val bp=v.findViewById<Button>(R.id.btnSpace)
try{bp.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bp.setOnClickListener{t(" ")}
val gz=v.findViewById<Button>(R.id.btnGear)
try{gz.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
gz.setOnClickListener{try{val i=android.content.Intent(this,MainActivity::class.java)
i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
startActivity(i)}catch(ex:Exception){}}
val bd=v.findViewById<Button>(R.id.btnDelete)
bd.text="\u232B"
try{bd.setBackgroundResource(R.drawable.key_bg)}catch(ex:Exception){}
bd.setOnClickListener{try{currentInputConnection?.deleteSurroundingText(1,0)}catch(ex:Exception){}}
val br=v.findViewById<Button>(R.id.btnReturn)
br.text="\u23CE"
try{br.setBackgroundResource(R.drawable.key_action_bg)}catch(ex:Exception){}
br.setOnClickListener{try{currentInputConnection?.commitText("\n",1)}catch(ex:Exception){}}
return v}}
