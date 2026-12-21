package com.campusnest.mail;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends CampusNest's emails (B3/B4). Every email is recorded in the outbox.
 * - No SMTP server configured (spring.mail.host not set, the local demo): nothing leaves the machine;
 *   the full email is kept so an administrator can read it at /admin/outbox.
 * - SMTP configured: the email is sent, and the outbox keeps only who, what and when (not the link).
 */
@Service
public class Mailer {

    private final ObjectProvider<JavaMailSender> smtp;
    private final OutboxEmailRepository outbox;
    private final String from;

    public Mailer(ObjectProvider<JavaMailSender> smtp, OutboxEmailRepository outbox,
            @Value("${campusnest.mail.from}") String from) {
        this.smtp = smtp;
        this.outbox = outbox;
        this.from = from;
    }

    public boolean sendsRealEmail() {
        return smtp.getIfAvailable() != null;
    }

    // shortcut: sends inside the caller's transaction, so a slow SMTP server slows that request; fine at student-project load.
    public void send(String to, String subject, String body, String purpose) {
        JavaMailSender sender = smtp.getIfAvailable();
        OutboxEmail email = new OutboxEmail(to, subject, sender == null ? body : null, purpose);
        if (sender != null) {
            try {
                SimpleMailMessage m = new SimpleMailMessage();
                m.setFrom(from);
                m.setTo(to);
                m.setSubject(subject);
                m.setText(body);
                sender.send(m);
                email.markSent();
            } catch (MailException e) {
                email.markFailed(e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
        outbox.save(email);
    }
}
