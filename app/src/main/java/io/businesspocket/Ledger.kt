package io.businesspocket

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.*
import java.util.*

@Composable fun Ledger(b:JSONObject,page:String,commit:()->Unit,tell:(String)->Unit){
 val items=b.getJSONArray("items")
 val events=b.getJSONArray("events")
 val log=events.rows().reversed()
 val stock=items.rows()
 val context=LocalContext.current
 val sales=log.filter{it.optString("type")=="Sale"}
 fun balance(jar:String)=log.sumOf{it.optLong(jar)}
 val rate=b.optInt("rate")
 fun post(type:String,label:String,total:Long,extra:JSONObject=JSONObject()){
  events.put(extra.put("type",type).put("label",label).put("amount",total).put("time",System.currentTimeMillis()).put("id",events.length()+1))
  commit()
 }
 fun attempt(action:()->Unit){try{action()}catch(e:Exception){tell("Check names, quantities and SEK amounts")}}
 when(page){
 "Home"->{
  val revenue=sales.sumOf{it.getLong("amount")}
  val paid=log.filter{it.optString("type")=="Supplier"}.sumOf{it.getLong("amount")}
  Surface(wide,shape=RoundedCornerShape(26.dp),color=Color(0xff103f40),contentColor=Color.White){
   Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
    Text("TOTAL SALES   /   "+sales.size,color=mint)
    Text(money(revenue),style=MaterialTheme.typography.headlineLarge)
    Text("Gross profit   "+money(revenue-sales.sumOf{it.optLong("cost")}))
    Text("Supplier payments   "+money(paid))
    Text("Register after savings   "+money(revenue-paid-balance("Savings")))
   }
  }
  Panel{
   Text("Sales · last seven days",style=MaterialTheme.typography.titleLarge)
   val day=Calendar.getInstance().apply{set(11,0);set(12,0);set(13,0);set(14,0);add(5,-6)}
   val totals=List(7){
    val start=day.timeInMillis
    val name=java.text.SimpleDateFormat("EEE",Locale.US).format(day.time)
    day.add(5,1)
    name to sales.filter{it.getLong("time") in start until day.timeInMillis}.sumOf{it.getLong("amount")}
   }
   totals.forEach{(dayName,n)->
    Row(wide,horizontalArrangement=Arrangement.SpaceBetween){Text(dayName);Text(money(n))}
    LinearProgressIndicator(progress={n.toFloat()/totals.maxOf{it.second}.coerceAtLeast(1)},modifier=wide)
   }
  }
  Text("Activity",style=MaterialTheme.typography.titleLarge)
  if(log.isEmpty())Text("Add a product in Stock to start selling.")
  log.forEach{e->Panel{
   val type=e.getString("type")
   Text(type+"  #"+e.getInt("id")+"   ·   "+money(e.getLong("amount")),style=MaterialTheme.typography.titleMedium)
   Text(e.getString("label"))
   Text(date(e.getLong("time")),style=MaterialTheme.typography.bodySmall)
   if(type in listOf("Sale","Invoice","Supplier"))OutlinedButton({printBook(context,b,e)}){
    Text(if(type=="Supplier")"Print non-negotiable check / PDF" else "Print / Save PDF")
   }
   if(type=="Invoice"){
    if(e.has("paid"))Text("Paid · "+date(e.getLong("paid")))
    else Action("Record cash payment"){
     e.put("paid",System.currentTimeMillis())
     val n=e.getLong("amount")
     post("Sale","Invoice #"+e.getInt("id")+" · "+e.getString("label"),n,JSONObject().put("cost",e.getLong("cost")).put("Savings",n*rate/100).put("signature",e.optString("signature")))
    }
   }
  }}
 }
 "Stock"->{
  var edit by remember{mutableIntStateOf(-1)}
  var name by remember{mutableStateOf("")}
  var count by remember{mutableStateOf("")}
  var price by remember{mutableStateOf("")}
  var cost by remember{mutableStateOf("")}
  Panel{
   Text(if(edit<0)"New product" else "Edit product",style=MaterialTheme.typography.titleLarge)
   Field("Product",name){name=it}
   Field("Units on hand",count){count=it}
   Field("Unit cost · SEK",cost){cost=it}
   Field("Selling price · SEK",price){price=it}
   Action("Save product"){attempt{
    require(name.isNotBlank()&&count.toInt() in 0..100000&&cents(price)>0)
    val x=JSONObject().put("name",name).put("count",count.toInt()).put("price",cents(price)).put("cost",cents(cost))
    if(edit<0)items.put(x) else items.put(edit,x)
    commit();edit=-1;name="";price="";cost="";count=""
   }}
  }
  stock.forEachIndexed{i,x->Panel{
   Text(x.getString("name")+" · "+x.getInt("count")+" left")
   Text(money(x.getLong("price")))
   TextButton({edit=i;name=x.getString("name");count=x.getString("count");price=(x.getLong("price")/100.0).toString();cost=(x.getLong("cost")/100.0).toString()}){Text("Edit / restock")}
  }}
 }
 "Sell"->{
  var mode by remember{mutableStateOf("Sale")}
  Row{listOf("Sale","Invoice","Supplier").forEach{FilterChip(mode==it,{mode=it},{Text(it)})}}
  key(mode){
   val cart=remember{mutableStateMapOf<Int,Int>()}
   var party by remember{mutableStateOf("")}
   var cash by remember{mutableStateOf("")}
   var sig by remember{mutableStateOf("")}
   val supplier=mode=="Supplier"
   if(!supplier){
    if(stock.isEmpty())Text("Create your first product in Stock.")
    stock.forEachIndexed{i,x->Panel{
     val q=cart[i]?:0
     Text(x.getString("name")+" · "+money(x.getLong("price")))
     Row(verticalAlignment=Alignment.CenterVertically){
      OutlinedButton({cart[i]=q-1},enabled=q>0){Text("−")}
      Text("  $q / "+x.getInt("count")+"  ")
      OutlinedButton({cart[i]=q+1},enabled=q<x.getInt("count")){Text("+")}
     }
    }}
   }
   val lines=cart.filterValues{it>0}
   fun sum(field:String)=lines.entries.sumOf{(i,q)->stock[i].getLong(field)*q}
   val total=sum("price")
   Panel{
    if(!supplier)Text("Total  "+money(total),style=MaterialTheme.typography.titleLarge)
    if(mode!="Sale")Field(if(supplier)"Supplier" else "Bill to · due on receipt",party){party=it}
    if(mode!="Invoice")Field(if(supplier)"Amount paid · SEK" else "Cash received · blank for exact",cash){cash=it}
    if(mode=="Sale"&&cash.isNotBlank())runCatching{money(cents(cash)-total)}.getOrNull()?.let{Text("Change   $it")}
    Signature(sig){sig=it}
    Action(when(mode){"Invoice"->"Issue invoice & deduct stock";"Supplier"->"Record payment & create check";else->"Complete sale"}){
     attempt{
      val n=if(supplier)cents(cash) else total
      require(n>0&&(mode=="Sale"||party.isNotBlank()))
      if(mode=="Sale"&&cash.isNotBlank())require(cents(cash)>=total)
      val label=lines.entries.joinToString("\n"){(i,q)->"$q × "+stock[i].getString("name")+" @ "+money(stock[i].getLong("price"))}
      val data=JSONObject().put("cost",sum("cost")).put("signature",sig)
      if(mode=="Sale")data.put("Savings",n*rate/100)
      lines.forEach{(i,q)->stock[i].put("count",stock[i].getInt("count")-q)}
      post(mode,(party+"\n"+label).trim(),n,data)
      cart.clear();party="";cash="";sig="";tell("Saved · print from Home")
     }
    }
   }
  }
 }
 "Jars"->{
  Panel{
   var pct by remember{mutableStateOf(rate.toString())}
   Field("Save from each paid sale · %",pct){pct=it}
   Action("Apply percentage"){if(pct.toIntOrNull() in 0..100){b.put("rate",pct.toInt());commit();tell("Savings rate updated")}else tell("Enter 0 to 100")}
  }
  listOf("Savings","Tips").forEach{jar->Panel{
   val n=balance(jar)
   Text(jar+"   "+money(n),style=MaterialTheme.typography.titleLarge)
   Jar(n,jar=="Tips")
   var amount by remember{mutableStateOf("")}
   Field("Amount · SEK",amount){amount=it}
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf(1,-1).forEach{sign->Button({attempt{
     val v=cents(amount)
     require(v>0)
     if(sign<0&&v>n)tell("Insufficient balance") else{
      post(jar,if(sign>0)"Deposit" else "Withdrawal",v*sign,JSONObject().put(jar,v*sign));amount=""
     }
    }}){Text(if(sign>0)"Deposit" else "Withdraw")}}
   }
  }}
 }
 }
}
