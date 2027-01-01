package io.businesspocket

import android.graphics.*
import kotlin.math.*

// Orthographic camera. Glass is a surface of revolution, split at the silhouette
// so the coins sit between the back and front layers.
internal class Glass(val copper:Boolean){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val path=Path()
 private val matrix=Matrix()
 private val values=FloatArray(9)
 private var sy=0f
 private var cy=1f
 private var sp=0f
 private var cp=1f
 private val tint=if(copper)0xffffb190.toInt() else 0xff81f4d0.toInt()
 private val gold=if(copper)0xffeb8253.toInt() else 0xffffc537.toInt()
 private val dark=if(copper)0xff702508.toInt() else 0xff8a4604.toInt()
 private val white=Color.WHITE
 private val face=LinearGradient(-14f,-12f,12f,12f,intArrayOf(white,gold,0xffffedaa.toInt(),gold),null,Shader.TileMode.CLAMP)
 private val wall=LinearGradient(-90f,0f,90f,0f,intArrayOf(0x99a9efff.toInt(),0x1127afb3,0x33ffffff,0x04ffffff,0x03000000,0x22ffffff,0x995eb2ba.toInt()),floatArrayOf(0f,.07f,.13f,.24f,.72f,.91f,1f),Shader.TileMode.CLAMP)
 private val sky=RadialGradient(0f,-30f,188f,if(copper)0xff714032.toInt() else 0xff19635e.toInt(),0xff091d26.toInt(),Shader.TileMode.CLAMP)
 private val shadow=RadialGradient(0f,0f,110f,0xbb000000.toInt(),Color.TRANSPARENT,Shader.TileMode.CLAMP)
 private val heights=floatArrayOf(0f,2f,6f,12f,149f,159f,167f,179f,185f,197f,202f)
 private val radii=floatArrayOf(73f,81f,86f,88f,88f,86f,81f,69f,66f,66f,70f)
 private fun style(color:Int,width:Float=0f,shader:Shader?=null){
  p.style=if(width==0f)Paint.Style.FILL else Paint.Style.STROKE
  p.shader=shader;p.color=color;p.strokeWidth=width
 }
 private fun band(c:Canvas,a:Float,b:Float,color:Int,width:Float=0f,shader:Shader?=null){
  path.rewind()
  fun point(i:Int,t:Float,first:Boolean=false){
   val x=radii[i]*sin(t)
   val y=(100-heights[i])*cp+radii[i]*cos(t)*sp
   if(first)path.moveTo(x,y) else path.lineTo(x,y)
  }
  for(i in heights.indices)point(i,a,i==0)
  for(i in 1..36)point(heights.lastIndex,a+(b-a)*i/36)
  for(i in heights.lastIndex downTo 0)point(i,b)
  for(i in 1..36)point(0,b+(a-b)*i/36)
  path.close();style(color,width,shader);c.drawPath(path,p)
 }
 private fun depth(t:Token)=(t.z*cy-t.x*sy)*cp+t.y*sp
 private val ordered=ArrayList<Token>()
 private val order=Comparator<Token>{a,b->depth(a).compareTo(depth(b))}
 fun draw(c:Canvas,w:Float,h:Float,model:Hopper){
  c.save()
  c.translate(w*.5f,h*.5f)
  val k=min(w/240,h/305)
  c.scale(k,k)
  sy=sin(model.yaw);cy=cos(model.yaw);sp=sin(model.pitch);cp=cos(model.pitch)
  style(white,shader=sky);c.drawPaint(p)
  c.save();c.translate(0f,100*cp+8);c.scale(1.15f,sp+.12f)
  style(white,shader=shadow);c.drawCircle(0f,0f,110f,p);c.restore()
  fun ring(height:Float,r:Float,color:Int,stroke:Float){
   val y=(100-height)*cp
   style(color,stroke);c.drawOval(-r,y-r*sp,r,y+r*sp,p)
  }
  val half=PI.toFloat()/2
  band(c,half,3*half,0x2246c9d6)
  ring(3f,82f,0x7740b8bd,0f)
  ring(4f,82f,0x99ffffff.toInt(),2f)
  ring(202f,68f,0x66051d2a,0f)
  ring(202f,68f,0x82ffffff.toInt(),3f)
  ordered.clear();ordered.addAll(model.coins);ordered.sortWith(order)
  for(t in ordered)coin(c,t)
  band(c,-half,half,white,shader=wall)
  band(c,-half,half,0x99dcffff.toInt(),1.35f)
  band(c,-1.16f,-1.06f,0x44ffffff)
  band(c,.92f,.95f,0x55ffffff)
  for(i in 0..15){
   val angle=(model.yaw+i*PI/8).toFloat()
   if(cos(angle)>0)band(c,angle,angle+.009f,0x22ffffff)
  }
  for(y in listOf(190f,196f,202f)){
   val v=(100-y)*cp
   style(if(y==202f)tint else 0x99deffff.toInt(),if(y==202f)4f else 2f)
   c.drawArc(-70f,v-70*sp,70f,v+70*sp,0f,180f,false,p)
  }
  ring(202f,71f,0xddffffff.toInt(),1.2f)
  style(0x99ffffff.toInt(),3f);p.strokeCap=Paint.Cap.ROUND
  c.drawLine(-79f,-38f,-79f,19f,p)
  c.drawLine(81f,32f,81f,66f,p)
  c.restore()
 }
 private fun coin(c:Canvas,t:Token){
  val x=t.x*cy+t.z*sy
  val y=(100-t.y)*cp+(t.z*cy-t.x*sy)*sp
  if(t.y>245f)return
  val tilt=t.roll+.12f*sin(t.id*4f)
  val a=t.phase+atan2(sy,cy)
  val u=cos(a);val v=sin(a)
  val ca=cos(tilt);val sa=sin(tilt)
  val nx=v*sa;val ny=-cp*ca+sp*u*sa
  val side=if(sp*ca+cp*u*sa>0)1 else -1
  values[0]=u;values[1]=v*ca;values[3]=-v*sp;values[4]=u*ca*sp+sa*cp;values[8]=1f
  // Project successive disks along the cylinder axis to form the milled edge.
  for(i in -3..3){
   values[2]=x+i*nx*side;values[5]=y+i*ny*side
   matrix.setValues(values)
   c.save();c.concat(matrix)
   style(if(i==3)white else if(i==1)gold else dark,shader=if(i==3)face else null)
   c.drawCircle(0f,0f,15f,p)
   if(i==3){
    style(dark,1f);c.drawCircle(0f,0f,14.6f,p)
    style(0xffffefb8.toInt(),1f);c.drawCircle(0f,0f,12.4f,p)
    style(dark);p.textAlign=Paint.Align.CENTER;p.isFakeBoldText=true;p.textSize=13f
    c.drawText("1",0f,4f,p)
   }
   c.restore()
  }
 }
}
