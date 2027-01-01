package io.businesspocket

import android.graphics.Bitmap
import android.graphics.Canvas
import org.json.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReceiptTest {
 private val shop=business("Linden Café")
 private fun record(type:String)=JSONObject().put("type",type).put("time",1798797600000L)
  .put("amount",13500).put("label","Nordic Roasters").put("id",42)
 private fun sample(receipt:Receipt){
  val bitmap=Bitmap.createBitmap(595,842,Bitmap.Config.ARGB_8888)
  receipt.draw(Canvas(bitmap),0)
  val dir=File("build/receipt-samples").apply{mkdirs()}
  File(dir,receipt.filename+".png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
  bitmap.recycle()
 }
 @Test fun supplierReceiptIsSeparateFromCheck(){
  val e=record("Supplier").put("memo","Coffee beans")
  val r=Receipt(shop,e)
  Assert.assertEquals("Supplier payment receipt",r.title)
  Assert.assertEquals("Nordic Roasters",r.rows.first().label)
  Assert.assertTrue(r.rows.last().label.contains("Coffee beans"))
  Assert.assertEquals("Non-negotiable check",Receipt(shop,e,true).title)
  sample(r)
 }
 @Test fun salesLinesAndPagination(){
  val products=JSONArray()
  fun add(name:String,q:Int,n:Long){products.put(JSONObject().put("name",name).put("qty",q).put("unit",n))}
  add("Cappuccino",2,4800)
  add("Cardamom bun",1,3900)
  val e=record("Sale").put("products",products).put("tendered",15000)
  val r=Receipt(shop,e)
  Assert.assertEquals("SEK 96.00",r.rows.first().amount)
  sample(r)
  repeat(30){add("Å".repeat(80),1,100)}
  val multi=Receipt(shop,e)
  Assert.assertTrue(multi.pages.size>2)
  Assert.assertEquals(multi.rows,multi.pages.flatten())
  Assert.assertEquals("Nordic Roasters",Receipt(shop,record("Supplier")).rows.single().label)
 }
}
