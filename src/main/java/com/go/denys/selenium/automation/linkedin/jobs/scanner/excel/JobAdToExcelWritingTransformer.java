package com.go.denys.selenium.automation.linkedin.jobs.scanner.excel;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class JobAdToExcelWritingTransformer {

    public static final String GESCHICKT = "geschickt";
    public static final String PATTERN = "dd.MM.yyyy";

    /** Excel cannot hold more characters in one cell. */
    static final int MAX_CELL_LENGTH = 32_767;

    public List<List<String>> transform(List<JobAd> ads) {
        return transform(ads, false);
    }

    public List<List<String>> transform(List<JobAd> ads, boolean withDescription) {
        LocalDate currentDate = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(PATTERN);
        String formattedDate = currentDate.format(formatter);

        List<List<String>> result = new ArrayList<>();
        for (JobAd ad : ads) {
            List<String> list = new ArrayList<>();
            list.add(ad.getFirmaName());
            list.add(ad.getTitle());
            list.add(ad.getLocation());
            list.add(formattedDate);
            list.add(GESCHICKT);
            list.add(ad.getUrl());
            if (withDescription) {
                list.add(cellText(ad.getDescription()));
            }
            result.add(list);
        }

        return result;
    }

    static String cellText(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= MAX_CELL_LENGTH ? value : value.substring(0, MAX_CELL_LENGTH - 1) + "…";
    }
}
