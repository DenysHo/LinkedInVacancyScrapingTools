package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LinkedInSearchUrlTest {

    @Test
    void buildsUrlWithTimeRangeEncodedKeywordsAndGeoId() {
        String url = LinkedInSearchUrl.build(filter("Java & Spring Developer", "", TimeRangeSelector.WEEK));

        assertThat(url).startsWith("https://www.linkedin.com/jobs/search-results/?keywords=Java%20%26%20Spring%20Developer&geoId=101282230&f_TPR=r604800&");
    }

    @Test
    void buildsUrlLikeLinkedInWithCityGeoIdAndRadius() {
        // reference (LinkedIn itself rounds 55 km to 34.175404 miles, any value works): linkedin.com/jobs/search-results/?keywords=IT%20Support&geoId=105917283&distance=34.175404 (55 km)
        LinkedInScannerFilter filter = filter("IT Support", "Berlin", TimeRangeSelector.MONTH);
        filter.setGeoId("105917283");
        filter.setRadiusKm(55.0);

        assertThat(LinkedInSearchUrl.build(filter)).startsWith(
                "https://www.linkedin.com/jobs/search-results/?keywords=IT%20Support&geoId=105917283&distance=34.175416&f_TPR=r2592000&");
    }

    @Test
    void radiusWithCityName() {
        LinkedInScannerFilter filter = filter("IT Support", "München", TimeRangeSelector.WEEK);
        filter.setRadiusKm(25.0);

        assertThat(LinkedInSearchUrl.build(filter))
                .contains("&location=M%C3%BCnchen&distance=15.53428&f_TPR=r604800&");
    }

    @Test
    void searchUrlIsUsedAsIs() {
        String link = "https://www.linkedin.com/jobs/search-results/?currentJobId=4491298359&eBP=CwEAAAGi&refId=vTxw%2Fc3A%3D%3D"
                + "&keywords=Entwickler&origin=JOB_SEARCH_PAGE_LOCATION_SUGGESTION&geoId=101282230"
                + "&f_SAL=f_SA_id_227001%3A276001%2C277001%24f_SA_id_226001%3A273001";
        LinkedInScannerFilter filter = filter("Java", "Berlin", TimeRangeSelector.WEEK);
        filter.setRadiusKm(10.0);
        filter.setSearchUrl(link);

        assertThat(LinkedInSearchUrl.build(filter)).isEqualTo(
                "https://www.linkedin.com/jobs/search-results/?eBP=CwEAAAGi&refId=vTxw%2Fc3A%3D%3D"
                        + "&keywords=Entwickler&origin=JOB_SEARCH_PAGE_LOCATION_SUGGESTION&geoId=101282230"
                        + "&f_SAL=f_SA_id_227001%3A276001%2C277001%24f_SA_id_226001%3A273001");
    }

    @Test
    void searchUrlCopiedFromHtmlAndWrongUrls() {
        assertThat(LinkedInSearchUrl.fromUserUrl(" https://linkedin.com/jobs/search/?keywords=IT&amp;geoId=1 "))
                .isEqualTo("https://linkedin.com/jobs/search/?keywords=IT&geoId=1");
        assertThatThrownBy(() -> LinkedInSearchUrl.fromUserUrl("https://evil.com/jobs/search/?keywords=IT"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LinkedInSearchUrl.fromUserUrl("https://www.linkedin.com/feed/"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LinkedInSearchUrl.fromUserUrl("not a url"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void noRadiusNoDistance() {
        assertThat(LinkedInSearchUrl.distanceMiles(null)).isNull();
        assertThat(LinkedInSearchUrl.distanceMiles(0.0)).isNull();
        assertThat(LinkedInSearchUrl.build(filter("java", "", TimeRangeSelector.DAY))).doesNotContain("distance");
    }

    @Test
    void alreadyEncodedKeywordsAreNotEncodedTwice() {
        // old Postman requests sent "Java%20Developer" -> the URL had "Java%2520Developer"
        assertThat(LinkedInSearchUrl.build(filter("Java%20Developer", "", TimeRangeSelector.DAY)))
                .contains("keywords=Java%20Developer&");
        assertThat(LinkedInSearchUrl.build(filter("C++ 100%", "", TimeRangeSelector.DAY)))
                .contains("keywords=C%2B%2B%20100%25&");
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
        assertThat(LinkedInSearchUrl.locationParameter("105917283", "Berlin")).isEqualTo("geoId=105917283");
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
