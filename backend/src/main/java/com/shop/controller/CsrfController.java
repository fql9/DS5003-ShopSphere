package com.shop.controller;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Bootstraps CSRF protection for the SPA. Resolving the CsrfToken argument makes Spring Security
 * write the XSRF-TOKEN cookie; the body repeats the value for clients that cannot read cookies
 * cross-origin. Send it back on mutating requests as the X-XSRF-TOKEN header.
 */
@RestController
@RequestMapping("/api/csrf")
public class CsrfController {

    @GetMapping
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of(
                "headerName", token.getHeaderName(),
                "parameterName", token.getParameterName(),
                "token", token.getToken());
    }
}
