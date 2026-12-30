
package com.smartsight.app.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {

    private const val ITERATIONS = 210_000
    private const val KEY_LENGTH = 256
    private const val SALT_LENGTH = 16

    private fun generateHash(
        password: CharArray,
        salt: ByteArray
    ): ByteArray {
        val spec = PBEKeySpec(
            password,
            salt,
            ITERATIONS,
            KEY_LENGTH
        )

        return try {
            val factory = SecretKeyFactory.getInstance(
                "PBKDF2WithHmacSHA1"
            )
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun hashPassword(
        password: CharArray
    ): Pair<ByteArray, ByteArray> {
        val salt = ByteArray(SALT_LENGTH)
        SecureRandom().nextBytes(salt)

        return try {
            Pair(generateHash(password, salt), salt)
        } finally {
            password.fill('\u0000')
        }
    }

    fun verifyPassword(
        password: CharArray,
        expectedHash: ByteArray,
        salt: ByteArray
    ): Boolean {
        return try {
            val actualHash = generateHash(password, salt)
            MessageDigest.isEqual(actualHash, expectedHash)
        } finally {
            password.fill('\u0000')
        }
    }
}
