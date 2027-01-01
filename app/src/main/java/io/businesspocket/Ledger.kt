package io.businesspocket

import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.*
import androidx.compose.animation.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.style.TextOverflow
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

@Composable fun Ledger(b:JSONObject,page:String,cart:MutableMap<Int,Int>,commit:()->Unit,tell:(String)->Unit,go:(String)->Unit){
 val items=b.getJSONArray("items")
 val events=b.getJSONArray("events")
 val log=remember(events){events.rows().reversed()}
 val stock=remember(items){items.rows()}
 val context=LocalContext.current
 val sales=remember(log){log.filter{it.optString("type")=="Sale"}}
 fun balance(jar:String)=log.sumOf{it.optLong(jar)}
 val rate=b.optInt("rate")
 fun post(type:String,label:String,total:Long,extra:JSONObject=JSONObject()){
  events.put(extra.put("type",type).put("label",label).put("amount",total).put("time",System.currentTimeMillis()).put("id",events.length()+1))
  commit()
 }
 fun attempt(action:()->Unit){try{action()}catch(e:Exception){tell("Check names, quantities and SEK amounts")}}
 val gap=Arrangement.spacedBy(12.dp)
 val space=PaddingValues(start=18.dp,end=18.dp,bottom=22.dp,top=4.dp)
 when(page){
 "Home"->{
  val paid=log.filter{it.optString("type")=="Supplier"}.sumOf{it.getLong("amount")}
  var search by remember{mutableStateOf(false)}
  var query by remember{mutableStateOf("")}
  val filtered=remember(log,query){log.filter{
   (it.getString("type")+" #"+it.getInt("id")+" "+it.getString("label")+" "+it.optString("memo")+" "+it.optJSONArray("products")?.rows()?.joinToString(" "){x->x.getString("name")}.orEmpty()+" "+money(it.getLong("amount"))).contains(query.trim(),true)
  }}
  var expanded by remember{mutableIntStateOf(-1)}
  LazyColumn(Modifier.fillMaxSize(),contentPadding=space,verticalArrangement=gap){
   item{Column(verticalArrangement=gap){Summary(sales,paid,balance("Savings"),go)}}
   item{
    Row(wide,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
     Heading("Activity")
     if(log.isNotEmpty())TextButton({search=!search;query=""}){Text(if(search)"Close" else "Search")}
    }
    AnimatedVisibility(search){Field("Receipt, product or supplier",query){query=it}}
   }
   if(filtered.isEmpty()&&log.isNotEmpty())item{Note("No matching records")}
   if(log.isEmpty())item{Panel{
    Text("Your sales and payments will appear here.")
    if(stock.isEmpty())TextButton({go("Stock")}){Text("Add your first product")}
   }}
   items(filtered,key={it.getInt("id")}){e->
    val type=e.getString("type")
    val id=e.getInt("id")
    Fold(if(type=="Stock removal")"Stock removal  #$id" else "$type  #$id   ·   "+money(e.getLong("amount")),date(e.getLong("time"))+
      (if(type=="Invoice"&&!e.has("paid"))"   ·   Due" else ""),expanded==id,{expanded=if(expanded==id)-1 else id}){
     Text(e.getString("label"))
     if(type=="Supplier")e.optJSONArray("products")?.rows()?.forEach{x->
      Note("+"+x.getInt("qty")+" × "+x.getString("name")+" · "+money(x.getLong("unit"))+" each")
     }
   if(type in listOf("Sale","Invoice","Supplier"))OutlinedButton({printBook(context,b,e)}){
    Text(if(type=="Invoice")"Print archived invoice" else "Print receipt / Save PDF")
   }
   if(type=="Supplier"){
    if(e.optString("memo").isNotBlank())Note(e.getString("memo"))
    TextButton({printBook(context,b,e,true)}){Text("Print non-negotiable check")}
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
 }
 "Stock"->{
  var taking by remember{mutableIntStateOf(-1)}
  if(taking in stock.indices)StockAction(stock[taking],{taking=-1}){q,sale,reason->
   val i=taking
   val x=stock[i]
   val name=x.getString("name")
   val price=x.getLong("price")
   val amount=q*price
   val left=x.getInt("count")-q
   if(left>=0){
    x.put("count",left)
    if((cart[i]?:0)>left)cart[i]=left
    if(sale){
     val row=JSONObject().put("name",name).put("qty",q).put("unit",price)
     val details=JSONObject().put("products",JSONArray().put(row)).put("cost",x.getLong("cost")*q)
      .put("tendered",amount).put("Savings",amount*rate/100)
     post("Sale","$q × $name @ "+money(price),amount,details)
     tell("Sale recorded · receipt in Activity")
    }else{
     post("Stock removal","$q × $name"+if(reason.isEmpty())"" else " · $reason",0L,JSONObject().put("qty",q))
     tell("Removed $q · no sale recorded")
    }
   }
   taking=-1
  }
  var lowOnly by remember{mutableStateOf(false)}
  var edit by remember{mutableIntStateOf(-1)}
  var name by remember{mutableStateOf("")}
  var count by remember{mutableStateOf("")}
  var price by remember{mutableStateOf("")}
  var cost by remember{mutableStateOf("")}
  var editing by remember{mutableStateOf(false)}
  var query by remember{mutableStateOf("")}
  BackHandler(editing){editing=false}
  LazyColumn(Modifier.fillMaxSize(),contentPadding=space,verticalArrangement=gap){
   item{
    if(!editing)Action("＋  Add product"){edit=-1;name="";price="";count="";cost="";editing=true}
    AnimatedVisibility(editing){
     Panel{
      Row(wide,horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
       Heading(if(edit<0)"New product" else "Edit product")
       TextButton({editing=false}){Text("Cancel")}
      }
   Field("Product",name){name=it}
   Field("Units on hand",count){count=it}
   Field("Unit cost · SEK",cost){cost=it}
   Field("Selling price · SEK",price){price=it}
   Action("Save product"){attempt{
    require(name.isNotBlank()&&count.toInt() in 0..100000&&cents(price)>0)
    val x=JSONObject().put("name",name).put("count",count.toInt()).put("price",cents(price)).put("cost",cents(cost))
    if(edit<0)items.put(x) else items.put(edit,x)
    if(edit>=0)cart.remove(edit)
    commit();editing=false;edit=-1;name="";price="";cost="";count=""
   }}
     }
    }
   }
   if(!editing){
    if(stock.isNotEmpty())item{
     val low=stock.count{it.getInt("count")<=3}
     Row(wide,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
      Column(Modifier.weight(1f)){
       Note("Inventory at cost")
       Heading(money(stock.sumOf{it.getLong("cost")*it.getInt("count")}))
      }
      FilterChip(lowOnly,{lowOnly=!lowOnly},{Text("≤ 3 left · $low")})
     }
    }
    if(stock.size>5)item{Field("Search products",query){query=it}}
    if(stock.isEmpty())item{Note("Add a product to start taking sales.")}
    items(stock.indices.filter{(!lowOnly||stock[it].getInt("count")<=3)&&stock[it].getString("name").contains(query,true)}){i->
     val x=stock[i]
     Product(x,{
      edit=i;name=x.getString("name");count=x.getInt("count").toString()
      price=(x.getLong("price")/100.0).toString();cost=(x.getLong("cost")/100.0).toString();editing=true
     }){
      Text("Edit",color=colors.primary)
      TextButton({taking=i},enabled=x.getInt("count")>0){Text("Take out")}
     }
    }
   }
  }
 }
 "Sell"->{
  var mode by remember{mutableStateOf("Sale")}
  var checkout by remember{mutableStateOf(false)}
  var query by remember{mutableStateOf("")}
  BackHandler(checkout){checkout=false}
  Column(Modifier.fillMaxSize().padding(horizontal=18.dp),verticalArrangement=gap){
   Row(wide,horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf("Sale","Supplier").forEach{m->FilterChip(mode==m,{mode=m;checkout=false},{Text(m)})}
   }
   key(mode){
   val delivery=remember{mutableStateListOf<Delivery>()}
   var paymentOnly by remember{mutableStateOf(false)}
   var memo by remember{mutableStateOf("")}
   var party by remember{mutableStateOf("")}
   var cash by remember{mutableStateOf("")}
   var sig by remember{mutableStateOf("")}
   val supplier=mode=="Supplier"
   val lines=if(supplier)emptyMap() else cart.filterValues{it>0}
   fun sum(field:String)=lines.entries.sumOf{(i,q)->stock[i].getLong(field)*q}
   val total=sum("price")
   var signing by remember{mutableStateOf(false)}
   AnimatedContent(checkout||supplier,modifier=Modifier.weight(1f),label="Checkout"){review->
    if(!review){
     Column(Modifier.fillMaxSize(),verticalArrangement=gap){
      if(stock.size>5)Field("Find a product",query){query=it}
      if(stock.isEmpty())Action("Add a product first"){go("Stock")}
      LazyColumn(Modifier.weight(1f),verticalArrangement=gap){
       items(stock.indices.filter{stock[it].getString("name").contains(query,true)}){i->
        val x=stock[i]
        val q=cart[i]?:0
        fun add(){if(q<x.getInt("count"))cart[i]=q+1}
        Product(x,::add){
         AnimatedVisibility(q>0){
          Row(verticalAlignment=Alignment.CenterVertically){
           TextButton({cart[i]=q-1},Modifier.width(48.dp)){Text("−",fontSize=22.sp)}
           AnimatedContent(q,label="Quantity"){Text(it.toString())}
          }
         }
         FilledTonalButton(::add,Modifier.size(48.dp),enabled=q<x.getInt("count"),contentPadding=PaddingValues(0.dp)){Text("+",fontSize=22.sp)}
        }
       }
      }
      AnimatedVisibility(total>0){
       Button({checkout=true},wide.padding(bottom=10.dp).heightIn(min=54.dp)){
        Text("Review "+lines.values.sum()+"  ·  "+money(total))
       }
      }
     }
    }else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=18.dp),verticalArrangement=gap){
     Panel{
      if(!supplier){
       TextButton({checkout=false}){Text("‹  Edit basket")}
       lines.forEach{(i,q)->Text("$q × "+stock[i].getString("name")+"   "+money(q*stock[i].getLong("price")))}
       HorizontalDivider()
       Heading("Total   "+money(total))
      }else Heading("Supplier payment")
    if(supplier){
     Field("Supplier name",party){party=it}
     Row(verticalAlignment=Alignment.CenterVertically){
      Checkbox(paymentOnly,{paymentOnly=it},enabled=delivery.isEmpty())
      Text("Payment only · no stock received")
     }
     if(!paymentOnly)DeliveryEditor(stock,delivery)
     Field("Payment for · optional",memo){memo=it}
    }
    if(!supplier||paymentOnly)Field(if(supplier)"Amount paid · SEK" else "Cash received · blank for exact",cash){cash=it}
    if(!supplier&&cash.isNotBlank()){
     val change=runCatching{cents(cash)-total}.getOrNull()
     if(change==null)Text("Enter a valid SEK amount",color=colors.error)
     else if(change<0)Text("Still due   "+money(-change),color=colors.error)
     else Heading("Change   "+money(change))
    }
    TextButton({signing=!signing}){Text(if(signing)"Hide signature" else if(sig.isBlank())"＋  Add signature" else "Edit signature")}
    AnimatedVisibility(signing){Column{Signature(sig){sig=it}}}
    Action(if(!supplier)"Complete sale" else if(paymentOnly)"Record supplier payment" else "Pay & restock"){
     if(supplier&&party.isBlank()){tell("Enter the supplier name");return@Action}
     if(supplier&&!paymentOnly&&delivery.isEmpty()){tell("Add received products or select payment only");return@Action}
     attempt{
      val n=when{!supplier->total;paymentOnly->cents(cash);else->delivery.sumOf{it.total}}
      require(n>0&&(mode=="Sale"||party.isNotBlank()))
      if(mode=="Sale"&&cash.isNotBlank())require(cents(cash)>=total)
      val label=lines.entries.joinToString("\n"){(i,q)->"$q × "+stock[i].getString("name")+" @ "+money(stock[i].getLong("price"))}
      val data=JSONObject().put("cost",sum("cost")).put("signature",sig)
      if(supplier){
       data.put("memo",memo.trim())
       if(!paymentOnly)data.put("products",receive(items,delivery))
      }else {
       val products=org.json.JSONArray()
       lines.forEach{(i,q)->
        val x=stock[i]
        products.put(JSONObject().put("name",x.getString("name")).put("qty",q).put("unit",x.getLong("price")))
       }
       data.put("Savings",n*rate/100).put("products",products)
        .put("tendered",if(cash.isBlank())n else cents(cash))
      }
      lines.forEach{(i,q)->stock[i].put("count",stock[i].getInt("count")-q)}
      post(mode,(party+"\n"+label).trim(),n,data)
      if(!supplier)cart.clear();delivery.clear();memo="";party="";cash="";sig="";checkout=false;signing=false;go("Home");tell("Saved in Activity")
     }
    }
   }
  }
 }
  }
  }
 }
 "Jars"->JarPage(b,log,commit,tell){jar,delta->
  post(jar,if(delta>0)"Deposit" else "Withdrawal",delta,JSONObject().put(jar,delta))
 }
 }
}

@Composable private fun Product(x:JSONObject,tap:()->Unit,actions:@Composable RowScope.()->Unit){
 Surface(onClick=tap,shape=RoundedCornerShape(18.dp),color=colors.surfaceContainer,modifier=wide){
  Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text(x.getString("name"),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
    Note(money(x.getLong("price"))+"  ·  "+x.getInt("count")+" left")
   }
   actions()
  }
 }
}
