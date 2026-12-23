package com.itsm.admin.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "itsm.bootstrap-admin")
public record BootstrapAdminProperties(
    boolean enabled,
    String username,
    String email,
    String displayName,
    String password
) {
}
