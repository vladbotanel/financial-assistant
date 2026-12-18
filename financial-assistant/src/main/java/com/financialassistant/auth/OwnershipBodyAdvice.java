package com.financialassistant.auth;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;

/**
 * Verifica si corpul cererilor (JSON): un USER nu poate trimite userId / accountId / categoryId ...
 * care apartin altui utilizator (ex: sa adauge o tranzactie in contul altcuiva).
 */
@ControllerAdvice
public class OwnershipBodyAdvice extends RequestBodyAdviceAdapter {
    private final OwnershipChecker ownership;

    public OwnershipBodyAdvice(OwnershipChecker ownership) {
        this.ownership = ownership;
    }

    @Override
    public boolean supports(MethodParameter parameter, Type targetType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        return parameter.getParameterType().isRecord();
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
                                Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        CurrentUser user = CurrentUser.orNull();
        if (user == null || user.isAdmin() || body == null) return body;
        for (RecordComponent component : body.getClass().getRecordComponents()) {
            if (!OwnershipChecker.isReferenceField(component.getName())) continue;
            try {
                ownership.checkField(user, component.getName(), component.getAccessor().invoke(body));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return body;
    }
}
