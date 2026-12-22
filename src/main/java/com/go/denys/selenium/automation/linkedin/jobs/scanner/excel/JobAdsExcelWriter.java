package com.go.denys.selenium.automation.linkedin.jobs.scanner.excel;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class JobAdsExcelWriter {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH-mm");
    private static final List<String> headers;
    public static final String FILE_NAME = "%s.xlsx";

    static {
        headers = new ArrayList<>();
        headers.add("Company Name");
        headers.add("Position");
        headers.add("Location");
        headers.add("Date");
        headers.add("Status");
        headers.add("URL");
    }

    public static final String DESCRIPTION_HEADER = "Description";

    public void write(List<JobAd> ads, String folder) {
        write(ads, folder, false);
    }

    /** withDescription: the job description is added as the last column. */
    public void write(List<JobAd> ads, String folder, boolean withDescription) {
        JobAdToExcelWritingTransformer transformer = new JobAdToExcelWritingTransformer();
        List<List<String>> data = transformer.transform(ads, withDescription);
        List<String> headers = new ArrayList<>(JobAdsExcelWriter.headers);
        if (withDescription) {
            headers.add(DESCRIPTION_HEADER);
        }

        LocalDateTime now = LocalDateTime.now();

        String formattedDateTime = now.format(FORMATTER);
        // Path.resolve uses the separator of the current OS (the old "\\" only worked on Windows)
        String path = Path.of(folder).resolve(String.format(FILE_NAME, formattedDateTime)).toString();

        ExcelWriter writer = new ExcelWriter(data, headers, path, "new ads");
        writer.write();
    }
}
