package com.financialassistant.auth;

import com.financialassistant.common.BusinessException;
import com.financialassistant.user.Role;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.security.Principal;

/** Utilizatorul autentificat pentru cererea curenta (pus de AuthInterceptor / WebSocketAuthInterceptor). */
public record CurrentUser(Long id, Role role) implements Principal {
    static final String ATTRIBUTE = CurrentUser.class.getName();

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public String getName() {
        return String.valueOf(id);
    }

    /** Utilizatorul cererii HTTP curente sau null (ex: apel din scheduler / din teste pe servicii). */
    public static CurrentUser orNull() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        return attrs == null ? null : (CurrentUser) attrs.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    }

    public static CurrentUser require() {
        CurrentUser user = orNull();
        if (user == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "Trebuie sa te autentifici");
        return user;
    }

    public static boolean currentIsAdmin() {
        CurrentUser user = orNull();
        return user != null && user.isAdmin();
    }
}
