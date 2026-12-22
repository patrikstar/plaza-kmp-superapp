package io.github.patrikstar.plaza.server.common

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Mail(val to: String, val subject: String, val text: String)

/** Sends emails; `server:auth` provides it to the whole server. */
fun interface Mailer {
    /** Throws if the mail server doesn't accept [mail]. */
    suspend fun send(mail: Mail)
}

/**
 * Where emails go: Mailpit on a developer's machine, a mail service for a deployed server.
 *
 * @property user `null` when the mail server asks for no sign-in; with one, the connection must be encrypted.
 */
class MailConfig(val host: String, val port: Int, val from: String, val user: String?, val password: String?)

class SmtpMailer(private val config: MailConfig) : Mailer {

    private val session: Session = Session.getInstance(properties(), authenticator())

    override suspend fun send(mail: Mail) {
        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(config.from))
            setRecipient(Message.RecipientType.TO, InternetAddress(mail.to, true))
            setSubject(mail.subject, Charsets.UTF_8.name())
            setText(mail.text, Charsets.UTF_8.name())
        }
        withContext(Dispatchers.IO) { Transport.send(message) }
    }

    private fun properties() = Properties().apply {
        val signsIn = config.user != null
        put("mail.smtp.host", config.host)
        put("mail.smtp.port", config.port.toString())
        put("mail.smtp.auth", signsIn.toString())
        // Never send the mail account's password over an open connection.
        put("mail.smtp.starttls.required", signsIn.toString())
        put("mail.smtp.connectiontimeout", TIMEOUT_MILLIS)
        put("mail.smtp.timeout", TIMEOUT_MILLIS)
        put("mail.smtp.writetimeout", TIMEOUT_MILLIS)
    }

    private fun authenticator(): Authenticator? = config.user?.let { user ->
        object : Authenticator() {
            override fun getPasswordAuthentication() = PasswordAuthentication(user, config.password.orEmpty())
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = "5000"
    }
}
