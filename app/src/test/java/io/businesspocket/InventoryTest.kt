package io.businesspocket

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.json.*
import org.junit.*
import org.junit.runner.RunWith

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[34])
class InventoryTest{
 @get:Rule val ui=createComposeRule()
 private val shop=business("Store").put("rate",10)
 private val items=shop.getJSONArray("items")
 private val coffee=JSONObject().put("name","Coffee").put("cost",1000).put("price",2500).put("count",3)
 @Before fun init(){items.put(coffee)}
 @Test fun deliveryUpdatesExistingAndCreatesNew(){
  val rows=receive(items,listOf(Delivery(0,"Coffee",3,1200,2500),Delivery(-1,"Milk",8,500,900)))
  Assert.assertEquals(6,items.getJSONObject(0).getInt("count"))
  Assert.assertEquals(1100,items.getJSONObject(0).getInt("cost"))
  Assert.assertEquals(8,items.getJSONObject(1).getInt("count"))
  Assert.assertEquals(7600L,rows.rows().sumOf{it.getInt("qty")*it.getLong("unit")})
  val before=items.toString()
  Assert.assertTrue(runCatching{receive(items,listOf(Delivery(0,"Coffee",2,1000,2500),Delivery(-1,"milk",2,1,1)))}.isFailure)
  Assert.assertEquals(before,items.toString())
 }
 private fun tap(text:String){ui.onNodeWithText(text).performClick()}
 @Test fun saleVersusRemoval(){
  var raw by mutableStateOf(shop.toString())
  ui.setContent{
   val book=remember(raw){JSONObject(raw)}
   MaterialTheme{Ledger(book,"Stock",remember{mutableStateMapOf()},{raw=book.toString()},{}){}}
  }
  tap("Take out")
  tap("Remove without sale")
  tap("Confirm removal")
  tap("Take out")
  tap("Quick sale")
  tap("Confirm sale")
  ui.waitForIdle()
  val result=JSONObject(raw)
  val log=result.getJSONArray("events").rows()
  Assert.assertEquals(1,result.getJSONArray("items").getJSONObject(0).getInt("count"))
  Assert.assertEquals("Stock removal",log[0].getString("type"))
  Assert.assertEquals(0,log[0].getInt("amount"))
  Assert.assertEquals(0,log[0].optInt("Savings"))
  Assert.assertEquals("Sale",log[1].getString("type"))
  Assert.assertEquals(2500,log[1].getInt("amount"))
  Assert.assertEquals(250,log[1].getInt("Savings"))
  Assert.assertEquals(1000,log[1].getInt("cost"))
 }
 @Test fun supplierCheckout(){
  var saved=0
  ui.setContent{
   MaterialTheme{Ledger(shop,"Sell",remember{mutableStateMapOf()},{saved++},{}){}}
  }
  tap("Supplier")
  fun enter(label:String,value:String){ui.onNodeWithText(label).performScrollTo().performTextInput(value)}
  enter("Supplier name","Roaster")
  ui.onNodeWithText("Add received product").performScrollTo().performClick()
  tap("Coffee · 3 on hand")
  enter("Units received","4")
  tap("Add to delivery")
  Assert.assertEquals(3,coffee.getInt("count"))
  ui.onNodeWithText("Pay & restock").performScrollTo().performClick()
  ui.waitForIdle()
  Assert.assertEquals(1,saved)
  Assert.assertEquals(7,items.getJSONObject(0).getInt("count"))
  val e=shop.getJSONArray("events").getJSONObject(0)
  Assert.assertEquals("Supplier",e.getString("type"))
  Assert.assertEquals(4000,e.getInt("amount"))
  Assert.assertEquals("SEK 40.00",Receipt(shop,e).rows.last().amount)
 }
}
