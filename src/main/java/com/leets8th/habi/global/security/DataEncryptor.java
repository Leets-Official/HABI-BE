package com.leets8th.habi.global.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

// 생일처럼 DB에 그대로 남기면 안 되는 값을 AES-256-GCM으로 암호화. 저장 형식: Base64(IV 12바이트 + 암호문)
@Slf4j
@Component
public class DataEncryptor {

    private static final int KEY_LENGTH = 32;
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    public DataEncryptor(@Value("${habi.crypto.key:}") String encodedKey, Environment environment) {
        this.key = new SecretKeySpec(loadKey(encodedKey, environment), "AES");
    }

    private byte[] loadKey(String encodedKey, Environment environment) {
        if (encodedKey.isBlank()) {
            if (environment.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("운영 환경에는 HABI_CRYPTO_KEY가 필요합니다.");
            }
            log.warn("HABI_CRYPTO_KEY is not set. Using a temporary key; encrypted data is unreadable after restart.");
            byte[] temporary = new byte[KEY_LENGTH];
            random.nextBytes(temporary);
            return temporary;
        }
        byte[] decoded = Base64.getDecoder().decode(encodedKey);
        if (decoded.length != KEY_LENGTH) {
            throw new IllegalStateException("HABI_CRYPTO_KEY는 32바이트를 Base64로 적은 값이어야 합니다.");
        }
        return decoded;
    }

    // 원본을 알 수 없게 바꾸되, 같은 값이면 항상 같은 결과. 생일처럼 경우의 수가 적은 값은
    // 일반 해시로는 전부 대입해서 찾을 수 있으므로 비밀 키가 들어가는 HMAC을 사용
    public String fingerprint(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getEncoded(), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("fingerprint|" + value).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("지문 계산에 실패했습니다.", e);
        }
    }

    public String encrypt(String plainText) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("암호화에 실패했습니다.", e);
        }
    }

    public String decrypt(String encoded) {
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, bytes, 0, IV_LENGTH));
            return new String(cipher.doFinal(bytes, IV_LENGTH, bytes.length - IV_LENGTH), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("복호화에 실패했습니다.", e);
        }
    }
}
