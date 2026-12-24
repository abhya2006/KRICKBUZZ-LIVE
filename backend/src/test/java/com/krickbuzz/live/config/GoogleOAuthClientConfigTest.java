package com.krickbuzz.live.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleOAuthClientConfigTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(GoogleOAuthClientConfig.class);

    @Test
    void googleClientIsAbsentUntilBothCredentialsAreConfigured() {
        contextRunner.withPropertyValues("app.oauth.google.client-id=", "app.oauth.google.client-secret=")
                .run(context -> assertThat(context).doesNotHaveBean(ClientRegistrationRepository.class));
    }

    @Test
    void createsGoogleAuthorizationCodeRegistrationWhenConfigured() {
        contextRunner.withPropertyValues(
                        "app.oauth.google.client-id=client-id",
                        "app.oauth.google.client-secret=client-secret",
                        "app.oauth.google.redirect-uri=https://api.example.com/login/oauth2/code/google")
                .run(context -> {
                    assertThat(context).hasSingleBean(ClientRegistrationRepository.class);
                    ClientRegistrationRepository repository = context.getBean(ClientRegistrationRepository.class);
                    var google = repository.findByRegistrationId("google");
                    assertThat(google).isNotNull();
                    assertThat(google.getAuthorizationGrantType().getValue()).isEqualTo("authorization_code");
                    assertThat(google.getRedirectUri()).isEqualTo("https://api.example.com/login/oauth2/code/google");
                    assertThat(google.getScopes()).contains("email", "profile");
                });
    }
}
