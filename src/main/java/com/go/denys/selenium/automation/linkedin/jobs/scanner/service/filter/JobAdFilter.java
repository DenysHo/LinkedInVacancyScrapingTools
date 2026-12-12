package com.go.denys.selenium.automation.linkedin.jobs.scanner.service.filter;

import com.cybozu.labs.langdetect.Detector;
import com.cybozu.labs.langdetect.DetectorFactory;
import com.cybozu.labs.langdetect.LangDetectException;
import com.cybozu.labs.langdetect.Language;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.Profile;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.db.JobAdHistoryService;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.go.denys.selenium.automation.linkedin.jobs.scanner.enums.JobLevel.*;

@Service
@Data
@NoArgsConstructor
public class JobAdFilter<F extends ScannerFilter, A extends JobAd> {

    private static final Logger logger = LoggerFactory.getLogger(JobAdFilter.class);

    private JobAdHistoryService jobAdHistoryService;
    protected int adsCountForLogging;

    @Autowired
    public JobAdFilter(JobAdHistoryService jobAdHistoryService) {
        this.jobAdHistoryService = jobAdHistoryService;
    }

    public List<A> filter(List<A> jobs, F filter) {
        adsCountForLogging = jobs.size();
        if (!filter.shouldApplyFilters()) {
            logger.info("Ad filters are off (search by URL or applyFilters=false), only duplicates are removed");
            List<A> result = filterDuplicates(jobs);
            logFilter("Uniqueness", result.size());
            return result;
        }
        logger.info("Ad filters: requiredWords={}, excludedTitleWords={}, skipSeniorPositions={}, skipGermanRequired={}, profiles={}",
                filter.getRequiredWords(), filter.getExcludedTitleWords(), filter.isSkipSeniorPositions(),
                filter.isSkipGermanRequired(), filter.getProfiles());
        List<A> result = jobs;
        if (filter.isSkipSeniorPositions()) {
            result = filterPosition(result);
            logFilter("Position", result.size());
        }
        result = filterExcludedTitleWords(result, filter.getExcludedTitleWords());
        logFilter("Excluded title words", result.size());
        result = filterLanguagesDescriptionJobs(result, filter);
        logFilter("Language", result.size());
        if (filter.isSkipGermanRequired()) {
            result = filterGermanRequired(result);
            logFilter("German required", result.size());
        }
        result = filterRequiredWords(result, filter.getRequiredWords());
        logFilter("Required words", result.size());
        if (filter.isUniqueness()) {
            result = filterDuplicates(result);
            logFilter("Uniqueness", result.size());
        }
        if (filter.isPrevious()) {
            result = filterByPreviousTimes(result);
            logFilter("Previous Times", result.size());
        }

        return result;
    }

    protected void logFilter(String filter, int adsCountAfterFiler) {
        String format = "Filtered %s: %s";
        logger.info(String.format(format, filter, adsCountForLogging - adsCountAfterFiler));
        adsCountForLogging = adsCountAfterFiler;
    }

    private List<A> filterByPreviousTimes(List<A> result) {
        result = result.stream()
                .filter(j -> !jobAdHistoryService.checkIfRecordExists(j.getUrl(), j.getDescription()))
                .toList();
        return result;
    }

    /** Keeps the first ad per url, in the original order (the HashMap used before shuffled the ads). */
    private List<A> filterDuplicates(List<A> result) {
        return result.stream()
                .collect(Collectors.toMap(
                        JobAd::getUrl,  // use field Url as a key
                        obj -> obj,
                        (existing, replacement) -> existing,
                        LinkedHashMap::new))
                .values()
                .stream().toList();
    }

    /** Descriptions shorter than this are treated as missing (not loaded) and are not checked. */
    private static final int MIN_DESCRIPTION_LENGTH = 10;

    private static boolean hasDescription(JobAd job) {
        return job.getDescription() != null && job.getDescription().length() >= MIN_DESCRIPTION_LENGTH;
    }

    /** Skips ads that require German: the description mentions "german" but not "english" (previous behaviour). */
    private List<A> filterGermanRequired(List<A> result) {
        return result.stream()
                .filter(j -> {
                    if (!hasDescription(j)) {
                        return true;
                    }
                    String desc = j.getDescription().toLowerCase(Locale.ROOT);
                    boolean kept = (!desc.contains("german") || desc.contains("english") || desc.contains("germany"))
                            && !desc.contains("german and english") && !desc.contains("english and german");
                    if (!kept) {
                        logger.debug("Filtered {} by German required", j.getId());
                    }
                    return kept;
                })
                .toList();
    }

