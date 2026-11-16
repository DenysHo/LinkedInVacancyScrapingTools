package com.go.denys.selenium.automation.linkedin.jobs.scanner.config;

import com.cybozu.labs.langdetect.DetectorFactory;
import com.cybozu.labs.langdetect.LangDetectException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the language profiles for langdetect from the classpath (profiles/*.txt),
 * so it works from the IDE, from the jar and in Docker (the old relative path src/main/resources/profiles did not).
 */
@Component
public class LangDetectConfig {

    private static final Logger logger = LoggerFactory.getLogger(LangDetectConfig.class);

    /** Profile files in src/main/resources/profiles. */
    public static final List<String> PROFILE_LANGUAGES = List.of("de", "en", "fr", "ru", "uk");

    private static boolean loaded;

    @PostConstruct
    public void init() {
        try {
            loadProfiles();
            logger.info("Language profiles successfully loaded: {}", PROFILE_LANGUAGES);
        } catch (LangDetectException | UncheckedIOException e) {
            logger.error("An error occurred while loading language profiles: {}", e.getMessage(), e);
        }
    }

    /** Idempotent: DetectorFactory throws if the same profile is loaded twice. */
    public static synchronized void loadProfiles() throws LangDetectException {
        if (loaded) {
            return;
        }
        List<String> profiles = new ArrayList<>();
        for (String language : PROFILE_LANGUAGES) {
            String resource = "profiles/" + language + ".txt";
            try (InputStream in = LangDetectConfig.class.getClassLoader().getResourceAsStream(resource)) {
                if (in == null) {
                    throw new UncheckedIOException(new IOException("Language profile not found on the classpath: " + resource));
                }
                profiles.add(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException("Could not read language profile " + resource, e);
            }
        }
        DetectorFactory.loadProfile(profiles);
        loaded = true;
    }
}
