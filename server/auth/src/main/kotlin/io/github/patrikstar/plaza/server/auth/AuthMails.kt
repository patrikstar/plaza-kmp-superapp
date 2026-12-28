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

    fun resetCode(email: String, code: String) = Mail(
        to = email,
        subject = "$code is your Plaza code",
        text = """
            Your code to set a new Plaza password: $code

            It works for ${AuthRules.CODE_LIFETIME.inWholeMinutes} minutes. If this wasn't you, ignore this email and tell nobody the code: your password stays as it is.
        """.trimIndent(),
    )

    fun passwordChanged(email: String) = Mail(
        to = email,
        subject = "Your Plaza password was changed",
        text = """
            The password of your Plaza account was changed in the app. All your other devices are signed out.

            If this wasn't you, set a new password right away: "Forgot password?" on the sign-in screen.
        """.trimIndent(),
    )

    /** Instead of a code, like [emailTaken]: the app doesn't say that the email is unknown. */
    fun nothingToReset(email: String) = Mail(
        to = email,
        subject = "There is no Plaza account with this email",
        text = """
            Somebody asked for a new Plaza password for this email, but it has no account.

            If this was you, try the other emails you use, or sign up. If not, there is nothing to do.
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
