package com.example.gamingassistant

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object AuthenticatedProtocol {
    fun sign(secret: String, timestamp: Long, nonce: String, type: String, payload: String): String {
        val canonical = "$timestamp|$nonce|$type|$payload"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun verify(secret: String, timestamp: Long, nonce: String, type: String, payload: String, signature: String): Boolean {
        if (secret.length < 24 || kotlin.math.abs(System.currentTimeMillis() - timestamp) > 10_000L) return false
        val expected = sign(secret, timestamp, nonce, type, payload)
        return java.security.MessageDigest.isEqual(
            expected.toByteArray(Charsets.US_ASCII), signature.lowercase().toByteArray(Charsets.US_ASCII)
        )
    }
}
