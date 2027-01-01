package io.businesspocket

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import org.json.JSONObject
import java.util.*
import java.text.SimpleDateFormat

val destinations=listOf("Home","Sell","Stock","Jars","More")
private val symbols=listOf(Icons.Default.Home,Icons.Default.ShoppingCart,Icons.Default.List,Icons.Default.Favorite,Icons.Default.Settings)
val colors @Composable get()=MaterialTheme.colorScheme
@Composable fun Dock(current:String,go:(String)->Unit){
 NavigationBar(containerColor=colors.surface,windowInsets=WindowInsets(0)){
  destinations.forEachIndexed{i,p->
   NavigationBarItem(current==p,{go(p)},icon={
    val size by animateFloatAsState(if(p==current)1.1f else .94f,spring(.68f),label="Selection")
    Icon(symbols[i],null,Modifier.graphicsLayer{scaleX=size;scaleY=size})
   },label={Text(p)},colors=NavigationBarItemDefaults.colors(indicatorColor=colors.primary.copy(.15f),selectedIconColor=colors.primary))
  }
 }
}
@Composable fun Heading(text:String){
 Text(text,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
}
@Composable fun Note(text:String){
 Text(text,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
}
@Composable fun Fold(title:String,subtitle:String,expanded:Boolean,onClick:()->Unit,body:@Composable ColumnScope.()->Unit){
 Panel{
  Row(wide.heightIn(min=50.dp).clickable(onClick=onClick),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Heading(title);Note(subtitle)}
   val angle by animateFloatAsState(if(expanded)180f else 0f,label="Expand")
   Icon(Icons.Default.KeyboardArrowDown,if(expanded)"Collapse" else "Expand",Modifier.rotate(angle))
  }
  AnimatedVisibility(expanded){Column(verticalArrangement=Arrangement.spacedBy(10.dp),content=body)}
 }
}
@Composable fun Summary(sales:List<JSONObject>,paid:Long,savings:Long,go:(String)->Unit){
 val revenue=sales.sumOf{it.getLong("amount")}
 val profit=revenue-sales.sumOf{it.optLong("cost")}
 var details by remember{mutableStateOf(false)}
 val cal=Calendar.getInstance().apply{set(11,0);set(12,0);set(13,0);set(14,0);add(5,-6)}
 val totals=List(7){
  val start=cal.timeInMillis
  val name=SimpleDateFormat("EEE",Locale.US).format(cal.time)
  cal.add(5,1)
  name to sales.filter{it.getLong("time") in start until cal.timeInMillis}.sumOf{it.getLong("amount")}
 }
 var selected by remember{mutableIntStateOf(6)}
 val peak=totals.maxOf{it.second}.coerceAtLeast(1)
 Column(wide.clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xff0a3436),Color(0xff105950)))).padding(21.dp)){
  Text("SALES   /   ALL TIME",color=mint,fontSize=11.sp,letterSpacing=1.6.sp)
  Text(money(revenue),color=Color.White,fontWeight=FontWeight.Bold,fontSize=30.sp,modifier=Modifier.padding(vertical=8.dp))
  Row(wide,verticalAlignment=Alignment.CenterVertically){
   Text("Gross profit  "+money(profit),Modifier.weight(1f),color=Color.White)
   IconButton({details=!details}){Icon(if(details)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,"Register details",tint=mint)}
  }
  AnimatedVisibility(details){
   Text("Cash after savings   "+money(revenue-paid-savings)+"\nSupplier payments   "+money(paid),color=Color.White)
  }
  HorizontalDivider(color=Color.White.copy(.18f))
  Row(wide.padding(top=16.dp),horizontalArrangement=Arrangement.SpaceBetween){
   Text(if(selected==6)"Today" else totals[selected].first,color=mint)
   AnimatedContent(selected,label="Daily sales"){Text(money(totals[it].second),color=Color.White)}
  }
  val progress=remember{Animatable(0f)}
  LaunchedEffect(Unit){progress.animateTo(1f,tween(550))}
  Row(wide){
   totals.forEachIndexed{i,(day,n)->
    Column(Modifier.weight(1f).clickable{selected=i}.padding(top=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
     Box(Modifier.height(62.dp).width(17.dp),contentAlignment=Alignment.BottomCenter){
      Box(Modifier.fillMaxWidth().height(4.dp+58.dp*(n.toFloat()/peak)).graphicsLayer{
       transformOrigin=TransformOrigin(.5f,1f);scaleY=progress.value
      }.background(if(i==selected)mint else Color(0xff78aaa1),CircleShape))
     }
     Text(day,color=if(i==selected)mint else Color.White,fontSize=12.sp,modifier=Modifier.padding(top=5.dp))
    }
   }
  }
 }
 Button({go("Sell")},wide.height(52.dp)){
  Icon(Icons.Default.Add,null);Text("  New sale")
 }
}
