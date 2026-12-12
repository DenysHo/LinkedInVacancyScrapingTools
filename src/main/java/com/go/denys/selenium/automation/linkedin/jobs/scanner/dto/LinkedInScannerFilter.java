package com.go.denys.selenium.automation.linkedin.jobs.scanner.dto;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@ToString(callSuper = true, exclude = "linkedInUserPassword")
public class LinkedInScannerFilter extends ScannerFilter {

    /**
     * City, region or country as text ("Berlin", "München, Bayern, Deutschland") or a LinkedIn geoId ("105917283").
     * Ignored when {@link #geoId} is set. Empty = Germany.
     */
    @Builder.Default
    private String location = "";
    /**
     * LinkedIn geoId, the most reliable way to pick a city: copy it from the LinkedIn search URL ({@code geoId=...})
     * after choosing the city on linkedin.com.
     */
    private String geoId;
    /**
     * Search radius in kilometers around the city (LinkedIn's "distance" filter), e.g. 10, 25, 55, 100.
     * Null or 0 = LinkedIn default. Works only with a city, not with a whole country.
     */
    private Double radiusKm;
    /**
     * A complete LinkedIn job search URL copied from the browser, e.g.
     * {@code https://www.linkedin.com/jobs/search-results/?keywords=Entwickler&geoId=101282230&f_SAL=...}.
     * When set, the scanner opens exactly this search: keywords, location, geoId, radiusKm and timeRange are ignored,
     * every filter of the link itself (salary, date, remote, ...) stays.
     */
    private String searchUrl;
    /**
     * Apply this app's ad filters (position, language, German, required/excluded words, previous ads).
     * Null = yes for a normal search, no when {@link #searchUrl} is set. Duplicates are always removed.
     */
    private Boolean applyFilters;
    @Builder.Default
    private TimeRangeSelector timeRange = TimeRangeSelector.DAY;
    private String linkedInUserLogin;
    private String linkedInUserPassword;

    @Override
    public boolean shouldApplyFilters() {
        if (applyFilters != null) {
            return applyFilters;
        }
        return searchUrl == null || searchUrl.isBlank();
    }

}
