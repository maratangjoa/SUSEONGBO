package com.ssb.scheduler.service;

import java.io.IOException;
import java.security.GeneralSecurityException;

import org.jose4j.lang.JoseException;

import nl.martijndwars.webpush.AbstractPushService;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.HttpRequest;
import nl.martijndwars.webpush.Notification;

/**
 * web-push 라이브러리에서 '푸시 내용 암호화 + VAPID 서명'만 빌려 쓰는 클래스.
 * 실제 전송은 PushSender 가 JDK HttpClient 하나로 한다.
 * (라이브러리의 PushService.send 는 보낼 때마다 HTTP 클라이언트를 새로 만들고, 기다리는 시간 제한이 없음)
 */
class VapidRequestBuilder extends AbstractPushService<VapidRequestBuilder> {

    VapidRequestBuilder(String publicKey, String privateKey, String subject) throws GeneralSecurityException {
        super(publicKey, privateKey, subject);
    }

    /** 표준 암호화 방식(aes128gcm)으로 보낼 요청(주소·헤더·암호화된 내용)을 만듦 */
    HttpRequest build(Notification notification) throws GeneralSecurityException, IOException, JoseException {
        HttpRequest req = prepareRequest(notification, Encoding.AES128GCM);
        // aes128gcm 은 키를 Authorization(vapid t=…, k=…) 에 담음.
        // 라이브러리가 옛 방식(aesgcm)용 Crypto-Key 헤더(패딩 '=' 포함)도 같이 넣어서 빼 줌
        java.util.Map<String, String> headers = new java.util.HashMap<>(req.getHeaders());
        headers.remove("Crypto-Key");
        return new HttpRequest(req.getUrl(), headers, req.getBody());
    }
}
