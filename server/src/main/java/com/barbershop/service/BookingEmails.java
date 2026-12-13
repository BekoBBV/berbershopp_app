package com.barbershop.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import com.barbershop.config.BookingRules;
import com.barbershop.config.ShopInfo;
import com.barbershop.dto.BookingDto;

/**
 * Writes the booking emails. Each one has a plain-text version (for mail apps that don't show HTML)
 * and an HTML version styled like the site's confirmation page, from the layout in
 * resources/mail/booking-email.html.
 */
@Component
public class BookingEmails {

    /** One email, ready to send. */
    public record Email(String subject, String text, String html) {
    }

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);
    private static final String LIME = "#d9ff43", YELLOW = "#f7d83e", RED = "#ff4d50";
    /** Placeholders that hold ready-made HTML; every other value is escaped. */
    private static final Set<String> RAW = Set.of("mark", "rows", "codeBox");

    private final ShopInfo shop;
    private final BookingRules rules;
    private final String layout;

    public BookingEmails(ShopInfo shop, BookingRules rules) {
        this.shop = shop;
        this.rules = rules;
        try (InputStream in = new ClassPathResource("mail/booking-email.html").getInputStream()) {
            this.layout = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("The email layout mail/booking-email.html is missing", e);
        }
    }

    public Email confirmation(BookingDto b) {
        String subject = "Your " + shop.name() + " booking " + b.code();
        String text = """
                Hi %s,

                Your chair is locked in. See you soon!

                  Booking code:  %s
                  When:          %s
                  Service:       %s with %s
                  Price:         €%s (pay at the shop)
                  Where:         %s

                Need to cancel? You can do it online until %d hours before your appointment:
                %s/cancel
                You'll need your booking code and the phone number you booked with.

                %s · %s
                """.formatted(b.customerName(), b.code(), when(b), b.serviceName(), b.barberName(),
                euros(b.price()), shop.address(), cutoffHours(), shop.websiteUrl(), shop.name(), shop.phone());
        String html = page(subject, "Booking " + b.code() + ": " + b.serviceName() + " with " + b.barberName() + " on " + when(b) + ".",
                "&#10003;", "32px", LIME, LIME, "Chair locked", "You're on the list.",
                "Hi " + b.customerName() + ", your chair is locked in. See you soon!",
                details(b), codeBox(b.code()),
                shop.websiteUrl() + "/cancel", "Manage booking",
                "Online cancellation is free until " + cutoffHours() + " hours before your appointment.");
        return new Email(subject, text, html);
    }

    public Email reminder(BookingDto b) {
        String subject = "Reminder: " + shop.name() + " on " + when(b);
        String text = """
                Hi %s,

                A quick reminder of your appointment:

                  When:          %s
                  Service:       %s with %s
                  Price:         €%s (pay at the shop)
                  Where:         %s
                  Booking code:  %s

                Can't make it? Please cancel online until %d hours before, so someone else can take the chair:
                %s/cancel
                You'll need your booking code and the phone number you booked with.

                %s · %s
                """.formatted(b.customerName(), when(b), b.serviceName(), b.barberName(), euros(b.price()),
                shop.address(), b.code(), cutoffHours(), shop.websiteUrl(), shop.name(), shop.phone());
        String html = page(subject, b.serviceName() + " with " + b.barberName() + " tomorrow at " + b.time() + ".",
                "24H", "19px", YELLOW, YELLOW, "Appointment reminder", "See you tomorrow.",
                "Hi " + b.customerName() + ", a quick reminder: your chair is booked for tomorrow.",
                details(b), codeBox(b.code()),
                shop.websiteUrl() + "/cancel", "Manage booking",
                "Can't make it? Please cancel online until " + cutoffHours() + " hours before, so someone else can take the chair.");
        return new Email(subject, text, html);
    }

    public Email cancellation(BookingDto b) {
        String subject = "Cancelled: " + shop.name() + " booking " + b.code();
        String text = """
                Hi %s,

                Your booking %s on %s has been cancelled and the chair released.

                Book a new time whenever you're ready: %s

                %s · %s
                """.formatted(b.customerName(), b.code(), when(b), shop.websiteUrl(), shop.name(), shop.phone());
        String rows = row("Booking code", b.code()) + row("Was booked for", when(b))
                + row("Service & barber", b.serviceName() + " with " + b.barberName());
        String html = page(subject, "Booking " + b.code() + " on " + when(b) + " is cancelled.",
                "&#10005;", "30px", RED, RED, "Booking cancelled", "Chair released.",
                "Hi " + b.customerName() + ", your booking has been cancelled and the chair is free again.",
                rows, "",
                shop.websiteUrl() + "/book/service", "Book a new time",
                "Changed your mind? Pick any free time online, it only takes a minute.");
        return new Email(subject, text, html);
    }

    /** 34 → "34", 28.5 → "28.50" */
    static String euros(BigDecimal amount) {
        BigDecimal plain = amount.stripTrailingZeros();
        return plain.scale() <= 0 ? plain.toPlainString() : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String when(BookingDto b) {
        return DATE.format(b.date()) + " at " + b.time();
    }

    private long cutoffHours() {
        return rules.cancelCutoff().toHours();
    }

    /** The receipt rows, as on the confirmation page */
    private String details(BookingDto b) {
        String rows = row("Date & time", when(b))
                + row("Service & barber", b.serviceName() + " with " + b.barberName())
                + row("Location", shop.address())
                + row("Due at the shop", "€" + euros(b.price()));
        return b.notes() == null || b.notes().isBlank() ? rows : rows + row("Your note", b.notes());
    }

    private static String row(String label, String value) {
        return """
                <tr><td style="padding:14px 0;border-bottom:1px solid #3a3c3b;font-family:'Inter',Arial,Helvetica,sans-serif;">
                  <div style="font-size:10px;font-weight:700;letter-spacing:0.12em;text-transform:uppercase;color:#9b9e98;padding-bottom:4px;">%s</div>
                  <div style="font-size:15px;line-height:1.5;color:#f1eee5;">%s</div>
                </td></tr>
                """.formatted(esc(label), esc(value));
    }

    /** The yellow booking-code box from the confirmation page */
    private static String codeBox(String code) {
        return """
                <tr><td style="padding-top:26px;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" bgcolor="#232115" style="background:#232115;border:1px solid #9f8e39;">
                    <tr><td style="padding:22px 24px;font-family:'Inter',Arial,Helvetica,sans-serif;">
                      <div style="font-family:'Oswald','Arial Narrow',Arial,sans-serif;font-size:11px;font-weight:700;letter-spacing:0.16em;text-transform:uppercase;color:#f7d83e;">Booking code</div>
                      <div class="code" style="font-family:'Oswald','Arial Narrow',Arial,sans-serif;font-size:36px;font-weight:700;letter-spacing:0.08em;color:#f1eee5;padding:6px 0 8px;">%s</div>
                      <div style="font-size:12px;line-height:1.6;color:#c9cbc5;">Save this code. You'll need it with the phone number you booked with to view or cancel your booking.</div>
                    </td></tr>
                  </table>
                </td></tr>
                """.formatted(esc(code));
    }

    private String page(String subject, String preheader, String mark, String markSize, String markColor, String accent,
            String eyebrow, String title, String intro, String rows, String codeBox, String buttonUrl, String buttonLabel,
            String footnote) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("subject", subject);
        values.put("preheader", preheader);
        values.put("mark", mark);
        values.put("markSize", markSize);
        values.put("markColor", markColor);
        values.put("accent", accent);
        values.put("eyebrow", eyebrow);
        values.put("title", title);
        values.put("intro", intro);
        values.put("rows", rows);
        values.put("codeBox", codeBox);
        values.put("buttonUrl", buttonUrl);
        values.put("buttonLabel", buttonLabel);
        values.put("footnote", footnote);
        values.put("websiteUrl", shop.websiteUrl());
        values.put("shopName", shop.name());
        values.put("shopAddress", shop.address());
        values.put("shopPhone", shop.phone());
        String html = layout;
        for (Map.Entry<String, String> v : values.entrySet()) {
            html = html.replace("{{" + v.getKey() + "}}", RAW.contains(v.getKey()) ? v.getValue() : esc(v.getValue()));
        }
        if (html.contains("{{")) {
            throw new IllegalStateException("Email layout has a placeholder without a value");
        }
        return html;
    }

    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value, "UTF-8");
    }
}
