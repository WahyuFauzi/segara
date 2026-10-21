package io.segara.domain.identity;

/**
 * Authorization role for a tenant user.
 *
 * <p>Roles follow the maker-checker model:
 * <ul>
 *   <li>{@link #MAKER} initiates payments and imports statements,</li>
 *   <li>{@link #CHECKER} approves/rejects payments and runs reconciliation,</li>
 *   <li>{@link #ADMIN} administers accounts, users and may perform every action.</li>
 * </ul>
 */
public enum Role {
    MAKER,
    CHECKER,
    ADMIN;

    /**
     * Spring Security authority name for this role (the {@code ROLE_} prefix is
     * what {@code hasRole(...)} expects).
     */
    public String authority() {
        return "ROLE_" + name();
    }
}
