package com.krickbuzz.live.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** High-confidence local guard used only while the configured AI moderator is unavailable. */
@Component
public class ChatModerationFallback {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Set<String> BLOCKED_WORDS = Set.of(
            "abusive", "asshole", "bastard", "bitch", "chutiya", "cunt", "fuck", "harami",
            "idiot", "madarchod", "moron", "motherfucker", "shit", "stupid", "threat"
    );
    private static final Set<String> BLOCKED_PHRASES = Set.of(
            "kill you", "beat you", "rape you", "bomb threat", "death threat"
    );

    public void requireAllowed(String text) {
        String normalized = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        boolean blocked = WORD.matcher(normalized).results().map(m -> m.group()).anyMatch(BLOCKED_WORDS::contains)
                || BLOCKED_PHRASES.stream().anyMatch(normalized::contains);
        if (blocked) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "This message was blocked by chat moderation.");
    }
}
