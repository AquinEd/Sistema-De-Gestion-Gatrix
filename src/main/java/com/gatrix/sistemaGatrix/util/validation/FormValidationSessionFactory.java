package com.gatrix.sistemaGatrix.util.validation;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FormValidationSessionFactory {
    private final ObjectProvider<FormValidationSession> provider;

    public FormValidationSession create() {
        return provider.getObject();
    }
}
