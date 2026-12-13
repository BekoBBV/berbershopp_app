package com.barbershop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.barbershop.dto.BookingDto;
import com.barbershop.dto.CreateBookingRequest;
import com.barbershop.model.BookingStatus;
import com.barbershop.support.IntegrationTest;
import com.barbershop.support.SentMail;

import jakarta.mail.internet.MimeMessage;

/** Booking emails, with a fake mail server that records what would be sent. */
class BookingMailerTest extends IntegrationTest {

    @MockitoBean
    JavaMailSender mailSender;
    @Autowired
    BookingService bookingService;
    @Autowired
    BookingEmails emails;

    @BeforeEach
    void realMessages() {
        SentMail.giveRealMessages(mailSender);
    }

    @Test
    void confirmationAndCancellationAreEmailed() throws Exception {
        BookingDto booking = book("ivan@example.com");

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, timeout(2000)).send(sent.capture());
        MimeMessage confirmation = sent.getValue();
        assertThat(SentMail.to(confirmation)).containsExactly("ivan@example.com");
        assertThat(confirmation.getSubject()).contains(booking.code());
        // Both versions: plain text for simple mail apps, HTML like the confirmation page
        assertThat(SentMail.text(confirmation))
                .contains("Hi Ivan", booking.code(), "Skin Fade with Nia Banks", "€34", "2 hours", "/cancel");
        assertThat(SentMail.html(confirmation))
                .contains("You&#39;re on the list.", booking.code(), "Skin Fade with Nia Banks", "€34", "/cancel", "Manage booking",
                        "cid:scissors");
        assertThat(SentMail.hasInline(confirmation, "scissors")).isTrue(); // the wordmark's scissors icon

        bookingService.cancel(booking.code(), "0888123456", "mail-test");
        verify(mailSender, timeout(2000).times(2)).send(sent.capture());
        assertThat(sent.getValue().getSubject()).startsWith("Cancelled:");
        assertThat(SentMail.html(sent.getValue())).contains("Chair released.", booking.code(), "/book/service");
    }

    @Test
    void noEmailWithoutAnAddress() {
        book(null);
        verify(mailSender, after(500).never()).send(any(MimeMessage.class));
    }

    @Test
    void customerTextIsEscapedInTheHtml() {
        BookingDto booking = new BookingDto("FS-TEST01", BookingStatus.BOOKED, "Skin Fade", "b1", "Nia Banks",
                LocalDate.of(2026, 10, 20), LocalTime.of(10, 0), null, null, new BigDecimal("34"),
                "<b>Ivan</b>", null, "Short on top & <i>sides</i>", true, null);
        String html = emails.confirmation(booking).html();
        assertThat(html).contains("&lt;b&gt;Ivan&lt;/b&gt;", "Short on top &amp; &lt;i&gt;sides&lt;/i&gt;")
                .doesNotContain("<b>Ivan</b>", "{{");
    }

    @Test
    void pricesKeepCentsOnlyWhenNeeded() {
        assertThat(BookingEmails.euros(new BigDecimal("34.00"))).isEqualTo("34");
        assertThat(BookingEmails.euros(new BigDecimal("28.5"))).isEqualTo("28.50");
    }

    private BookingDto book(String email) {
        return bookingService.create(new CreateBookingRequest(service("Skin Fade").getId(), barber("Nia").getId(),
                TUESDAY, LocalTime.of(10, 0), "Ivan", "0888123456", email, null));
    }
}
