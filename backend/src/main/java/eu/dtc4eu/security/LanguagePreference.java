package eu.dtc4eu.security;

import eu.dtc4eu.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves the caller's interface language on their account, so it follows them to
 * other browsers and devices. Plain SQL, like {@link PasswordChangeGate}, to keep
 * the frozen security↔user cycle (ArchUnit) unchanged.
 */
@Component
@RequiredArgsConstructor
public class LanguagePreference {

    private final NamedParameterJdbcTemplate jdbc;
    private final AuditService auditService;

    @Transactional
    public void save(Long userId, String language) {
        jdbc.update("update users set preferred_lang = :language where id = :id",
                new MapSqlParameterSource("id", userId).addValue("language", language));
        auditService.success(userId, "CHANGE_LANGUAGE", "user", userId);
    }
}
