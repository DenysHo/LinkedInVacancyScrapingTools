package com.go.denys.selenium.automation.linkedin.jobs.scanner.service.filter;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.config.LangDetectConfig;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.Profile;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobAdFilterTest {

    private static final String EN_JAVA = "We are looking for a Java developer with Spring Boot experience. "
            + "You will build microservices, write clean code and work in an international team. Remote work is possible.";
    private static final String DE_JAVA = "Wir suchen einen Java Entwickler mit Erfahrung in Spring Boot. "
            + "Du entwickelst Microservices, schreibst sauberen Code und arbeitest in einem internationalen Team in Germany.";
    private static final String FR_JAVA = "Nous recherchons un développeur Java avec une expérience de Spring Boot. "
            + "Vous développerez des microservices et travaillerez dans une équipe internationale.";

    private final JobAdFilter<LinkedInScannerFilter, JobAd> jobAdFilter = new JobAdFilter<>(null);

    @BeforeAll
    static void loadLanguageProfiles() throws Exception {
        LangDetectConfig.loadProfiles();
    }

    @Test
    void filtersSeniorArchitectAndTeamLeadPositions() {
        List<JobAd> result = jobAdFilter.filter(List.of(
                ad("1", "Java Developer", EN_JAVA),
                ad("2", "Senior Java Developer", EN_JAVA),
                ad("3", "Software Architect Java", EN_JAVA),
                ad("4", "Team Lead Java", EN_JAVA),
                ad("5", "Middle/Senior Java Developer", EN_JAVA)
        ), filter());

        assertThat(result).extracting(JobAd::getId).containsExactly("1", "5");
    }

    @Test
    void filtersDescriptionsWithoutJavaOrRequiringGerman() {
        List<JobAd> result = jobAdFilter.filter(List.of(
                ad("1", "Developer", EN_JAVA),
                ad("2", "Developer", "We are looking for a Python developer with Django experience and good communication."),
                ad("3", "Developer", "Java developer wanted, fluent German is required for daily work with customers."),
                ad("4", "Developer", "")
        ), javaFilter());

        assertThat(result).extracting(JobAd::getId).containsExactly("1", "4");
    }

    @Test
    void withoutRequiredWordsNonJavaAdsAreKept() {
        // before: java/spring was hard coded, so an "IT Support" search returned nothing
        List<JobAd> result = jobAdFilter.filter(List.of(
                ad("1", "IT Support Specialist", "We are looking for an IT support specialist for our office: Windows, Office 365, hardware and networks."),
                ad("2", "Java Developer", EN_JAVA)
        ), filter());

        assertThat(result).extracting(JobAd::getId).containsExactly("1", "2");
    }

    @Test
    void requiredWordsAreWholeWordsInTitleOrDescription() {
        LinkedInScannerFilter filter = filter();
        filter.setRequiredWords(List.of("java", "IT Support"));

        List<JobAd> result = jobAdFilter.filter(List.of(
                ad("1", "Frontend Developer", "We build web apps with JavaScript, TypeScript and React for our customers."),
                ad("2", "Backend Developer", "Our stack is Java/Spring Boot and PostgreSQL, deployed on Kubernetes in the cloud."),
                ad("3", "IT Support (m/w/d)", "Helpdesk, Windows clients, Microsoft 365 administration and hardware for 200 users."),
                ad("4", "Python Developer", "We are looking for a Python developer with Django experience and good communication."),
                ad("5", "Developer", "")
        ), filter);

        assertThat(result).extracting(JobAd::getId).containsExactly("2", "3", "5");
    }

    @Test
    void excludedTitleWordsAndSeniorSwitch() {
        LinkedInScannerFilter filter = filter();
        filter.setExcludedTitleWords(List.of("Werkstudent"));
        filter.setSkipSeniorPositions(false);

        List<JobAd> result = jobAdFilter.filter(List.of(
                ad("1", "Werkstudent IT Support", EN_JAVA),
                ad("2", "Senior Java Developer", EN_JAVA)
        ), filter);

        assertThat(result).extracting(JobAd::getId).containsExactly("2");
    }

    @Test
    void germanRequiredCanBeAllowed() {
        LinkedInScannerFilter filter = filter();
        filter.setSkipGermanRequired(false);
        String desc = "IT support specialist wanted, fluent German is required for daily work with customers.";

        assertThat(jobAdFilter.filter(List.of(ad("1", "IT Support", desc)), filter)).hasSize(1);
        assertThat(jobAdFilter.filter(List.of(ad("1", "IT Support", desc)), filter())).isEmpty();
    }

    @Test
    void removesDuplicatesAndKeepsOrder() {
        List<JobAd> ads = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            ads.add(ad(String.valueOf(i), "Java Developer", EN_JAVA));
        }
        ads.add(ad("dup", "Java Developer", EN_JAVA, ads.get(3).getUrl()));

        List<JobAd> result = jobAdFilter.filter(ads, filter());

        assertThat(result).hasSize(20);
        assertThat(result).extracting(JobAd::getId)
                .containsExactlyElementsOf(ads.subList(0, 20).stream().map(JobAd::getId).toList());
    }

    @Test
    void keepsOnlyDescriptionsInProfileLanguages() {
        List<JobAd> ads = List.of(ad("en", "Java Developer", EN_JAVA), ad("de", "Java Developer", DE_JAVA),
                ad("fr", "Java Developer", FR_JAVA), ad("empty", "Java Developer", ""));

        assertThat(jobAdFilter.filterLanguagesDescriptionJobs(ads, filter(Profile.EN)))
                .extracting(JobAd::getId).containsExactly("en", "empty");

        // DE used to be ignored completely
        assertThat(jobAdFilter.filterLanguagesDescriptionJobs(ads, filter(Profile.DE)))
                .extracting(JobAd::getId).containsExactly("de", "empty");

        assertThat(jobAdFilter.filterLanguagesDescriptionJobs(ads, filter()))
                .extracting(JobAd::getId).containsExactly("en", "de", "fr", "empty");
    }

    @Test
    void searchUrlTurnsFiltersOffExceptDuplicates() {
        LinkedInScannerFilter filter = javaFilter();
        filter.setSearchUrl("https://www.linkedin.com/jobs/search-results/?keywords=Entwickler");
        List<JobAd> ads = List.of(
                ad("1", "Senior Entwickler", "Wir suchen einen Entwickler, sehr gute Deutschkenntnisse in German erforderlich."),
                ad("2", "Python Developer", "We are looking for a Python developer with Django experience and good communication."),
                ad("dup", "Python Developer", "", "https://www.linkedin.com/jobs/view/2/"));

        assertThat(jobAdFilter.filter(ads, filter)).extracting(JobAd::getId).containsExactly("1", "2");

        // filters on: senior + German and non-Java are dropped, the ad without a description is kept
        filter.setApplyFilters(true);
        assertThat(jobAdFilter.filter(ads, filter)).extracting(JobAd::getId).containsExactly("dup");
    }

    private static LinkedInScannerFilter javaFilter() {
        LinkedInScannerFilter filter = filter();
        filter.setRequiredWords(List.of("java", "spring"));
        return filter;
    }

    private static LinkedInScannerFilter filter(Profile... profiles) {
        LinkedInScannerFilter filter = new LinkedInScannerFilter();
        filter.setPrevious(false);
        filter.setUniqueness(true);
        filter.setProfiles(List.of(profiles));
        return filter;
    }

    private static JobAd ad(String id, String title, String description) {
        return ad(id, title, description, "https://www.linkedin.com/jobs/view/" + id + "/");
    }

    private static JobAd ad(String id, String title, String description, String url) {
        return JobAd.builder().id(id).title(title).description(description).url(url).build();
    }
}
