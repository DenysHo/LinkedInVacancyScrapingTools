package com.go.denys.selenium.automation.linkedin.jobs.scanner.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.requests.LikedInRequest;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.TimeRangeSelector;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The Postman requests send radiusKm as a string from a collection variable, possibly empty. */
class LinkedInRequestJsonTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void readsNewFilterFields() throws Exception {
        LikedInRequest request = mapper.readValue("""
                {"filter": {"keywords": "IT Support", "location": "Berlin", "geoId": "105917283", "radiusKm": "55",
                 "timeRange": "MONTH", "requiredWords": ["support"], "excludedTitleWords": ["werkstudent"],
                 "skipSeniorPositions": false, "skipGermanRequired": false, "description": true}}""", LikedInRequest.class);

        LinkedInScannerFilter filter = request.getFilter();
        assertThat(filter.getRadiusKm()).isEqualTo(55.0);
        assertThat(filter.getGeoId()).isEqualTo("105917283");
        assertThat(filter.getTimeRange()).isEqualTo(TimeRangeSelector.MONTH);
        assertThat(filter.getRequiredWords()).containsExactly("support");
        assertThat(filter.getExcludedTitleWords()).containsExactly("werkstudent");
        assertThat(filter.isSkipSeniorPositions()).isFalse();
        assertThat(filter.isSkipGermanRequired()).isFalse();
        assertThat(filter.isDescription()).isTrue();
    }

    @Test
    void emptyRadiusAndOldRequestsWork() throws Exception {
        LinkedInScannerFilter filter = mapper.readValue("""
                {"filter": {"keywords": "Java Developer", "location": "Germany", "geoId": "", "radiusKm": ""}}""",
                LikedInRequest.class).getFilter();

        assertThat(filter.getRadiusKm()).isNull();
        assertThat(filter.getRequiredWords()).isEmpty();
        assertThat(filter.isSkipSeniorPositions()).isTrue();
        assertThat(filter.isSkipGermanRequired()).isTrue();
        assertThat(filter.getTimeRange()).isEqualTo(TimeRangeSelector.DAY);
        assertThat(filter.isDescription()).isFalse();
    }
}
