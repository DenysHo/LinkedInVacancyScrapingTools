package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the LinkedIn job search URL from the filter.
 * <p>
 * Location: known names are mapped to a LinkedIn geoId, a numeric value is used as geoId as is,
 * any other text is passed as {@code location=...} and LinkedIn resolves it itself (city, region, country).
 * An empty location means Germany (previous default).
 */
public final class LinkedInSearchUrl {

    static final String BASE_URL = "https://www.linkedin.com/jobs/search/";
    static final String GERMANY_GEO_ID = "101282230";

    private static final Map<String, String> GEO_IDS = Map.of(
            "germany", GERMANY_GEO_ID,
            "deutschland", GERMANY_GEO_ID,
            "de", GERMANY_GEO_ID,
            "ukraine", "102264497",
            "україна", "102264497",
            "украина", "102264497",
            "ua", "102264497"
    );

    private LinkedInSearchUrl() {
    }

    public static String build(LinkedInScannerFilter filter) {
        StringBuilder url = new StringBuilder(BASE_URL).append('?');

        TimeRangeSelector timeRange = filter.getTimeRange();
        if (timeRange != null && timeRange.getRange() != null) {
            url.append("f_TPR=").append(timeRange.getRange()).append('&');
        }

        url.append("keywords=").append(encode(filter.getKeywords()));
        url.append('&').append(locationParameter(filter.getLocation()));

        url.append("&origin=JOB_SEARCH_PAGE_JOB_FILTER")
                .append("&refresh=true")
                .append("&sortBy=R")
                .append("&position=1&pageNum=0");
        return url.toString();
    }

    static String locationParameter(String location) {
        String value = location == null ? "" : location.trim();
        if (value.isEmpty()) {
            return "geoId=" + GERMANY_GEO_ID;
        }
        if (value.matches("\\d+")) {
            return "geoId=" + value;
        }
        String geoId = GEO_IDS.get(value.toLowerCase(Locale.ROOT));
        return geoId != null ? "geoId=" + geoId : "location=" + encode(value);
    }

    private static String encode(String value) {
        // URLEncoder encodes a space as '+', LinkedIn's own URLs use %20
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
