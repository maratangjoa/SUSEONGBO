package com.ssb.scheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.ssb.scheduler.common.ApiException;

/** 메일 발송. app.mail.enabled=false 이면 서버 로그에만 출력(개발용) */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${app.mail.enabled}") boolean enabled,
                       @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    @jakarta.annotation.PostConstruct
    void warnIfDisabled() {
        if (!enabled) {
            log.warn("★ MAIL_ENABLED=false: 인증코드 메일이 실제로 발송되지 않고 서버 로그에만 찍힙니다. 배포 서버에서는 꼭 true 로 설정하세요.");
        }
    }

    public void send(String to, String subject, String text) {
        if (!enabled) {
            log.info("[메일 발송 생략(개발 모드)] to={} / {} / {}", to, subject, text);
            return;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("메일 설정(MAIL_HOST 등)이 없습니다.");
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(text);
            sender.send(msg);
        } catch (Exception e) {
            log.error("메일 발송 실패", e);
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "MAIL_FAILED",
                    "메일 발송에 실패했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }
}
