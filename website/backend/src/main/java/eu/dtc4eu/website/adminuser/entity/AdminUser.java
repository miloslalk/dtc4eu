package eu.dtc4eu.website.adminuser.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "admin_users")
@Getter
@Setter
@NoArgsConstructor
public class AdminUser {

    public enum Role {ADMIN, EDITOR}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    /** Refresh tokens issued before this instant are refused; moved whenever the password is set (V5). */
    @Column(name = "tokens_valid_after")
    private OffsetDateTime tokensValidAfter;

    /** Set when the bootstrap password replaces the published seed; cleared by the user's own change (V6). */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    /** JWT iat has whole-second precision, so the cut-off is stored truncated and compared strictly. */
    public boolean acceptsTokenIssuedAt(java.util.Date issuedAt) {
        return tokensValidAfter == null
                || (issuedAt != null && !issuedAt.toInstant().isBefore(tokensValidAfter.toInstant()));
    }

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;
}
