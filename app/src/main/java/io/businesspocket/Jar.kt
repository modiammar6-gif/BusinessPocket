package io.businesspocket

import androidx.compose.runtime.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

private class Coin(i:Int){
 var x=Random.nextFloat()*90-45
 var z=Random.nextFloat()*90-45
 var y=-i*19f
 var vx=Random.nextFloat()*70-35
 var vz=Random.nextFloat()*70-35
 var vy=0f
 var angle=0f
}
private fun advance(coins:List<Coin>,dt:Float){
 coins.forEachIndexed{i,a->
  a.vy+=850*dt
  a.y+=a.vy*dt;a.x+=a.vx*dt;a.z+=a.vz*dt
  a.angle+=a.vy*dt*.04f
  for(j in 0 until i){
   val b=coins[j]
   val dx=a.x-b.x;val dz=a.z-b.z;val dy=a.y-b.y
   if(abs(dy)<8&&dx*dx+dz*dz<28*28){
    val s=if(dy>0)1 else -1
    val correction=(8-abs(dy))*s*.5f
    a.y+=correction;b.y-=correction
    val impulse=max(0f,(b.vy-a.vy)*s)*.64f*s
    a.vy+=impulse;b.vy-=impulse
    a.vx*=.96f;a.vz*=.96f
   }
  }
  val r=hypot(a.x,a.z)
  if(r>70){
   val nx=a.x/r;val nz=a.z/r
   a.x=70*nx;a.z=70*nz
   val impulse=1.6f*max(0f,a.vx*nx+a.vz*nz)
   a.vx-=impulse*nx;a.vz-=impulse*nz
  }
  if(a.y>190){a.y=190f;a.vy=-abs(a.vy)*.39f;a.vx*=.85f;a.vz*=.85f}
 }
}
@Composable fun Jar(amount:Long,tips:Boolean){
 val coins=remember{mutableListOf<Coin>()}
 var tick by remember{mutableIntStateOf(0)}
 var shake by remember{mutableIntStateOf(0)}
 LaunchedEffect(amount,shake){
  val count=if(amount==0L)0 else (1+ln(1+amount/100.0)*6).toInt().coerceIn(1,65)
  while(coins.size>count)coins.removeAt(coins.lastIndex)
  repeat(count-coins.size){coins.add(Coin(it))}
  if(shake>0)coins.forEach{it.vy=-Random.nextFloat()*410;it.vx=Random.nextFloat()*300-150;it.vz=Random.nextFloat()*300-150}
  var prev=withFrameNanos{it}
  var elapsed=0f
  while(elapsed<5&&coins.isNotEmpty()){
   val now=withFrameNanos{it}
   val dt=((now-prev)/1e9f).coerceAtMost(.04f)
   prev=now;elapsed+=dt
   repeat(6){advance(coins,dt/6)}
   tick++
  }
 }
 Canvas(wide.height(248.dp).pointerInput(Unit){detectTapGestures{shake++}}){
  tick
  val k=min(size.width/210,size.height/240)
  translate(size.width/2,12*k){scale(k,k,Offset.Zero){
   val edge=Color(0xff6db6bc)
   val shine=Color.White.copy(.65f)
   val glass=Brush.horizontalGradient(listOf(edge.copy(.6f),shine,edge.copy(.1f),Color.Transparent,edge.copy(.35f)), -88f,88f)
   drawOval(Color.Black.copy(.13f),Offset(-90f,186f),Size(180f,32f))
   drawRoundRect(edge.copy(.16f),Offset(-88f,8f),Size(176f,200f),CornerRadius(34f))
   drawOval(edge.copy(.4f),Offset(-82f,173f),Size(164f,35f))
   coins.sortedBy{it.z}.forEach{c->
    if(c.y>=4){
     val w=30+c.z*.025f
     val h=8+abs(sin(c.angle))*min(18f,abs(c.vy)*.06f)
     val pos=Offset(c.x-w/2,c.y-c.z*(-.17f)-h/2)
     val gold=if(tips)Color(0xffef9161) else Color(0xffffc23d)
     drawOval(Color(0xff925125),pos+Offset(0f,4f),Size(w,h))
     drawOval(Brush.linearGradient(listOf(Color.White,gold,gold),pos,pos+Offset(w,h)),pos,Size(w,h))
     drawOval(shine,pos+Offset(3f,1f),Size(w-6,h-2),style=Stroke(1f))
    }
   }
   drawRoundRect(glass,Offset(-88f,8f),Size(176f,200f),CornerRadius(34f))
   drawRoundRect(edge,Offset(-88f,8f),Size(176f,200f),CornerRadius(34f),Stroke(2f))
   drawOval(edge,Offset(-72f,-5f),Size(144f,25f),style=Stroke(6f))
   drawOval(shine,Offset(-72f,-6f),Size(144f,25f),style=Stroke(2f))
   drawLine(shine,Offset(-62f,44f),Offset(-62f,116f),5f,StrokeCap.Round)
  }}
 }
 androidx.compose.material3.Text("Tap to shake · coins illustrate balance")
}
