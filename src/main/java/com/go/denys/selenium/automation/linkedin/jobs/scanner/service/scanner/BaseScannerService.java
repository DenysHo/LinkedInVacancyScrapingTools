package com.go.denys.selenium.automation.linkedin.jobs.scanner.service.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScanResult;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.excel.JobAdsExcelWriter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.exception.ScanException;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.exception.ScanInProgressException;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.filter.JobAdFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.db.JobAdHistoryService;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner.BaseScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

public abstract class BaseScannerService<
        S extends BaseScanner<SF, A>,
        SF extends ScannerFilter,
        A extends JobAd,
        F extends JobAdFilter<SF, A>>  {

    private final F jobAdFilter;
    private final JobAdHistoryService jobAdHistoryService;
    /** One scan at a time: a second request gets HTTP 409 instead of opening a second Chrome. */
    private final ReentrantLock scanLock = new ReentrantLock();

    protected BaseScannerService(F jobAdFilter, JobAdHistoryService jobAdHistoryService) {
        this.jobAdFilter = jobAdFilter;
        this.jobAdHistoryService = jobAdHistoryService;
    }

    private static final Logger logger = LoggerFactory.getLogger(BaseScannerService.class);

    public ScanResult<A> scan(SF scannerFilter) {
        if (!scanLock.tryLock()) {
            throw new ScanInProgressException();
        }
        try {
            return doScan(scannerFilter);
        } finally {
            scanLock.unlock();
        }
    }

    private ScanResult<A> doScan(SF scannerFilter) {
        logger.info("Scanner start it's execution");
        ScanResult<A> result = new ScanResult<A>();

        S scanner;
        try {
            scanner = resolveScanner();
        } catch (Exception e) {
            throw new ScanException("Could not start Chrome: " + e.getMessage(), e);
        }
        scanner.setFilter(scannerFilter);
        List<A> ads = scanner.scan();

        result.setAdsOnSite(scanner.getAdCountOnSite());
        result.setAdsFound(ads.size());

        if (!ads.isEmpty()) {
            ads = jobAdFilter.filter(ads, scannerFilter);
            logger.info("Count Ads after filter = {}", ads.size());

            if (!ads.isEmpty()) {
                if (scannerFilter.isPrevious()) {
                    jobAdHistoryService.save(new ArrayList<>(ads));
                }
                writeExcel(ads, scannerFilter.isDescription());
            }
        }

        result.setAdsAfterFilter(ads.size());
        result.setAds(ads);

        return result;
    }

    /** The Excel file is an extra: if it cannot be written, the scan result is still returned. */
    private void writeExcel(List<A> ads, boolean withDescription) {
        if (!isExcelEnabled()) {
            return;
        }
        try {
            new JobAdsExcelWriter().write(new ArrayList<>(ads), getFolderForExcelWriter(), withDescription);
        } catch (Exception e) {
            logger.error("Could not write the Excel file to {}: {}", getFolderForExcelWriter(), e.getMessage(), e);
        }
    }

    protected boolean isExcelEnabled() {
        return true;
    }

    protected abstract String getFolderForExcelWriter();

    protected abstract S resolveScanner();
}
