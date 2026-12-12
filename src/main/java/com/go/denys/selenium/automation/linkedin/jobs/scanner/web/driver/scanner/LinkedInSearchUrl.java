package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.math.RoundingMode;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Builds the LinkedIn job search URL from the filter, in the same form as linkedin.com itself:
 * {@code /jobs/search-results/?keywords=IT%20Support&geoId=105917283&distance=34.175404&f_TPR=r604800}.
 * <p>
 * Location: {@code geoId} wins; otherwise known names are mapped to a geoId, a numeric value is used as geoId as is,
 * any other text is passed as {@code location=...} and LinkedIn resolves it itself (city, region, country).
 * An empty location means Germany (previous default).
 * <p>
 * Radius: LinkedIn's {@code distance} parameter is in miles (the site shows km: 55 km = distance=34.175404),
 * so {@code radiusKm} is converted. Before, the radius could not be set at all.
 */
public final class LinkedInSearchUrl {

    static final String BASE_URL = "https://www.linkedin.com/jobs/search-results/";
    static final String GERMANY_GEO_ID = "101282230";
    static final double KM_PER_MILE = 1.609344;

    private static final Pattern PERCENT_ENCODED = Pattern.compile("%[0-9A-Fa-f]{2}");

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
        if (filter.getSearchUrl() != null && !filter.getSearchUrl().isBlank()) {
            return fromUserUrl(filter.getSearchUrl());
        }
        StringBuilder url = new StringBuilder(BASE_URL).append('?');

        url.append("keywords=").append(encode(decodeIfEncoded(filter.getKeywords())));
        url.append('&').append(locationParameter(filter.getGeoId(), filter.getLocation()));

        String distance = distanceMiles(filter.getRadiusKm());
        if (distance != null) {
            url.append("&distance=").append(distance);
        }

        TimeRangeSelector timeRange = filter.getTimeRange();
        if (timeRange != null && timeRange.getRange() != null) {
            url.append("&f_TPR=").append(timeRange.getRange());
        }

        url.append("&origin=JOB_SEARCH_PAGE_JOB_FILTER")
                .append("&refresh=true")
                .append("&sortBy=R");
        return url.toString();
    }

    /** Parameters that only point at one opened ad in the browser, not part of the search. */
    private static final Set<String> NOT_SEARCH_PARAMETERS = Set.of("currentJobId");

    /**
     * Uses a LinkedIn job search URL copied from the browser as is. Only https://(www.)linkedin.com/jobs/... is
     * accepted, "&amp;amp;" (copied from HTML) becomes "&amp;" and currentJobId is removed.
     */
    static String fromUserUrl(String searchUrl) {
        String value = searchUrl.trim().replace("&amp;", "&");
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("searchUrl is not a valid URL: " + e.getMessage(), e);
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean linkedIn = host.equals("linkedin.com") || host.endsWith(".linkedin.com");
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !linkedIn || !path.startsWith("/jobs/")) {
            throw new IllegalArgumentException("searchUrl must be a LinkedIn job search link like "
                    + "https://www.linkedin.com/jobs/search-results/?keywords=...");
        }
        String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                .filter(parameter -> !parameter.isEmpty())
                .filter(parameter -> !NOT_SEARCH_PARAMETERS.contains(parameter.split("=", 2)[0]))
                .collect(Collectors.joining("&"));
        return "https://" + host + path + (query.isEmpty() ? "" : "?" + query);
    }

    static String locationParameter(String location) {
        return locationParameter(null, location);
    }

    static String locationParameter(String geoId, String location) {
        if (geoId != null && !geoId.isBlank()) {
            return "geoId=" + encode(geoId.trim());
        }
        String value = location == null ? "" : location.trim();
        if (value.isEmpty()) {
            return "geoId=" + GERMANY_GEO_ID;
        }
        if (value.matches("\\d+")) {
            return "geoId=" + value;
        }
        String knownGeoId = GEO_IDS.get(value.toLowerCase(Locale.ROOT));
        return knownGeoId != null ? "geoId=" + knownGeoId : "location=" + encode(value);
    }

    /** km -> miles with 6 decimals like LinkedIn (55 -> "34.175404"), null for no radius. */
    static String distanceMiles(Double radiusKm) {
        if (radiusKm == null || radiusKm <= 0) {
            return null;
        }
        return BigDecimal.valueOf(radiusKm / KM_PER_MILE)
                .setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }

    /** "Java%20Developer" (old Postman requests) was encoded a second time into "Java%2520Developer". */
    static String decodeIfEncoded(String value) {
        if (value == null || !PERCENT_ENCODED.matcher(value).find()) {
            return value;
        }
        try {
            return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return value;
        }
    }

    private static String encode(String value) {
        // URLEncoder encodes a space as '+', LinkedIn's own URLs use %20
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
