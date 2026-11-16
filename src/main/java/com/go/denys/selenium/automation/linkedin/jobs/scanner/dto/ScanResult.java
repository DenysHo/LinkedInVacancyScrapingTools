package com.go.denys.selenium.automation.linkedin.jobs.scanner.dto;

import lombok.*;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ScanResult<A extends JobAd> {

    /** Number of ads the site itself reports for the search ("99+ results" -> 99), 0 if unknown. */
    private int adsOnSite;
    private int adsFound;
    private int adsAfterFilter;
    private List<A> ads;
}
