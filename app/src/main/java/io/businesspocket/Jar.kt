package io.businesspocket

import android.graphics.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

// Coordinates in the jar frame. Y points up. Coins settle on their broad faces.
internal class Token(val id:Int,r:Random){
 var x=r.nextFloat()*62-31
 var z=r.nextFloat()*62-31
 var y=228f
 var vx=r.nextFloat()*160-80
 var vz=r.nextFloat()*160-80
 var vy=-40f
 var roll=r.nextFloat()*2f
 var phase=r.nextFloat()*6f
}
internal class Hopper{
 private val random=Random(76)
 val coins=mutableListOf<Token>()
 var yaw=.28f
 var pitch=.31f
 var spin=0f
 private var carry=0f
 fun resize(count:Int){
  while(coins.size>count)coins.removeAt(coins.lastIndex)
  val start=coins.size
  while(coins.size<count)coins.add(Token(coins.size,random).apply{y+=12*(id-start)})
 }
 fun shake(){
  for(c in coins){
   c.vy=160+random.nextFloat()*210
   c.vx=random.nextFloat()*380-190
   c.vz=random.nextFloat()*380-190
   c.roll=.6f
  }
  spin=1.6f
 }
 fun advance(seconds:Float){
  carry+=seconds.coerceIn(0f,.05f)
  val h=1f/120
  while(carry>=h){
   carry-=h
   yaw+=spin*h
   spin*=.975f
   for(a in coins){
    a.vy-=960*h
    a.x+=a.vx*h;a.y+=a.vy*h;a.z+=a.vz*h
    if(a.y>16&&abs(a.vy)>60){a.roll+=h*4;a.phase+=h*2}else a.roll*=.83f
   }
   repeat(3){
    for(i in coins.indices){
     val a=coins[i]
     for(j in 0 until i){
      val b=coins[j]
      val dy=a.y-b.y
      if(abs(dy)>=7f)continue
      val dx=a.x-b.x;val dz=a.z-b.z
      val d2=dx*dx+dz*dz
      if(d2>=900)continue
      val d=sqrt(d2).coerceAtLeast(.001f)
      if(30-d < 7-abs(dy)){
       val nx=dx/d;val nz=dz/d
       val shift=(30-d)*.5f
       a.x+=nx*shift;a.z+=nz*shift;b.x-=nx*shift;b.z-=nz*shift
       val impulse=max(0f,(b.vx-a.vx)*nx+(b.vz-a.vz)*nz)*.73f
       a.vx+=nx*impulse;a.vz+=nz*impulse;b.vx-=nx*impulse;b.vz-=nz*impulse
      }else{
       val sign=if(dy>0)1f else -1f
       val shift=(7-abs(dy))*sign*.5f
       a.y+=shift;b.y-=shift
       val impulse=max(0f,(b.vy-a.vy)*sign)*.59f*sign
       a.vy+=impulse;b.vy-=impulse
       a.vx*=.93f;a.vz*=.93f;b.vx*=.93f;b.vz*=.93f
      }
     }
    }
    // Pair corrections can move both bodies, so constrain every coin last.
    for(a in coins){
     val radius=(65f-((a.y-152)*.7f).coerceIn(0f,20f))
     val dist=sqrt(a.x*a.x+a.z*a.z)
     if(dist>radius){
      val nx=a.x/dist;val nz=a.z/dist
      a.x=nx*radius;a.z=nz*radius
      val impulse=1.48f*max(0f,a.vx*nx+a.vz*nz)
      a.vx-=impulse*nx;a.vz-=impulse*nz
     }
     if(a.y<9){a.y=9f;a.vy=abs(a.vy)*.31f;a.vx*=.87f;a.vz*=.87f}
    }
   }
  }
 }
}
internal fun population(n:Long,goal:Long):Int=when{
 n<=0->0
 goal>0->ceil(96.0*n/goal).toInt().coerceIn(1,96)
 else->(1+ln(1+n/100.0)*9).toInt().coerceIn(1,96)
}

@Composable fun Jar(amount:Long,tips:Boolean,goal:Long){
 val model=remember(tips){Hopper()}
 val renderer=remember(tips){Glass(tips)}
 var tick by remember{mutableIntStateOf(0)}
 var wake by remember{mutableIntStateOf(0)}
 fun shake(){model.shake();wake++}
 LaunchedEffect(amount,goal,wake){
  val count=population(amount,goal)
  if(count==model.coins.size&&count>0&&wake==0)model.coins.last().vy=160f
  model.resize(count)
  var last=withFrameNanos{it}
  var elapsed=0f
  do{
   val now=withFrameNanos{it}
   val dt=((now-last)/1e9f).coerceAtMost(.05f)
   model.advance(dt);tick++;elapsed+=dt;last=now
  }while(elapsed<if(count>0)3.5f else 1.4f)
 }
 androidx.compose.foundation.Canvas(wide.height(282.dp)
  .semantics{contentDescription=if(tips)"3D tip jar" else "3D savings jar";onClick("Shake jar"){shake();true}}
  .pointerInput(model){detectTapGestures{shake()}}
  .pointerInput(model){detectDragGestures(onDragEnd={wake++}){change,move->
   change.consume()
   model.yaw+=move.x*5/size.width
   model.pitch=(model.pitch-move.y*1.6f/size.height).coerceIn(.08f,.75f)
   model.spin=(move.x*70/size.width).coerceIn(-3f,3f)
   tick++
  }}){
  tick
  renderer.draw(drawContext.canvas.nativeCanvas,size.width,size.height,model)
 }
}
