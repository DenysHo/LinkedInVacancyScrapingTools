package com.go.denys.selenium.automation.linkedin.jobs.scanner.excel;

import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ExcelWriter {

    private static final Logger logger = LoggerFactory.getLogger(ExcelWriter.class);

    private final List<List<String>> data;
    private final List<String> headers;
    private final String path;
    private int row;
    private final String sheetName;

    // instance fields: static ones were shared between concurrent writes
    private Workbook workbook;
    private CreationHelper creationHelper;
    private CellStyle headerStyle;
    private CellStyle linkStyle;
    private CellStyle style;
    /** No wrap: a wrapped description would make every row several screens high. */
    private CellStyle descriptionStyle;
    private static final int URL_COLUMN = 5;
    private static final int DESCRIPTION_COLUMN = 6;


    public ExcelWriter(List<List<String>> data, List<String> headers, String path, String sheetName) {
        this.data = data;
        this.headers = headers;
        this.path = path;
        this.sheetName = sheetName;
        row = 0;
    }

    public void initializeStyles() {
        creationHelper = workbook.getCreationHelper();

        headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);

        style = workbook.createCellStyle();
        style.setWrapText(true);

        descriptionStyle = workbook.createCellStyle();
        descriptionStyle.setWrapText(false);
        descriptionStyle.setVerticalAlignment(VerticalAlignment.TOP);

        linkStyle = workbook.createCellStyle();
        Font linkFont = workbook.createFont();
        linkFont.setUnderline(Font.U_SINGLE);
        linkFont.setColor(IndexedColors.BLUE.getIndex());
        linkStyle.setFont(linkFont);
    }

    public void write() {
        File file = new File(path);
        Sheet sheet;
        try {
            Path parent = file.toPath().toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (file.exists()) {
                try (FileInputStream fis = new FileInputStream(file)) {
                    workbook = new XSSFWorkbook(fis);
                    sheet = workbook.getSheet(sheetName);
                    if (sheet == null) {
                        sheet = workbook.createSheet(sheetName);
                    }
                }
            } else {
                workbook = new XSSFWorkbook();
                sheet = workbook.createSheet(sheetName);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open the Excel file.", e);
        }

        initializeStyles();

        writeHeader(sheet);
        writeRows(sheet);

        saveFile();
    }

    private void writeRows(Sheet sheet) {
        for (List<String> datum : data) {
            Row r = sheet.createRow(row++);
            for (int j = 0; j < datum.size(); j++) {
                Cell cell = r.createCell(j);
                cell.setCellValue(datum.get(j));
                cell.setCellStyle(style);
                if (j == DESCRIPTION_COLUMN) {
                    cell.setCellStyle(descriptionStyle);
                }
                if (j == URL_COLUMN) {
                    Hyperlink hyperlink = creationHelper.createHyperlink(HyperlinkType.URL);
                    hyperlink.setAddress(datum.get(j));
                    cell.setHyperlink(hyperlink);
                    cell.setCellStyle(linkStyle);
                }
            }
        }
    }

    private void writeHeader(Sheet sheet) {
        Row header = sheet.createRow(row++);
        for (int j = 0; j < headers.size(); j++) {
            Cell headerCell = header.createCell(j);
            headerCell.setCellValue(headers.get(j));
            headerCell.setCellStyle(headerStyle);
        }
        sheet.setColumnWidth(0, 30 * 256);
        sheet.setColumnWidth(1, 30 * 256);
        sheet.setColumnWidth(2, 30 * 256);
        sheet.setColumnWidth(3, 10 * 256);
        sheet.setColumnWidth(4, 10 * 256);
        sheet.setColumnWidth(URL_COLUMN, 100 * 256);
        if (headers.size() > DESCRIPTION_COLUMN) {
            sheet.setColumnWidth(DESCRIPTION_COLUMN, 120 * 256);
        }
    }

    /**
     * If the file cannot be written (e.g. it is open in Excel), the data is saved next to it with a suffix
     * instead of waiting for Enter in the console (that blocked the HTTP request forever).
     */
    private void saveFile() {
        try {
            if (!tryWrite(path)) {
                String fallbackPath = path.replaceFirst("(\\.xlsx)?$", "-" + System.currentTimeMillis() + ".xlsx");
                logger.warn("Could not write {} (is it open in Excel?), writing {} instead", path, fallbackPath);
                if (!tryWrite(fallbackPath)) {
                    throw new IllegalStateException("Could not write the Excel file " + path + " or " + fallbackPath);
                }
            }
        } finally {
            try {
                workbook.close();
            } catch (IOException e) {
                logger.debug("Could not close the workbook", e);
            }
        }
    }

    private boolean tryWrite(String filePath) {
        try (FileOutputStream fileOut = new FileOutputStream(filePath)) {
            workbook.write(fileOut);
            logger.info("Excel file written: {}", filePath);
            return true;
        } catch (IOException e) {
            logger.warn("Writing {} failed: {}", filePath, e.getMessage());
            return false;
        }
    }
}
