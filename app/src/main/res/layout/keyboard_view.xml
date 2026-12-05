package com.aimoji.keyboard
import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.*
class AimojiIME:InputMethodService(){
override fun onCreateInputView():View{
val w=LinearLayout(this)
w.orientation=1
val a=Button(this)
a.text="Kuntry"
a.setOnClickListener{currentInputConnection?.commitText("Kuntry ",1)}
w.addView(a)
val b=Button(this)
b.text="Hi"
b.setOnClickListener{currentInputConnection?.commitText("Hi ",1)}
w.addView(b)
return w}}
