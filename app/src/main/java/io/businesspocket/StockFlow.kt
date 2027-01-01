package io.businesspocket

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import org.json.*

internal data class Delivery(val index:Int,val name:String,val qty:Int,val cost:Long,val price:Long){
 val total get()=qty*cost
}
internal fun receive(items:JSONArray,delivery:List<Delivery>):JSONArray{
 // Validate and stage the entire delivery before updating any on-hand counts.
 val result=JSONArray()
 val used=mutableSetOf<Int>()
 val names=items.rows().map{it.getString("name").trim().lowercase()}.toMutableSet()
 val updates=delivery.map{line->
  require(line.qty in 1..100000&&line.cost in 0..10000000000L&&line.price in 1..10000000000L&&line.name.isNotBlank())
  val old=if(line.index<0){
   require(names.add(line.name.trim().lowercase()))
   JSONObject().put("name",line.name).put("price",line.price)
  }else{
   require(used.add(line.index))
   JSONObject(items.getJSONObject(line.index).toString()).also{require(it.getString("name")==line.name)}
  }
  val before=old.optInt("count")
  val after=before+line.qty
  require(after<=100000)
  val cost=(before*old.optLong("cost")+line.total+after/2)/after
  result.put(JSONObject().put("name",line.name).put("qty",line.qty).put("unit",line.cost))
  old.put("count",after).put("cost",cost)
 }
 updates.forEachIndexed{i,x->val index=delivery[i].index;if(index<0)items.put(x) else items.put(index,x)}
 return result
}
private fun decimal(value:Long)=value.toBigDecimal().movePointLeft(2).toPlainString()

@Composable internal fun DeliveryEditor(stock:List<JSONObject>,lines:MutableList<Delivery>){
 var dialog by remember{mutableStateOf(false)}
 var selection by remember{mutableIntStateOf(-2)}
 var edit by remember{mutableIntStateOf(-1)}
 var query by remember{mutableStateOf("")}
 var name by remember{mutableStateOf("")}
 var qty by remember{mutableStateOf("")}
 var cost by remember{mutableStateOf("")}
 var price by remember{mutableStateOf("")}
 var warning by remember{mutableStateOf("")}
 fun choose(index:Int,pos:Int=-1){
  val old=lines.getOrNull(pos)
  val item=stock.getOrNull(index)
  selection=index;edit=pos;warning=""
  name=old?.name?:item?.getString("name").orEmpty()
  qty=old?.qty?.toString()?:""
  cost=(old?.cost?:item?.getLong("cost"))?.let(::decimal).orEmpty()
  price=(old?.price?:item?.getLong("price"))?.let(::decimal).orEmpty()
  dialog=true
 }
 Heading("Which products did you receive?")
 lines.forEachIndexed{i,line->
  Row(wide,verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text(line.name)
    Note("+${line.qty} × ${money(line.cost)}  ·  ${money(line.total)}")
   }
   TextButton({choose(line.index,i)}){Text("Edit")}
  }
 }
 OutlinedButton({selection=-2;query="";dialog=true},wide){Text("Add received product")}
 if(lines.isNotEmpty())Heading("Payment   "+money(lines.sumOf{it.total}))
 if(dialog)AlertDialog(
  onDismissRequest={dialog=false},
  title={Text(if(selection==-2)"Choose a product" else if(selection<0)"New product" else name)},
  text={
   Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
    if(selection==-2){
     Action("＋  Create new product"){choose(-1)}
     if(stock.size>5)Field("Search products",query){query=it}
     stock.forEachIndexed{i,item->
      if(item.getString("name").contains(query,true)){
       val pos=lines.indexOfFirst{it.index==i}
       TextButton({choose(i,pos)},wide){
        Text(item.getString("name")+" · "+item.getInt("count")+" on hand"+if(pos>=0)" · Edit" else "")
       }
      }
     }
    }else{
     if(selection<0)Field("Product name",name){name=it}
     Field("Units received",qty){qty=it}
     Field("Unit cost · SEK",cost){cost=it}
     if(selection<0)Field("Selling price · SEK",price){price=it}
     else Note("On hand now   "+stock[selection].getInt("count"))
     if(warning.isNotEmpty())Text(warning,color=colors.error)
     if(edit>=0)TextButton({lines.removeAt(edit);dialog=false}){Text("Remove from delivery")}
    }
   }
  },
  dismissButton={TextButton({dialog=false}){Text("Cancel")}},
  confirmButton={
   if(selection!=-2)Button({
    val q=qty.toIntOrNull()?:0
    val unit=runCatching{cents(cost)}.getOrNull()
    val sell=runCatching{cents(price)}.getOrNull()
    val duplicate=selection<0&&(stock.any{it.getString("name").trim().equals(name.trim(),true)}||
      lines.indices.any{it!=edit&&lines[it].name.equals(name.trim(),true)})
    when{
     duplicate->warning="Already listed. Select the existing product."
     name.isBlank()||q !in 1..(100000-(stock.getOrNull(selection)?.getInt("count")?:0))->warning="Check the name and quantity. Maximum stock is 100,000."
     unit==null||sell==null||sell<=0->warning="Check unit cost and selling price"
     else->{
      val line=Delivery(selection,name.trim(),q,unit,sell)
      if(edit>=0)lines[edit]=line else lines.add(line)
      dialog=false
     }
    }
   }){Text("Add to delivery")}
  }
 )
}

@Composable internal fun StockAction(item:JSONObject,dismiss:()->Unit,submit:(Int,Boolean,String)->Unit){
 var sale by remember{mutableStateOf<Boolean?>(null)}
 var qty by remember{mutableStateOf("1")}
 var reason by remember{mutableStateOf("")}
 val count=item.getInt("count")
 val q=qty.toIntOrNull()?:0
 AlertDialog(onDismissRequest=dismiss,title={Text(item.getString("name"))},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Note("$count on hand  ·  "+money(item.getLong("price"))+" each")
   if(sale==null){
    Action("Quick sale"){sale=true}
    OutlinedButton({sale=false},wide){Text("Remove without sale")}
   }else{
    Field("Quantity",qty){qty=it}
    if(q !in 1..count)Text("Choose 1 to $count units",color=colors.error)
    else Note("${count-q} left afterwards")
    if(sale==true){
     if(q in 1..count)Heading("Cash   "+money(q*item.getLong("price")))
     Note("Records a cash sale and creates a receipt.")
    }else{
     Field("Reason · optional",reason){reason=it}
     Note("Only stock changes. No sale, cash or savings entry.")
    }
   }
  }
 },dismissButton={TextButton(dismiss){Text("Cancel")}},confirmButton={
  if(sale!=null)Button({submit(q,sale==true,reason.trim())},enabled=q in 1..count){
   Text(if(sale==true)"Confirm sale" else "Confirm removal")
  }
 })
}
