package com.campusnest.mail;

import java.time.Instant;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin view of sent emails. Bodies are only present when no SMTP server is configured (local demo). */
@RestController
public class OutboxController {

    private final OutboxEmailRepository outbox;
    private final Mailer mailer;

    public OutboxController(OutboxEmailRepository outbox, Mailer mailer) {
        this.outbox = outbox;
        this.mailer = mailer;
    }

    public record EmailView(Long id, String to, String subject, String body, String purpose, Instant createdAt,
            Instant sentAt, String failure) {
    }

    public record OutboxView(boolean sendsRealEmail, List<EmailView> emails) {
    }

    @GetMapping("/api/v1/admin/outbox")
    @Transactional(readOnly = true)
    public OutboxView list() {
        return new OutboxView(mailer.sendsRealEmail(), outbox.findTop50ByOrderByCreatedAtDesc().stream()
                .map(e -> new EmailView(e.getId(), e.getToAddress(), e.getSubject(), e.getBody(), e.getPurpose(),
                        e.getCreatedAt(), e.getSentAt(), e.getFailure()))
                .toList());
    }
}
