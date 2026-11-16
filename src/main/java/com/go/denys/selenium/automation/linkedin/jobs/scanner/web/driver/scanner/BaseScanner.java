package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.exception.ScanException;
import lombok.Getter;
import lombok.Setter;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Setter
@Getter
public abstract class BaseScanner<F extends ScannerFilter, A extends JobAd> extends WebDriverScanner {

    private static final Logger logger = LoggerFactory.getLogger(BaseScanner.class);
    private static final DateTimeFormatter DEBUG_FILE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern FIRST_NUMBER = Pattern.compile("\\d[\\d.,\\s\\u00a0]*");

    protected F filter;

    /** Number of ads the site itself reports for the search (e.g. "99+ results" -> 99), 0 if unknown. */
    private int adCountOnSite;

    /** Where a screenshot and the HTML of the page are saved when a scan fails. Empty = do not save. */
    private String debugFolder = "";

    public BaseScanner() {
        super();
    }

    public BaseScanner(BrowserSettings browserSettings) {
        super(browserSettings);
    }

    /**
     * @throws ScanException if login, opening the search page or reading the job list failed.
     * A failed scan is never reported as an empty result.
     */
    public List<A> scan() {
        try {
            login();
            openJobAds();

            String jobAdCount = getAdCount();
            adCountOnSite = parseAdCount(jobAdCount);
            logger.info("The number of Ads is written on the website = {}", jobAdCount);

            List<A> jobAds = getJobList();
            logger.info("Count scanned Ads = {}", jobAds.size());
            return jobAds;
        } catch (ScanException e) {
            saveDebugInfo();
            throw e;
        } catch (Exception e) {
            saveDebugInfo();
            throw new ScanException("Scanning failed: " + e.getMessage(), e);
        } finally {
            getDriver().quit();
        }
    }

    /** "99+ results" -> 99, "1.234 Ergebnisse" -> 1234, anything else -> 0. */
    static int parseAdCount(String text) {
        if (text == null) {
            return 0;
        }
        Matcher matcher = FIRST_NUMBER.matcher(text);
        if (!matcher.find()) {
            return 0;
        }
        String digits = matcher.group().replaceAll("\\D", "");
        try {
            return digits.isEmpty() ? 0 : Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * Saves a screenshot and the page HTML, so a markup change on the site can be analysed afterwards.
     * Never throws: it must not hide the original error.
     */
    private void saveDebugInfo() {
        if (debugFolder == null || debugFolder.isBlank()) {
            return;
        }
        try {
            Path folder = Path.of(debugFolder);
            Files.createDirectories(folder);
            String name = "scan-failure-" + LocalDateTime.now().format(DEBUG_FILE_FORMATTER);

            Path html = folder.resolve(name + ".html");
            Files.writeString(html, getDriver().getPageSource(), StandardCharsets.UTF_8);

            if (getDriver() instanceof TakesScreenshot screenshotDriver) {
                Files.write(folder.resolve(name + ".png"), screenshotDriver.getScreenshotAs(OutputType.BYTES));
            }
            logger.warn("Page of the failed scan saved to {} (.html / .png), url: {}",
                    folder.resolve(name).toAbsolutePath(), getDriver().getCurrentUrl());
        } catch (Exception e) {
            logger.warn("Could not save the page of the failed scan: {}", e.getMessage());
        }
    }

    protected abstract List<A> getJobList();

    protected abstract void openJobAds();

    protected abstract String getAdCount();

    protected abstract void login();

}
