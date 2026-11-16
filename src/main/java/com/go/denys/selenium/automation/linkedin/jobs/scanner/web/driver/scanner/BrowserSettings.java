package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

/**
 * Chrome settings, see scanner.* in application.properties.
 *
 * @param headless   run Chrome without a window (needed in Docker / on a server). A captcha / 2FA cannot be solved then.
 * @param profileDir Chrome user-data-dir. If set, cookies are kept between runs, so LinkedIn does not have to be
 *                   logged into on every scan (fewer captchas). Empty = a fresh temporary profile each time.
 */
public record BrowserSettings(boolean headless, String profileDir) {

    public static BrowserSettings defaults() {
        return new BrowserSettings(false, "");
    }

    public boolean hasProfileDir() {
        return profileDir != null && !profileDir.isBlank();
    }
}
