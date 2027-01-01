package io.businesspocket

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.*
import android.print.*
import android.util.Base64
import androidx.compose.runtime.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color as Ink
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.*

@Composable fun Signature(value:String,change:(String)->Unit){
 var frame by remember{mutableIntStateOf(0)}
 val bmp=remember(value){if(value.isBlank())Bitmap.createBitmap(800,240,Bitmap.Config.ARGB_8888) else
  Base64.decode(value,0).let{BitmapFactory.decodeByteArray(it,0,it.size).copy(Bitmap.Config.ARGB_8888,true)}}
 Text("Finger signature · optional")
 Canvas(wide.height(110.dp).background(Ink.White).pointerInput(bmp){
  val paint=Paint(1).apply{strokeWidth=4f;strokeCap=Paint.Cap.ROUND}
  detectDragGestures(onDragEnd={
   val bytes=ByteArrayOutputStream()
   bmp.compress(Bitmap.CompressFormat.PNG,100,bytes)
   change(encode(bytes.toByteArray()))
  }){event,_->
   event.consume()
   val a=event.previousPosition
   val b=event.position
   android.graphics.Canvas(bmp).drawLine(a.x*800/size.width,a.y*240/size.height,b.x*800/size.width,b.y*240/size.height,paint)
   frame++
  }
 }){frame;drawImage(bmp.asImageBitmap(),dstSize=androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt()))}
 TextButton({bmp.eraseColor(0);frame++;change("")}){Text("Clear signature")}
}
fun printBook(context:Context,b:JSONObject,e:JSONObject){
 val title=when(e.getString("type")){"Sale"->"Cash receipt";"Invoice"->"Invoice · due on receipt";else->"NON-NEGOTIABLE CHECK · RECORD ONLY"}
 val name="BusinessPocket-"+e.getInt("id")
 val lines=(b.getString("name")+"\n"+date(e.getLong("time"))+"\n"+e.getString("label")).lines().flatMap{it.chunked(46)}
 val pages=lines.chunked(23)
 (context.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(name,object:PrintDocumentAdapter(){
  override fun onLayout(old:PrintAttributes?,new:PrintAttributes,signal:CancellationSignal,cb:LayoutResultCallback,extras:Bundle?){
   cb.onLayoutFinished(PrintDocumentInfo.Builder("$name.pdf").setPageCount(pages.size).build(),true)
  }
  override fun onWrite(ranges:Array<out PageRange>,dest:ParcelFileDescriptor,signal:CancellationSignal,cb:WriteResultCallback){
   try{
    val doc=PdfDocument()
    try{
     val written=mutableListOf<PageRange>()
     pages.forEachIndexed{i,rows->
      if(ranges.any{i in it.start..it.end}){
       val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
       val p=Paint(1).apply{textSize=18f;isFakeBoldText=true}
       val c=page.canvas
       c.drawText(title+"  #"+e.getInt("id"),40f,60f,p)
       p.textSize=13f;p.isFakeBoldText=false
       rows.forEachIndexed{j,line->c.drawText(line,40f,108f+j*21,p)}
       if(i==pages.lastIndex){
        p.textSize=20f
        c.drawText(money(e.getLong("amount")),40f,630f,p)
        if(e.optString("signature").isNotBlank()){
         val bytes=Base64.decode(e.getString("signature"),0)
         c.drawBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.size),null,Rect(40,650,440,770),p)
        }
       }
       doc.finishPage(page);written.add(PageRange(i,i))
      }
     }
     if(signal.isCanceled){cb.onWriteCancelled();return}
     FileOutputStream(dest.fileDescriptor).use{doc.writeTo(it)}
     cb.onWriteFinished(written.toTypedArray())
    }finally{doc.close()}
   }catch(ex:Exception){cb.onWriteFailed(ex.message)}
  }
 },PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
}
