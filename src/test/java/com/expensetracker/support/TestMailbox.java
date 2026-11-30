package com.expensetracker.support;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.awaitility.Awaitility.await;

/**
 * A JavaMailSender that keeps emails in memory instead of sending them.
 * Thread-safe list: emails are sent from @Async background threads.
 */
public class TestMailbox extends JavaMailSenderImpl {

    public record Mail(String to, String subject, String body) {
    }

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    private final List<Mail> mails = new CopyOnWriteArrayList<>();

    @Override
    protected void doSend(MimeMessage[] mimeMessages, Object[] originalMessages) {
        for (MimeMessage message : mimeMessages) {
            try {
                String to = ((InternetAddress) message.getAllRecipients()[0]).getAddress();
                mails.add(new Mail(to, message.getSubject(), text(message)));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    public void clear() {
        mails.clear();
    }

    public List<Mail> to(String email, String subjectContains) {
        return mails.stream().filter(m -> m.to().equals(email) && m.subject().contains(subjectContains)).toList();
    }

    /** Waits (emails are async) for an email and returns the newest match. */
    public Mail awaitMail(String email, String subjectContains) {
        await().atMost(Duration.ofSeconds(10)).until(() -> !to(email, subjectContains).isEmpty());
        return to(email, subjectContains).getLast();
    }

    /** The token from the link inside an email. */
    public static String tokenFrom(Mail mail) {
        Matcher m = TOKEN.matcher(mail.body());
        if (!m.find()) {
            throw new AssertionError("No token link in email: " + mail.subject());
        }
        return m.group(1);
    }

    /**
     * Check for multipart content FIRST: we skip the real send, so the message's
     * Content-Type header is never finalised (saveChanges) and still says text/plain.
     */
    private static String text(Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof Multipart multipart) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart body = multipart.getBodyPart(i);
                sb.append(text(body)).append('\n');
            }
            return sb.toString();
        }
        return content instanceof String s ? s : "";
    }
}
