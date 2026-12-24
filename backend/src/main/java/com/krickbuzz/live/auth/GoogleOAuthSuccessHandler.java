package com.krickbuzz.live.auth;

import com.krickbuzz.live.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

@Component
public class GoogleOAuthSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {
    private final AuthService auth;
    private final String frontendUrl;

    public GoogleOAuthSuccessHandler(AuthService auth, @Value("${app.frontend-url}") String frontendUrl) {
        this.auth = auth;
        URI uri = URI.create(frontendUrl.trim());
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("APP_FRONTEND_URL must be a trusted absolute HTTP(S) origin or base path");
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        if (!(authentication.getPrincipal() instanceof OAuth2User google)) {
            response.sendRedirect(failureRedirect());
            return;
        }
        Object verifiedValue = google.getAttributes().getOrDefault("email_verified", google.getAttributes().get("verified_email"));
        boolean verified = Boolean.TRUE.equals(verifiedValue) || "true".equalsIgnoreCase(String.valueOf(verifiedValue));
        AuthService.AuthResponse result = auth.loginWithGoogle(
                String.valueOf(google.getAttributes().getOrDefault("sub", google.getAttributes().getOrDefault("id", ""))),
                String.valueOf(google.getAttributes().getOrDefault("email", "")),
                verified,
                String.valueOf(google.getAttributes().getOrDefault("name", "")));
        var oauthSession = request.getSession(false);
        if (oauthSession != null) oauthSession.invalidate();
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        // URL fragments are not sent in HTTP requests or referrer headers. The React app
        // immediately removes this fragment after exchanging it for the user profile.
        response.sendRedirect(frontendUrl + "/login#access_token="
                + UriUtils.encode(result.token(), StandardCharsets.UTF_8));
    }

    public String failureRedirect() { return frontendUrl + "/login?oauth_error=google"; }
}
