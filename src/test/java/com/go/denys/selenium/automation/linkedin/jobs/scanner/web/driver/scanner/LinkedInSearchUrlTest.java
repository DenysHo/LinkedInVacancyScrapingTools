package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LinkedInSearchUrlTest {

    @Test
    void buildsUrlWithTimeRangeEncodedKeywordsAndGeoId() {
        String url = LinkedInSearchUrl.build(filter("Java & Spring Developer", "", TimeRangeSelector.WEEK));

        assertThat(url).startsWith("https://www.linkedin.com/jobs/search/?f_TPR=r604800&keywords=Java%20%26%20Spring%20Developer&geoId=101282230&");
    }

    @Test
    void anyTimeDoesNotAddNullTimeRange() {
        String url = LinkedInSearchUrl.build(filter("java", "", TimeRangeSelector.ANY_TIME));

        assertThat(url).doesNotContain("f_TPR").doesNotContain("null");
    }

    @Test
    void resolvesLocation() {
        assertThat(LinkedInSearchUrl.locationParameter("Ukraine")).isEqualTo("geoId=102264497");
        assertThat(LinkedInSearchUrl.locationParameter(" germany ")).isEqualTo("geoId=101282230");
        assertThat(LinkedInSearchUrl.locationParameter(null)).isEqualTo("geoId=101282230");
        assertThat(LinkedInSearchUrl.locationParameter("90009714")).isEqualTo("geoId=90009714");
        assertThat(LinkedInSearchUrl.locationParameter("Berlin, Germany")).isEqualTo("location=Berlin%2C%20Germany");
    }

    @Test
    void parsesAdCountFromTheSite() {
        assertThat(BaseScanner.parseAdCount("99+ results")).isEqualTo(99);
        assertThat(BaseScanner.parseAdCount("1.234 Ergebnisse")).isEqualTo(1234);
        assertThat(BaseScanner.parseAdCount("1,234 results")).isEqualTo(1234);
        assertThat(BaseScanner.parseAdCount("0")).isZero();
        assertThat(BaseScanner.parseAdCount("no results")).isZero();
        assertThat(BaseScanner.parseAdCount(null)).isZero();
    }

    private static LinkedInScannerFilter filter(String keywords, String location, TimeRangeSelector timeRange) {
        LinkedInScannerFilter filter = new LinkedInScannerFilter();
        filter.setKeywords(keywords);
        filter.setLocation(location);
        filter.setTimeRange(timeRange);
        return filter;
    }
}
