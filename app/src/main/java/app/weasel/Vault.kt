package app.weasel

import java.security.KeyStore
import android.security.keystore.*
import android.util.Base64
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

object Vault {
    @Synchronized private fun key():SecretKey {
        val alias="weasel-v1"
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
            generateKey()
        }
    }
    fun encrypt(data:ByteArray):ByteArray {
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,key())
        return c.iv+c.doFinal(data)
    }
    fun decrypt(data:ByteArray):ByteArray {
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))
        return c.doFinal(data,12,data.size-12)
    }
    fun seal(s:String):String {
        if(s.isEmpty()) return ""
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,key())
        return Base64.encodeToString(c.iv+c.doFinal(s.toByteArray()),Base64.NO_WRAP)
    }
    fun open(s:String):String {
        if(s.isEmpty()) return ""
        val bytes=Base64.decode(s,Base64.NO_WRAP)
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
        return String(c.doFinal(bytes.copyOfRange(12,bytes.size)))
    }
}