    /**
     * Keeps ads whose title or description contains at least one of the words (whole word, case ignored).
     * "java" matches "Java", "Java/Spring", "Java17" but not "JavaScript". Empty list = every ad is kept.
     * An ad without a loaded description is checked by its title only and kept if the title does not match either,
     * because the description may simply not have been loaded.
     */
    List<A> filterRequiredWords(List<A> result, List<String> requiredWords) {
        List<Pattern> patterns = wordPatterns(requiredWords);
        if (patterns.isEmpty()) {
            return result;
        }
        return result.stream()
                .filter(j -> {
                    if (containsAny(j.getTitle(), patterns) || !hasDescription(j)) {
                        return true;
                    }
                    boolean kept = containsAny(j.getDescription(), patterns);
                    if (!kept) {
                        logger.debug("Filtered {} by required words {}", j.getId(), requiredWords);
                    }
                    return kept;
                })
                .toList();
    }

    List<A> filterExcludedTitleWords(List<A> result, List<String> excludedTitleWords) {
        List<Pattern> patterns = wordPatterns(excludedTitleWords);
        if (patterns.isEmpty()) {
            return result;
        }
        return result.stream()
                .filter(j -> {
                    boolean kept = !containsAny(j.getTitle(), patterns);
                    if (!kept) {
                        logger.debug("Filtered {} by excluded title words {}", j.getId(), excludedTitleWords);
                    }
                    return kept;
                })
                .toList();
    }

    /** Whole word: no letter right before or after, so "java" does not match "javascript". */
    static List<Pattern> wordPatterns(List<String> words) {
        if (words == null) {
            return List.of();
        }
        return words.stream()
                .filter(word -> word != null && !word.isBlank())
                .map(word -> Pattern.compile("(?<!\\p{L})" + Pattern.quote(word.trim()) + "(?!\\p{L})",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE))
                .toList();
    }

    private static boolean containsAny(String text, List<Pattern> patterns) {
        return text != null && patterns.stream().anyMatch(pattern -> pattern.matcher(text).find());
    }

    private List<A> filterPosition(List<A> jobs) {
        return jobs.stream().filter(j -> {
            String title = j.getTitle() == null ? "" : j.getTitle().toLowerCase(Locale.ROOT);
            boolean senior = title.contains(SENIOR.getLevel());
            boolean architect = title.contains(ARCHITECT.getLevel());
            boolean teamLead = title.contains(TEAM_LEAD.getLevel());
            boolean middle = title.contains(MIDDLE.getLevel());
            boolean junior = title.contains(JUNIOR.getLevel());
            boolean result = !senior && !architect && !teamLead || middle || junior;

            if (!result) {
                StringBuilder builder = new StringBuilder();
                if (senior) {
                    builder.append(" ").append(SENIOR.getLevel());
                } else if (architect) {
                    builder.append(" ").append(ARCHITECT.getLevel());
                } else if (teamLead) {
                    builder.append(" ").append(TEAM_LEAD.getLevel());
                }

                logger.debug(String.format("Filtered %s by Position contains%s", j.getId(), builder));
            }
            return result;
        }).toList();
    }

    /** A language counts as present in the description from this probability. */
    static final double LANGUAGE_MIN_PROBABILITY = 0.2;
    /** Descriptions with a noticeable French part are always skipped. */
    static final double FRENCH_MAX_PROBABILITY = 0.3;

    /**
     * Keeps an ad if its description is written (at least partly) in one of the languages of {@code filter.profiles}.
     * Without profiles or without a description every ad is kept. Ads with a French part are skipped.
     * <p>
     * Before: DE in profiles was ignored (only en/ru/uk were checked) and a detection error was logged as info.
     */
    public List<A> filterLanguagesDescriptionJobs(List<A> jobs, F filter) {
        if (filter.getProfiles() == null || filter.getProfiles().isEmpty()) {
            return jobs;
        }
        Set<String> allowedLanguages = filter.getProfiles().stream()
                .map(Profile::getCode)
                .collect(Collectors.toSet());

        return jobs.stream()
                .filter(job -> isInAllowedLanguage(job, allowedLanguages))
                .collect(Collectors.toList());
    }

    private boolean isInAllowedLanguage(A job, Set<String> allowedLanguages) {
        if (job.getDescription() == null || job.getDescription().isBlank()) {
            return true;
        }
        try {
            Detector detector = DetectorFactory.create();
            detector.append(job.getDescription());
            List<Language> languages = detector.getProbabilities();

            boolean containsFrench = languages.stream()
                    .anyMatch(lang -> lang.lang.equals("fr") && lang.prob > FRENCH_MAX_PROBABILITY);
            if (containsFrench) {
                logger.debug("Filtered {} by language: French", job.getId());
                return false;
            }

            boolean allowed = languages.stream()
                    .anyMatch(lang -> allowedLanguages.contains(lang.lang) && lang.prob > LANGUAGE_MIN_PROBABILITY);
            if (!allowed) {
                logger.debug("Filtered {} by language: {}", job.getId(), languages);
            }
            return allowed;
        } catch (LangDetectException e) {
            logger.warn("Language detection failed for {}, ad is kept: {}", job.getId(), e.getMessage());
            return true;
        }
    }
}
