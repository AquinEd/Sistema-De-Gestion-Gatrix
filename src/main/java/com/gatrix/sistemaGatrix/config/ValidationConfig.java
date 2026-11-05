package com.gatrix.sistemaGatrix.config;

import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

@Configuration
public class ValidationConfig {
    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public FormValidationSession formValidationSession() {
        return new FormValidationSession();
    }
}
