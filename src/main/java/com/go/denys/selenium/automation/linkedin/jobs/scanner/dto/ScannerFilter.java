package com.go.denys.selenium.automation.linkedin.jobs.scanner.dto;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.Profile;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@ToString
public abstract class ScannerFilter {

    /** Search text sent to the site, e.g. "Java Developer", "IT Support". */
    @Builder.Default
    private String keywords = "";
    @Builder.Default
    private boolean uniqueness = true;
    @Builder.Default
    private boolean previous = true;
    @Builder.Default
    private int limit = 0;
    @Builder.Default
    private List<Profile> profiles = new ArrayList<>();

    /**
     * Ad is kept only if its title or description contains at least one of these words (whole word, case ignored).
     * Empty = no check. Before, "java"/"spring" was hard coded, so any other search lost all ads.
     * Example for Java: ["java", "spring"].
     */
    @Builder.Default
    private List<String> requiredWords = new ArrayList<>();

    /** Ad is skipped if its title contains one of these words (whole word, case ignored). Example: ["intern", "werkstudent"]. */
    @Builder.Default
    private List<String> excludedTitleWords = new ArrayList<>();

    /** Skip senior / architect / team lead positions unless the title also says middle or junior (previous behaviour). */
    @Builder.Default
    private boolean skipSeniorPositions = true;

    /** Skip ads whose description requires German (mentions "german" without "english") (previous behaviour). */
    @Builder.Default
    private boolean skipGermanRequired = true;

    /** true = the Excel file gets an extra last column "Description" with the full job description. */
    @Builder.Default
    private boolean description = false;

    /** false = only duplicates are removed, the other ad filters are skipped. */
    public boolean shouldApplyFilters() {
        return true;
    }

}
