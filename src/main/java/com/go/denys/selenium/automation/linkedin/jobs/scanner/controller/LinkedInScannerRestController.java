package com.go.denys.selenium.automation.linkedin.jobs.scanner.controller;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.ScanResult;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.requests.LikedInRequest;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.responses.LinkedInResponse;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.service.scanner.LinkedInScannerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/linkedin")
public class LinkedInScannerRestController {

    private final LinkedInScannerService scannerService;

    @Autowired
    public LinkedInScannerRestController(LinkedInScannerService scannerService) {
        this.scannerService = scannerService;
    }


    @PostMapping("/scan")
    public ResponseEntity<LinkedInResponse> scan(@RequestBody LikedInRequest request) {
        // errors are handled by GlobalExceptionHandler
        ScanResult<JobAd> result = scannerService.scan(request.getFilter());

        LinkedInResponse response = LinkedInResponse.builder()
                .ads(result.getAds())
                .adsAfterFilter(result.getAdsAfterFilter())
                .adsFound(result.getAdsFound())
                .adsShowed(result.getAdsOnSite()).build();

        return new ResponseEntity<>(response, HttpStatus.OK);

    }

    /** Comma separated list in application.properties: vacancies=Java Developer,Spring Boot Developer */
    @Value("${vacancies:Java Developer,Spring Boot Developer,React Developer}")
    private List<String> vacancies;

    @GetMapping("/vacancies")
    public List<String> getVacancies() {
        return vacancies;
    }
}
