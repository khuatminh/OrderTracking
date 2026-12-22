package com.example.ordertracking.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Gửi email nếu đã cấu hình SMTP (spring.mail.host), nếu không thì chỉ ghi log. */
@Slf4j
@Component
public class Mailer {
    private final ObjectProvider<JavaMailSender> sender;
    private final String from;

    public Mailer(ObjectProvider<JavaMailSender> sender, @Value("${app.mail.from:no-reply@localhost}") String from) {
        this.sender = sender;
        this.from = from;
    }

    public boolean enabled() {
        return sender.getIfAvailable() != null;
    }

    public void send(String to, String subject, String text) {
        JavaMailSender mail = sender.getIfAvailable();
        if (mail == null) {
            log.info("[mail chưa cấu hình] tới={} tiêu đề={}", to, subject);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mail.send(message);
    }
}
