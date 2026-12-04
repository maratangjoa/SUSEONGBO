package com.ssb.scheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ssb.scheduler.common.ApiException;

/** 메일 발송. app.mail.enabled=false 이면 서버 로그에만 출력(개발용) */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final ApplicationEventPublisher events;
    private final boolean enabled;
    private final String from;
    private final String fromName;

    public MailService(ObjectProvider<JavaMailSender> mailSender, ApplicationEventPublisher events,
                       @Value("${app.mail.enabled}") boolean enabled,
                       @Value("${app.mail.from}") String from,
                       @Value("${app.mail.from-name:수성보}") String fromName) {
        this.mailSender = mailSender;
        this.events = events;
        this.enabled = enabled;
        this.from = from;
        this.fromName = fromName;
    }

    /** 메일 한 통 */
    public record Mail(String to, String subject, String text) {
    }

    /**
     * DB 저장이 끝난 뒤 백그라운드로 발송.
     * 회원이 있든 없든 응답 시간이 같아져서, 응답 속도로 회원 여부를 알아낼 수 없다.
     */
    public void sendLater(String to, String subject, String text) {
        events.publishEvent(new Mail(to, subject, text));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMail(Mail mail) {
        try {
            send(mail.to(), mail.subject(), mail.text());
        } catch (Exception e) {
            log.error("메일 백그라운드 발송 실패: to={}", mail.to(), e);
        }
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
            // 받는 사람 메일함에 '수성보 <noreply@suseongbo.com>' 처럼 보이게 (한글 이름은 UTF-8 로 인코딩)
            jakarta.mail.internet.MimeMessage msg = sender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper =
                    new org.springframework.mail.javamail.MimeMessageHelper(msg, false, "UTF-8");
            if (fromName == null || fromName.isBlank()) {
                helper.setFrom(from);
            } else {
                helper.setFrom(from, fromName);
            }
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, false);
            sender.send(msg);
        } catch (Exception e) {
            log.error("메일 발송 실패", e);
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "MAIL_FAILED",
                    "메일 발송에 실패했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }
}
