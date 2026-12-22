package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.server.common.Mail

internal object AuthMails {

    fun signInCode(email: String, code: String) = Mail(
        to = email,
        subject = "$code is your Plaza code",
        text = """
            Your code to sign in to Plaza: $code

            It works for ${AuthRules.CODE_LIFETIME.inWholeMinutes} minutes. If this wasn't you, somebody knows your password.
        """.trimIndent(),
    )

    fun signUpCode(email: String, code: String) = Mail(
        to = email,
        subject = "$code is your Plaza code",
        text = """
            Welcome to Plaza! Your code to finish the registration: $code

            It works for ${AuthRules.CODE_LIFETIME.inWholeMinutes} minutes. If this wasn't you, ignore this email.
        """.trimIndent(),
    )

    /** Instead of a code: the app shows the same screen for a taken email, only its owner learns the difference. */
    fun emailTaken(email: String) = Mail(
        to = email,
        subject = "You already have a Plaza account",
        text = """
            Somebody tried to register in Plaza with this email, but it already has an account.

            If this was you, go back and sign in with your password. If not, there is nothing to do.
        """.trimIndent(),
    )
}
