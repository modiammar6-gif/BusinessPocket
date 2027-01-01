package io.businesspocket

import androidx.room.*
import android.security.keystore.*
import java.security.*
import javax.crypto.*
import javax.crypto.spec.*
import org.json.*

@Entity data class Vault(@PrimaryKey val id:Int=1,val data:ByteArray)
@Dao abstract class Records {
 @Query("SELECT * FROM Vault ORDER BY id") abstract fun chunks():List<Vault>
 @Query("DELETE FROM Vault") abstract fun clear()
 @Insert abstract fun insert(parts:List<Vault>)
 fun read():ByteArray? {
  val rows=chunks()
  if(rows.isEmpty())return null
  return java.io.ByteArrayOutputStream().apply{rows.forEach{write(it.data)}}.toByteArray()
 }
 @Transaction open fun save(bytes:ByteArray){
  clear()
  insert(bytes.indices.step(262144).map{Vault(it,bytes.copyOfRange(it,minOf(it+262144,bytes.size)))})
 }
}
@Database(entities=[Vault::class],version=1,exportSchema=false)
abstract class Books:RoomDatabase(){abstract fun records():Records}

fun deviceKey():Key {
 val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 return ks.getKey("books",null) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply{
  init(KeyGenParameterSpec.Builder("books",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
 }.generateKey()
}
fun seal(key:Key,data:ByteArray)=Cipher.getInstance("AES/GCM/NoPadding").run{
 init(Cipher.ENCRYPT_MODE,key)
 iv+doFinal(data)
}
fun openVault(key:Key,data:ByteArray)=Cipher.getInstance("AES/GCM/NoPadding").run{
 init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,data,0,12))
 doFinal(data,12,data.size-12)
}
fun derive(pass:String,salt:ByteArray)=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
 .generateSecret(PBEKeySpec(pass.toCharArray(),salt,210000,256)).encoded
fun salt()=ByteArray(16).also{SecureRandom().nextBytes(it)}
fun backup(pass:String,data:ByteArray):ByteArray {
 val s=salt()
 return s+seal(SecretKeySpec(derive(pass,s),"AES"),data)
}
fun restore(pass:String,data:ByteArray)=openVault(SecretKeySpec(derive(pass,data.copyOf(16)),"AES"),data.copyOfRange(16,data.size))
fun JSONArray.rows()=(0 until length()).map{getJSONObject(it)}
fun business(name:String)=JSONObject().put("name",name).put("items",JSONArray()).put("events",JSONArray())
