package com.go.denys.selenium.automation.linkedin.jobs.scanner.service.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScanResult;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.db.JobAdHistoryService;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.filter.JobAdFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner.BaseScanner;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner.BrowserSettings;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner.LinkedInScanner;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner.LinkedInSearchUrl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LinkedInScannerService extends BaseScannerService<
        BaseScanner<LinkedInScannerFilter, JobAd>,
        LinkedInScannerFilter,
        JobAd,
        JobAdFilter<LinkedInScannerFilter, JobAd>> {

    @Value("${linkedin.user.login:}")
    private String linkedInUserLogin;
    @Value("${linkedin.user.password:}")
    private String linkedInUserPassword;

    @Value("${scanner.headless:false}")
    private boolean headless;
    @Value("${scanner.chrome.profile-dir:}")
    private String chromeProfileDir;
    @Value("${scanner.debug-folder:scan-failures}")
    private String debugFolder;

    @Value("${scanner.excel.enabled:true}")
    private boolean excelEnabled;
    @Value("${scanner.excel.folder:${user.home}/LinkedInScanner}")
    private String excelFolder;

    @Autowired
    protected LinkedInScannerService(JobAdFilter<LinkedInScannerFilter, JobAd> jobAdFilter, JobAdHistoryService jobAdHistoryService) {
        super(jobAdFilter, jobAdHistoryService);
    }

    @Override
    public ScanResult<JobAd> scan(LinkedInScannerFilter scannerFilter) {
        scannerFilter.setLinkedInUserLogin(linkedInUserLogin);
        scannerFilter.setLinkedInUserPassword(linkedInUserPassword);
        // a wrong searchUrl is reported right away (400) instead of after Chrome has started
        LinkedInSearchUrl.build(scannerFilter);
        return super.scan(scannerFilter);
    }

    @Override
    protected boolean isExcelEnabled() {
        return excelEnabled;
    }

    @Override
    protected String getFolderForExcelWriter() {
        return excelFolder;
    }

    @Override
    protected LinkedInScanner resolveScanner() {
        LinkedInScanner scanner = new LinkedInScanner(new BrowserSettings(headless, chromeProfileDir));
        scanner.setDebugFolder(debugFolder);
        return scanner;
    }
}
