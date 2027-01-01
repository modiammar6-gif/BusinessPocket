package io.businesspocket

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONObject

@Composable fun JarPage(book:JSONObject,log:List<JSONObject>,commit:()->Unit,tell:(String)->Unit,transfer:(String,Long)->Unit){
 var selected by remember{mutableStateOf("Savings")}
 val gap=Arrangement.spacedBy(12.dp)
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),verticalArrangement=gap){
  Row(wide,horizontalArrangement=Arrangement.spacedBy(10.dp)){
   listOf("Savings","Tips").forEach{jar->
    val on=selected==jar
    val bg by animateColorAsState(if(on)colors.primary else colors.surfaceContainer,label="Jar selection")
    Surface({selected=jar},Modifier.weight(1f),shape=RoundedCornerShape(18.dp),color=bg,contentColor=if(on)colors.onPrimary else colors.onSurface){
     Column(Modifier.padding(14.dp)){
      Text(jar,style=MaterialTheme.typography.labelLarge)
      Text(money(log.sumOf{it.optLong(jar)}),fontWeight=FontWeight.Bold)
     }
    }
   }
  }
  Crossfade(selected,label="Jar",animationSpec=tween(220)){jar->
   val balance=log.sumOf{it.optLong(jar)}
   val goal=book.optLong(jar+"Goal")
   val tips=jar=="Tips"
   var dialog by remember{mutableStateOf("")}
   var amount by remember{mutableStateOf("")}
   var error by remember{mutableStateOf("")}
   fun show(action:String){
    dialog=action;error=""
    amount=if(action=="Goal"&&goal>0)goal.toBigDecimal().movePointLeft(2).toPlainString() else ""
   }
   Column(verticalArrangement=gap){
    Column(wide.clip(RoundedCornerShape(26.dp)).background(Color(0xff091d26)).padding(bottom=18.dp),horizontalAlignment=Alignment.CenterHorizontally){
     Jar(balance,tips,goal)
     Text("Drag to rotate   ·   Tap to shake",color=Color(0xffc7dadf),fontSize=12.sp)
     Text("Coin count is illustrative",color=Color(0xffabc0c5),fontSize=11.sp)
    }
    Row(wide,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     Button({show("Deposit")},Modifier.weight(1f).heightIn(min=50.dp)){Text("Deposit")}
     OutlinedButton({show("Withdraw")},Modifier.weight(1f).heightIn(min=50.dp),enabled=balance>0){Text("Withdraw")}
    }
    Panel{
     Row(wide,verticalAlignment=Alignment.CenterVertically){
      Column(Modifier.weight(1f)){
       Heading(if(goal==0L)"$jar goal" else if(balance>=goal)"Goal reached" else money(goal-balance)+" left")
       Note(if(goal==0L)"Set a target for this jar" else "Target  "+money(goal))
      }
      TextButton({show("Goal")}){Text(if(goal>0)"Edit" else "Set goal")}
     }
     if(goal>0){
      val progress by animateFloatAsState((balance.toFloat()/goal).coerceIn(0f,1f),tween(550),label="Goal")
      LinearProgressIndicator(progress={progress},modifier=wide.height(8.dp).clip(RoundedCornerShape(6.dp)))
     }
    }
    if(!tips){
     var open by remember{mutableStateOf(false)}
     val rate=book.optInt("rate")
     Fold("Automatic savings","$rate% of each paid sale",open,{open=!open}){
      var input by remember{mutableStateOf(rate.toString())}
      Field("Percentage",input){input=it}
      Action("Apply"){if(input.toIntOrNull() in 0..100){book.put("rate",input.toInt());commit();open=false}else tell("Enter 0 to 100")}
     }
    }
    val recent=log.filter{it.optLong(jar)!=0L}.take(5)
    if(recent.isNotEmpty())Panel{
     Heading("Recent movements")
     recent.forEach{e->
      val delta=e.getLong(jar)
      Row(wide,verticalAlignment=Alignment.CenterVertically){
       Column(Modifier.weight(1f)){
        Text(if(e.getString("type")=="Sale")"Sale #"+e.getInt("id") else e.getString("label"))
        Note(date(e.getLong("time")))
       }
       Text((if(delta>0)"+" else "−")+money(kotlin.math.abs(delta)),color=if(delta>0)colors.primary else colors.onSurface)
      }
     }
    }
    Spacer(Modifier.height(12.dp))
   }
   if(dialog.isNotEmpty())AlertDialog(
    onDismissRequest={dialog=""},
    title={Text(if(dialog=="Goal")"$jar goal" else "$dialog · $jar")},
    text={
     Column(verticalArrangement=gap){
      Field("Amount · SEK",amount){amount=it;error=""}
      Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
       listOf(50,100,500).forEach{v->AssistChip({amount=v.toString();error=""},{Text("$v")})}
      }
      if(error.isNotEmpty())Text(error,color=colors.error)
      if(dialog=="Goal"&&goal>0)TextButton({book.remove(jar+"Goal");commit();dialog=""}){Text("Remove goal")}
     }
    },
    dismissButton={TextButton({dialog=""}){Text("Cancel")}},
    confirmButton={Button({
     val value=runCatching{cents(amount)}.getOrNull()
     when{
      value==null||value<=0->error="Enter a positive amount in SEK"
      dialog=="Withdraw"&&value>balance->error="Available  "+money(balance)
      else->{
       if(dialog=="Goal"){book.put(jar+"Goal",value);commit()}else transfer(jar,if(dialog=="Deposit")value else -value)
       dialog=""
      }
     }
    }){Text(if(dialog=="Goal")"Save goal" else dialog)}}
   )
  }
 }
}
