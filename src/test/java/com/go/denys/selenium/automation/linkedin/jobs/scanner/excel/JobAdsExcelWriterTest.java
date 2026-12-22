package com.go.denys.selenium.automation.linkedin.jobs.scanner.excel;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class JobAdsExcelWriterTest {

    @Test
    void writesFileIntoMissingFolderOnAnyOs(@TempDir Path tempDir) throws Exception {
        Path folder = tempDir.resolve("not/yet/created");
        JobAd ad = JobAd.builder().id("1").title("Java Developer").firmaName("ACME").location("Berlin")
                .url("https://www.linkedin.com/jobs/view/1/").build();

        new JobAdsExcelWriter().write(List.of(ad), folder.toString());

        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.toList();
        }
        assertThat(files).hasSize(1);
        assertThat(files.get(0).getFileName().toString()).endsWith(".xlsx");

        try (InputStream in = Files.newInputStream(files.get(0)); Workbook workbook = new XSSFWorkbook(in)) {
            assertThat(workbook.getSheet("new ads").getRow(1).getCell(0).getStringCellValue()).isEqualTo("ACME");
            assertThat(workbook.getSheet("new ads").getRow(1).getCell(5).getStringCellValue())
                    .isEqualTo("https://www.linkedin.com/jobs/view/1/");
        }
    }

    @Test
    void descriptionColumnOnlyWithFlag(@TempDir Path tempDir) throws Exception {
        JobAd ad = JobAd.builder().id("1").title("IT Support").firmaName("ACME").location("Berlin")
                .url("https://www.linkedin.com/jobs/view/1/").description("Helpdesk, Windows, Microsoft 365").build();

        new JobAdsExcelWriter().write(List.of(ad), tempDir.resolve("with").toString(), true);
        new JobAdsExcelWriter().write(List.of(ad), tempDir.resolve("without").toString(), false);

        try (Workbook workbook = read(tempDir.resolve("with"))) {
            assertThat(workbook.getSheet("new ads").getRow(0).getCell(6).getStringCellValue()).isEqualTo("Description");
            assertThat(workbook.getSheet("new ads").getRow(1).getCell(6).getStringCellValue())
                    .isEqualTo("Helpdesk, Windows, Microsoft 365");
        }
        try (Workbook workbook = read(tempDir.resolve("without"))) {
            assertThat(workbook.getSheet("new ads").getRow(0).getLastCellNum()).isEqualTo((short) 6);
            assertThat(workbook.getSheet("new ads").getRow(1).getLastCellNum()).isEqualTo((short) 6);
        }
    }

    @Test
    void tooLongDescriptionIsCutToExcelLimit() {
        String text = "x".repeat(40_000);
        assertThat(JobAdToExcelWritingTransformer.cellText(text)).hasSize(JobAdToExcelWritingTransformer.MAX_CELL_LENGTH);
        assertThat(JobAdToExcelWritingTransformer.cellText(null)).isEmpty();
    }

    private static Workbook read(Path folder) throws Exception {
        Path file;
        try (Stream<Path> list = Files.list(folder)) {
            file = list.findFirst().orElseThrow();
        }
        try (InputStream in = Files.newInputStream(file)) {
            return new XSSFWorkbook(in);
        }
    }
}
