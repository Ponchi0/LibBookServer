package com.samsung.api.server;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.Properties;

/**
 * SMTP sender (optional). Configure via env vars:
 * SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASS, SMTP_FROM.
 */
public final class EmailSender {

    /** Запрет создания экземпляров. */
    private EmailSender() {
    }

    /** Проверяет, заданы ли все переменные окружения SMTP. */
    public static boolean isConfigured() {
        return notBlank(System.getenv("SMTP_HOST"))
                && notBlank(System.getenv("SMTP_PORT"))
                && notBlank(System.getenv("SMTP_USER"))
                && notBlank(System.getenv("SMTP_PASS"))
                && notBlank(System.getenv("SMTP_FROM"));
    }

    /** Отправляет письмо с кодом подтверждения на указанный адрес. */
    public static void sendVerificationCode(String toEmail, String purpose, String code) throws Exception {
        String host = System.getenv("SMTP_HOST");
        String port = System.getenv("SMTP_PORT");
        String user = System.getenv("SMTP_USER");
        String pass = System.getenv("SMTP_PASS");
        String from = System.getenv("SMTP_FROM");

        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", port);
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        Session session = Session.getInstance(props, new Authenticator() {
            /** Возвращает учётные данные SMTP из переменных окружения. */
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(user, pass);
            }
        });

        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(from));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail, false));
        msg.setSubject("LibBookServer code (" + purpose + ")", "UTF-8");
        msg.setText("Ваш код подтверждения: " + code, "UTF-8");
        Transport.send(msg);
    }

    /** Проверяет, что строка не {@code null} и не пустая после trim. */
    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}

