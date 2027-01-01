package io.businesspocket

import org.junit.Assert.*
import org.junit.Test

class PocketTest {
 @Test fun amounts(){
  assertEquals(1234L,cents("12,34"))
  assertEquals(5L,cents(".05"))
  listOf("1.234","-1","0,01.2","100000001").forEach{assertTrue(runCatching{cents(it)}.isFailure)}
  assertEquals("SEK 1,000.01",money(100001))
 }
 @Test fun encryptedBackup(){
  val payload=ByteArray(600000){it.toByte()}
  val encoded=backup("test password",payload)
  assertArrayEquals(payload,restore("test password",encoded))
  assertTrue(runCatching{restore("wrong password",encoded)}.isFailure)
  encoded[48]=encoded[48].inc()
  assertTrue(runCatching{restore("test password",encoded)}.isFailure)
 }
 @Test fun chunking(){
  val db=object:Records(){
   var data=emptyList<Vault>()
   override fun chunks()=data
   override fun clear(){data=emptyList()}
   override fun insert(parts:List<Vault>){data=parts}
  }
  assertNull(db.read())
  val payload=ByteArray(3000000){it.toByte()}
  db.save(payload)
  assertArrayEquals(payload,db.read())
  db.save(byteArrayOf(1))
  assertArrayEquals(byteArrayOf(1),db.read())
 }
}
