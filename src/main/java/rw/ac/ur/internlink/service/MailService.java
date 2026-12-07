package rw.ac.ur.internlink.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import rw.ac.ur.internlink.config.AppProperties;
import rw.ac.ur.internlink.domain.User;

/** Sends email through SMTP. With MAIL_ENABLED=false, emails are written to the log instead. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final AppProperties props;

    public MailService(JavaMailSender sender, AppProperties props) {
        this.sender = sender;
        this.props = props;
    }

    @Async
    public void send(String to, EmailTemplates.Email email) {
        if (!props.mail().enabled()) {
            log.info("Email (MAIL_ENABLED=false) to={} subject=\"{}\"\n{}", to, email.subject(), email.text());
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(props.mail().from());
            helper.setTo(to);
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            sender.send(message);
        } catch (Exception e) {
            log.warn("Could not send email to {}: {}", to, e.getMessage());
        }
    }

    /** Sends only when the person keeps email notifications on. */
    public void notify(User user, EmailTemplates.Email email) {
        if (user.isEmailNotifications() && user.isEnabled()) {
            send(user.getEmail(), email);
        }
    }
}
