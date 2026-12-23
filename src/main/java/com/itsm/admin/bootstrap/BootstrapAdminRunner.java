package com.itsm.admin.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@EnableConfigurationProperties(BootstrapAdminProperties.class)
public class BootstrapAdminRunner implements ApplicationRunner {

    private final BootstrapAdminProperties properties;
    private final BootstrapAdminService bootstrapAdminService;

    public BootstrapAdminRunner(
        BootstrapAdminProperties properties,
        BootstrapAdminService bootstrapAdminService
    ) {
        this.properties = properties;
        this.bootstrapAdminService = bootstrapAdminService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.enabled()) {
            bootstrapAdminService.provisionIfEmpty(properties);
        }
    }
}
