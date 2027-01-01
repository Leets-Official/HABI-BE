package com.leets8th.habi.domain.setting.repository;

import com.leets8th.habi.domain.setting.entity.AppSetting;
import java.time.OffsetDateTime;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AppSettingRepository extends JpaRepository<AppSetting, String> {

    @Query(nativeQuery = true, value = "SELECT setting_key FROM app_setting WHERE value = CAST('true' AS jsonb)")
    Set<String> findEnabledKeys();

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO app_setting (setting_key, value, updated_at)
            VALUES (:key, to_jsonb(CAST(:enabled AS boolean)), :now)
            ON CONFLICT (setting_key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at
            """)
    void upsert(String key, boolean enabled, OffsetDateTime now);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO app_setting_history (setting_key, value, changed_by, changed_at)
            VALUES (:key, to_jsonb(CAST(:enabled AS boolean)), :changedBy, :now)
            """)
    void insertHistory(String key, boolean enabled, String changedBy, OffsetDateTime now);
}
