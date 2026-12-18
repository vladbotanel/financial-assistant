package com.financialassistant.auth;

import com.financialassistant.common.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * Ruleaza inaintea fiecarui endpoint /api/**:
 * <ol>
 *   <li>cere un token valid (in afara de login / inregistrare);</li>
 *   <li>un USER poate lucra doar cu datele lui (userId, accountId, /api/accounts/{id} ...);</li>
 *   <li>gestionarea utilizatorilor si procesarea manuala a platilor sunt doar pentru ADMIN.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    private static final Set<String> PUBLIC = Set.of("/api/auth/login", "/api/auth/register", "/api/ai/status");

    private final AuthService authService;
    private final OwnershipChecker ownership;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (PUBLIC.contains(path)) return true;

        CurrentUser user = authService.resolve(AuthService.bearer(request.getHeader(HttpHeaders.AUTHORIZATION)));
        if (user == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Trebuie sa te autentifici");
        }
        request.setAttribute(CurrentUser.ATTRIBUTE, user);
        if (user.isAdmin()) return true;

        String[] parts = path.split("/"); // ["", "api", resursa, id, ...]
        String resource = parts.length > 2 ? parts[2] : "";
        Long id = parts.length > 3 ? parseId(parts[3]) : null;

        if (resource.equals("users")) {
            boolean ownProfile = id != null && id.equals(user.id());
            boolean allowed = ownProfile && ("GET".equals(request.getMethod()) || "PUT".equals(request.getMethod()));
            if (!allowed) throw new BusinessException(HttpStatus.FORBIDDEN, "Doar administratorul poate gestiona utilizatorii");
        }
        if (path.equals("/api/recurring-payments/process")) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Doar administratorul poate procesa manual platile");
        }
        if (id != null) ownership.checkResource(user, resource, id);

        // parametrii din URL, ex: ?userId=3&accountId=7
        request.getParameterMap().forEach((name, values) -> {
            if (OwnershipChecker.isReferenceField(name)) {
                for (String value : values) {
                    Long ref = parseId(value);
                    if (ref != null) ownership.checkField(user, name, ref);
                }
            }
        });
        return true;
    }

    private static Long parseId(String value) {
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
