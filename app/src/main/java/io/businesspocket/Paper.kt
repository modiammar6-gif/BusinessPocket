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
internal data class ReceiptRow(val label:String,val qty:String="",val price:String="",val amount:String="")
internal class Receipt(b:JSONObject,private val e:JSONObject,check:Boolean=false){
 private val supplier=e.getString("type")=="Supplier"
 private val archive=e.getString("type")=="Invoice"
 private val total=e.getLong("amount")
 private val name=b.getString("name")
 private val number=e.getInt("id").toString().padStart(6,'0')
 val title=when{check->"Non-negotiable check";supplier->"Supplier payment receipt";archive->"Archived invoice";else->"Sales receipt"}
 val filename=title.replace(" ","-")+"-"+number
 private val products=e.optJSONArray("products")
 private val ink=Color.rgb(17,48,51)
 private val green=Color.rgb(0,104,86)
 private val muted=Color.rgb(77,102,105)
 private val wash=Color.rgb(232,246,241)
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private fun wrap(value:String,width:Float,size:Float):List<String>{
  paint.textSize=size
  paint.isFakeBoldText=true
  return buildList{
   for(line in value.lines()){
    var rest=line.trim()
    while(rest.isNotEmpty()){
     val fit=paint.breakText(rest,true,width,null).coerceAtLeast(1)
     val space=rest.lastIndexOf(' ',fit)
     val end=if(fit<rest.length&&space>0)space else fit
     add(rest.take(end))
     rest=rest.drop(end).trimStart()
    }
   }
  }
 }
 val rows=buildList<ReceiptRow>{
  if(products!=null){
   if(supplier){
    wrap("Paid to · "+e.getString("label"),490f,12f).forEach{add(ReceiptRow(it))}
    if(e.optString("memo").isNotBlank())wrap(e.getString("memo"),490f,12f).forEach{add(ReceiptRow(it))}
   }
   for(x in products.rows()){
    val q=x.getInt("qty")
    val price=x.getLong("unit")
    wrap(x.getString("name"),185f,12f).forEachIndexed{i,line->
     add(if(i==0)ReceiptRow(line,q.toString(),money(price),money(q*price)) else ReceiptRow(line))
    }
   }
  }else{
   wrap(e.getString("label"),490f,12f).forEach{add(ReceiptRow(it))}
   if(supplier&&e.optString("memo").isNotBlank())
    wrap("Payment for · "+e.getString("memo"),490f,12f).forEach{add(ReceiptRow(it))}
  }
 }
 val pages=rows.chunked(13).ifEmpty{listOf(emptyList())}
 private val footer=when{
  check->"NON-NEGOTIABLE   /   RECORD ONLY   /   NO BANK VALUE"
  supplier->"Payment recorded by the payer · Keep for your records"
  archive->if(e.has("paid"))"Paid "+date(e.getLong("paid")) else "Due on receipt"
  else->"Thank you for your purchase"
 }
 fun draw(c:android.graphics.Canvas,index:Int){
  fun text(v:String,x:Float,y:Float,size:Float=12f,color:Int=ink,bold:Boolean=false,right:Boolean=false,max:Float=510f){
   paint.apply{
    textSize=size;this.color=color;isFakeBoldText=bold
    textAlign=if(right)Paint.Align.RIGHT else Paint.Align.LEFT
    val width=measureText(v)
    if(width>max)textSize*=max/width
   }
   c.drawText(v,x,y,paint)
  }
  fun rule(y:Float){paint.color=Color.rgb(208,224,220);paint.strokeWidth=1f;c.drawLine(42f,y,553f,y,paint)}
  c.drawColor(Color.WHITE)
  paint.color=green
  c.drawRoundRect(42f,40f,84f,46f,3f,3f,paint)
  text(title.uppercase(java.util.Locale.ROOT),42f,70f,12f,green,true)
  text("#"+number,553f,70f,13f,ink,true,true)
  text(name,42f,108f,24f,ink,true)
  text(date(e.getLong("time")),42f,135f,11f,muted)
  text(if(supplier)"OUTGOING  /  SEK" else if(archive)"INVOICE  /  SEK" else "CASH  /  SEK",553f,135f,11f,green,true,true)
  rule(151f)
  text(if(supplier&&products!=null)"RECEIVED" else if(supplier)"PAID TO" else if(products==null)"DETAILS" else "ITEM",42f,178f,10f,muted,true)
  if(products!=null){
   text("QTY",273f,178f,10f,muted,true,true)
   text("UNIT PRICE",401f,178f,10f,muted,true,true)
   text("AMOUNT",553f,178f,10f,muted,true,true)
  }
  var y=207f
  pages[index].forEach{r->
   text(r.label,42f,y,12f,ink,supplier,max=if(r.qty.isEmpty())500f else 188f)
   text(r.qty,273f,y,right=true,max=39f)
   text(r.price,401f,y,right=true,max=120f)
   text(r.amount,553f,y,bold=true,right=true,max=145f)
   y+=25f
  }
  if(index==pages.lastIndex){
   paint.color=wash
   c.drawRoundRect(42f,y-4,553f,y+56,10f,10f,paint)
   text(if(archive)"Invoice total" else "Total paid",58f,y+32,15f,green,true)
   text(money(total),537f,y+33,21f,green,true,true,315f)
   y+=83f
   if(e.has("tendered")){
    val cash=e.getLong("tendered")
    text("Cash received",42f,y,color=muted)
    text(money(cash),553f,y,right=true)
    y+=22
    text("Change",42f,y,color=muted)
    text(money(cash-total),553f,y,right=true)
    y+=22
   }
   if(e.optString("signature").isNotBlank()){
    val bytes=Base64.decode(e.getString("signature"),0)
    BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.let{
     c.drawBitmap(it,null,RectF(42f,y,262f,y+66),null)
     text("Signature",42f,y+82,10f,muted)
    }
   }
  }else text("Continued on next page",42f,y,color=muted)
  rule(765f)
  text(footer,42f,790f,11f,green,true,max=410f)
  text("${index+1} / ${pages.size}",553f,790f,11f,muted,right=true)
 }
}
fun printBook(context:Context,b:JSONObject,e:JSONObject,check:Boolean=false){
 val receipt=Receipt(b,e,check)
 (context.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(receipt.filename,object:PrintDocumentAdapter(){
  override fun onLayout(old:PrintAttributes?,new:PrintAttributes,signal:CancellationSignal,cb:LayoutResultCallback,extras:Bundle?){
   cb.onLayoutFinished(PrintDocumentInfo.Builder(receipt.filename+".pdf").setPageCount(receipt.pages.size).build(),true)
  }
  override fun onWrite(ranges:Array<out PageRange>,dest:ParcelFileDescriptor,signal:CancellationSignal,cb:WriteResultCallback){
   try{
    val doc=PdfDocument()
    try{
     val written=mutableListOf<PageRange>()
     for(i in receipt.pages.indices){
      if(signal.isCanceled){cb.onWriteCancelled();return}
      if(ranges.none{i in it.start..it.end})continue
      val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create())
      try{receipt.draw(page.canvas,i)}finally{doc.finishPage(page)}
      written.add(PageRange(i,i))
     }
     FileOutputStream(dest.fileDescriptor).use{doc.writeTo(it)}
     cb.onWriteFinished(written.toTypedArray())
    }finally{doc.close()}
   }catch(ex:Exception){cb.onWriteFailed(ex.message)}
  }
 },PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
}
