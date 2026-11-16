package com.go.denys.selenium.automation.linkedin.jobs.scanner.enums;

/**
 * Languages a job description may be written in. {@code code} is the langdetect language code.
 */
public enum Profile {
    DE("German", "de"),
    EN("English", "en"),
    RU("Russian", "ru"),
    UK("Ukrainian", "uk");

    private final String language;
    private final String code;

    Profile(String language, String code) {
        this.language = language;
        this.code = code;
    }

    public String getLanguage() {
        return language;
    }

    public String getCode() {
        return code;
    }
}
