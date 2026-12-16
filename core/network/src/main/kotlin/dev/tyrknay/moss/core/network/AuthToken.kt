package dev.tyrknay.moss.core.network

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Subsonic token authentication: t = md5(password + salt), salt is random per request.
 * The password itself never leaves the device.
 */
object AuthToken {

    private val random = SecureRandom()

    fun newSalt(): String {
        val bytes = ByteArray(8)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    fun token(password: String, salt: String): String =
        md5(password + salt)

    private fun md5(value: String): String =
        MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8)).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }
}
