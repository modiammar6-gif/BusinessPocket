package io.businesspocket

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.*

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JarTest{
 @Test fun fillShakeAndWithdraw(){
  Assert.assertEquals(0,population(0,0))
  Assert.assertEquals(48,population(5000,10000))
  Assert.assertEquals(96,population(15000,10000))
  val m=Hopper()
  m.resize(96)
  repeat(220){m.advance(.016f)}
  m.shake()
  repeat(220){m.advance(.016f)}
  Assert.assertTrue(m.coins.all{it.y in 9f..180f&&hypot(it.x,it.z)<65.1f})
  for(tips in listOf(false,true)){
   val bitmap=Bitmap.createBitmap(640,564,Bitmap.Config.ARGB_8888)
   Glass(tips).draw(Canvas(bitmap),640f,564f,m)
   File("build/"+(if(tips)"tips" else "savings")+".png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
   m.resize(45)
   m.pitch=.52f
   repeat(180){m.advance(.016f)}
  }
  m.resize(0)
  Assert.assertTrue(m.coins.isEmpty())
 }
}
