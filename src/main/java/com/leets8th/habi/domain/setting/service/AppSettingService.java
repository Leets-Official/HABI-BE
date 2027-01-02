package com.leets8th.habi.domain.setting.service;

import com.leets8th.habi.domain.setting.enums.SettingKey;
import com.leets8th.habi.domain.setting.repository.AppSettingRepository;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppSettingService {

    private final AppSettingRepository appSettingRepository;

    @Transactional(readOnly = true)
    public Set<SettingKey> findEnabled() {
        Set<String> enabledKeys = appSettingRepository.findEnabledKeys();
        return Arrays.stream(SettingKey.values())
                .filter(setting -> enabledKeys.contains(setting.getKey()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(SettingKey.class)));
    }

    public boolean isEnabled(SettingKey settingKey) {
        return findEnabled().contains(settingKey);
    }

    // 값과 변경 이력을 함께 저장
    @Transactional
    public void change(SettingKey settingKey, boolean enabled, String changedBy) {
        OffsetDateTime now = OffsetDateTime.now();
        appSettingRepository.upsert(settingKey.getKey(), enabled, now);
        appSettingRepository.insertHistory(settingKey.getKey(), enabled, changedBy, now);
    }
}
