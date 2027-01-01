package io.businesspocket

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.json.JSONObject
import org.junit.*
import org.junit.runner.RunWith

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[34])
class CheckoutTest {
 @get:Rule val ui=createComposeRule()
 @Test fun basketSurvivesNavigationAndPostsOnce(){
  val shop=business("Studio").put("rate",10)
  val item=JSONObject().put("name","Coffee").put("price",4000).put("cost",1100).put("count",3)
  shop.getJSONArray("items").put(item)
  var saved=0
  ui.setContent{
   MaterialTheme{
    val basket=remember{mutableStateMapOf<Int,Int>()}
    var page by remember{mutableStateOf("Sell")}
    Column(Modifier.fillMaxSize()){
     Box(Modifier.weight(1f)){Ledger(shop,page,basket,{saved++},{Assert.assertEquals("Saved in Activity",it)}){page=it}}
     Dock(page){page=it}
    }
   }
  }
  fun tap(label:String)=ui.onNodeWithText(label).performClick()
  ui.onNodeWithText("Invoice").assertDoesNotExist()
  tap("Coffee")
  tap("Home")
  tap("Sell")
  tap("Review 1  ·  SEK 40.00")
  ui.onNodeWithText("Complete sale").performScrollTo().performClick()
  ui.waitForIdle()
  Assert.assertEquals(1,saved)
  Assert.assertEquals(2,item.getInt("count"))
  Assert.assertEquals(400,shop.getJSONArray("events").getJSONObject(0).getInt("Savings"))
 }
 @Test fun jarMovementsRespectBalanceAndGoal(){
  var raw by mutableStateOf(business("Shop").toString())
  ui.setContent{
   val book=remember(raw){JSONObject(raw)}
   MaterialTheme{
    Ledger(book,"Jars",remember{mutableStateMapOf()},{raw=book.toString()},{Assert.fail(it)}){}
   }
  }
  fun tap(value:String){ui.onNodeWithText(value).performScrollTo().performClick()}
  fun confirm(value:String){ui.onAllNodesWithText(value).onLast().performClick()}
  tap("Deposit")
  ui.onNodeWithText("100").performClick()
  confirm("Deposit")
  ui.onNodeWithText("SEK 100.00").assertExists()
  tap("Set goal")
  ui.onNodeWithText("500").performClick()
  confirm("Save goal")
  Assert.assertEquals(50000,JSONObject(raw).getInt("SavingsGoal"))
  tap("Withdraw")
  ui.onNodeWithText("500").performClick()
  confirm("Withdraw")
  ui.onNodeWithText("Available  SEK 100.00").assertExists()
  ui.onNodeWithText("50").performClick()
  confirm("Withdraw")
  val events=JSONObject(raw).getJSONArray("events").rows()
  Assert.assertEquals(2,events.size)
  Assert.assertEquals(5000L,events.sumOf{it.getLong("Savings")})
 }
}
