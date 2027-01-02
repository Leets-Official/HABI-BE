package com.leets8th.habi.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DataEncryptorTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void 암호화한_값을_되돌리고_같은_값도_매번_다르게_저장한다() {
        DataEncryptor encryptor = new DataEncryptor(KEY, new MockEnvironment());
        String first = encryptor.encrypt("1999-01-02");

        assertThat(first).isNotEqualTo(encryptor.encrypt("1999-01-02"));
        assertThat(encryptor.decrypt(first)).isEqualTo("1999-01-02");
    }

    @Test
    void 운영에서_키가_없으면_서버가_뜨지_않는다() {
        MockEnvironment prod = new MockEnvironment();
        prod.setActiveProfiles("prod");
        assertThatThrownBy(() -> new DataEncryptor("", prod)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 키_길이가_다르면_서버가_뜨지_않는다() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);
        assertThatThrownBy(() -> new DataEncryptor(shortKey, new MockEnvironment()))
                .isInstanceOf(IllegalStateException.class);
    }
}
