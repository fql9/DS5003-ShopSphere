package com.shop.service;

import com.shop.enums.OrderStatus;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;

/**
 * Builds and sends notification emails. All user-controlled values are HTML-escaped.
 * Invoked from NotificationEventListener (after commit, asynchronously); failures are logged, never thrown.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private static final String BRAND = "ShopSphere";

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:noreply@shopsphere.local}")
    private String from;

    @Value("${app.mail.support:support@shopsphere.local}")
    private String support;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String appUrl;

    public void sendHtmlMail(String to, String subject, String html) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setFrom(from, BRAND);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(msg);
            log.info("Email sent to {} | {}", to, subject);
        } catch (Exception e) {
            log.warn("Email to {} failed: {}", to, e.getMessage());
        }
    }

    public void sendWelcomeMail(String name, String email) {
        String html = layout("Welcome aboard, " + esc(name) + "!", "#1FAA70",
                "<p>Your " + BRAND + " account has been created. Start exploring our catalogue today.</p>",
                button("Start Shopping", appUrl() + "/products"));
        sendHtmlMail(email, "Welcome to " + BRAND, html);
    }

    public void sendOrderPlacedMail(String name, String email, Long orderId, BigDecimal total, String currency) {
        String html = layout("Order placed", "#1FAA70",
                "<p>Hello <b>" + esc(name) + "</b>,</p>"
                        + "<p>Thanks for your order <b>#" + orderId + "</b>. Total: <b>"
                        + esc(currency) + " " + esc(String.valueOf(total)) + "</b>.</p>"
                        + "<p>We will notify you as it is confirmed, shipped and delivered.</p>",
                button("View My Orders", appUrl() + "/orders"));
        sendHtmlMail(email, "Order #" + orderId + " placed - " + BRAND, html);
    }

    public void sendOrderStatusMail(String name, String email, Long orderId, OrderStatus status) {
        String title;
        String color;
        String body;
        switch (status) {
            case CONFIRMED -> {
                title = "Order confirmed";
                color = "#1565C0";
                body = "has been confirmed and is being prepared.";
            }
            case SHIPPED -> {
                title = "Order shipped";
                color = "#1565C0";
                body = "is on its way to you.";
            }
            case DELIVERED -> {
                title = "Order delivered";
                color = "#1FAA70";
                body = "has been delivered. We hope you enjoy your purchase!";
            }
            case CANCELLED -> {
                title = "Order cancelled";
                color = "#C62828";
                body = "has been cancelled. This course demo does not process real payments or refunds.";
            }
            default -> {
                return; // PENDING: no notification
            }
        }
        String html = layout(title, color,
                "<p>Hello <b>" + esc(name) + "</b>,</p><p>Your order <b>#" + orderId + "</b> " + body + "</p>",
                button("View My Orders", appUrl() + "/orders"));
        sendHtmlMail(email, title + " - Order #" + orderId + " - " + BRAND, html);
    }

    // ---- helpers -----------------------------------------------------------

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }

    private String appUrl() {
        return appUrl.endsWith("/") ? appUrl.substring(0, appUrl.length() - 1) : appUrl;
    }

    private String button(String label, String url) {
        return "<div style='text-align:center;margin-top:24px;'><a href='" + esc(url)
                + "' style='background:#C9A24B;color:#fff;text-decoration:none;padding:12px 28px;"
                + "border-radius:8px;font-weight:bold;'>" + esc(label) + "</a></div>";
    }

    private String layout(String title, String color, String body, String cta) {
        return "<html><body style='margin:0;background:#f4f6f9;font-family:Arial,sans-serif;'>"
                + "<table width='600' align='center' cellpadding='0' cellspacing='0' "
                + "style='background:#fff;margin:24px auto;border-radius:12px;overflow:hidden;'>"
                + "<tr><td style='background:#0B0B0C;color:#fff;padding:22px;text-align:center;font-size:22px;'>"
                + BRAND + "</td></tr>"
                + "<tr><td style='padding:28px;color:#444;font-size:15px;line-height:1.6;'>"
                + "<div style='background:" + color + ";color:#fff;border-radius:8px;padding:14px 18px;"
                + "font-size:18px;font-weight:bold;margin-bottom:18px;'>" + title + "</div>"
                + body + cta
                + "<hr style='border:none;border-top:1px solid #eee;margin:28px 0;'/>"
                + "<p style='font-size:13px;color:#777;'>Need help? <a href='mailto:" + esc(support) + "'>"
                + esc(support) + "</a></p>"
                + "</td></tr></table></body></html>";
    }
}
