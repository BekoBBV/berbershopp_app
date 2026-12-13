package com.barbershop.support;

import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.springframework.mail.javamail.JavaMailSender;

import jakarta.mail.Address;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

/** Reads the emails a mocked JavaMailSender was asked to send. */
public final class SentMail {

    private SentMail() {
    }

    /** A mocked sender returns null messages; give it real (unsent) ones to fill in. */
    public static void giveRealMessages(JavaMailSender mailSender) {
        when(mailSender.createMimeMessage()).thenAnswer(call -> new MimeMessage((Session) null));
    }

    public static List<String> to(MimeMessage message) throws Exception {
        List<String> out = new ArrayList<>();
        for (Address a : message.getAllRecipients()) {
            out.add(a.toString());
        }
        return out;
    }

    /** The plain-text version */
    public static String text(MimeMessage message) throws Exception {
        message.saveChanges(); // writes the content-type headers the parts are matched by
        return part(message, "text/plain");
    }

    /** The HTML version */
    public static String html(MimeMessage message) throws Exception {
        message.saveChanges();
        return part(message, "text/html");
    }

    /** Whether the email carries an inline image with this content id (used as cid:... in the HTML) */
    public static boolean hasInline(MimeMessage message, String contentId) throws Exception {
        message.saveChanges();
        return findInline(message, "<" + contentId + ">");
    }

    private static boolean findInline(Part part, String contentId) throws Exception {
        if (part instanceof jakarta.mail.internet.MimePart mime && contentId.equals(mime.getContentID())) {
            return true;
        }
        if (part.getContent() instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                if (findInline(multipart.getBodyPart(i), contentId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String part(Part part, String type) throws Exception {
        Object content = part.getContent();
        if (content instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String found = part(multipart.getBodyPart(i), type);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
        return part.isMimeType(type) && content instanceof String s ? s : null;
    }
}
