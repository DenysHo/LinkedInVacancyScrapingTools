package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.JobAd;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.dto.LinkedInScannerFilter;
import com.go.denys.selenium.automation.linkedin.jobs.scanner.exception.ScanException;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

public class LinkedInScanner extends BaseScanner<LinkedInScannerFilter, JobAd> {

    public LinkedInScanner() {
        super();
    }

    public LinkedInScanner(BrowserSettings browserSettings) {
        super(browserSettings);
    }

    private static final Logger logger = LoggerFactory.getLogger(LinkedInScanner.class);

    private static final String JOB_VIEW_URL = "https://www.linkedin.com/jobs/view/%s/";
    private static final String JOB_LIST_SELECTOR = "div[componentkey='SearchResultsMainContent']";
    private static final String JOB_CARD_KEY_PREFIX = "job-card-component-ref-";
    private static final String JOB_CARD_SELECTOR = "div[role='button'][componentkey^='" + JOB_CARD_KEY_PREFIX + "']";
    private static final String NEXT_PAGE_BUTTON_SELECTOR = "[data-testid='pagination-controls-next-button-visible']";
    private static final int SCROLL_STEP_PX = 400;
    private static final int MAX_SCROLL_STEPS = 100;

    private static final String LOGIN_URL = "https://www.linkedin.com/login";
    private static final List<String> SIGN_IN_BUTTON_SELECTORS = List.of(
            "button[data-litms-control-urn='login-submit']",
            "form.login__form button[type='submit']",
            "form[action*='login-submit'] button",
            "button[type='submit']",
            "input[type='submit']");
    /** "Sign in", "Einloggen", "Anmelden", "Войти", "Увійти", "Se connecter", ... */
    private static final Pattern SIGN_IN_TEXT = Pattern.compile(
            "(?iu)\\s*(sign\\s*in|log\\s*in|einloggen|anmelden|войти|увійти|вхід|se connecter|iniciar sesión|accedi|zaloguj się|inloggen)\\s*");
    private static final String FEED_URL = "https://www.linkedin.com/feed/";
    /** LinkedIn session cookie, present when logged in. */
    private static final String SESSION_COOKIE = "li_at";
    private static final int OPEN_JOB_ADS_ATTEMPTS = 3;
    private static final Duration LOGIN_REDIRECT_TIMEOUT = Duration.ofSeconds(20);
    /** Time to solve a captcha / 2FA (checkpoint) manually in the opened browser window. */
    private static final Duration CHECKPOINT_TIMEOUT = Duration.ofMinutes(2);

    /** The job list itself or its nearest scrollable ancestor. */
    private static final String FIND_SCROLL_CONTAINER_FUNCTION =
            "function findScrollContainer(list) {" +
            "  let element = list;" +
            "  while (element && element !== document.body) {" +
            "    const overflowY = getComputedStyle(element).overflowY;" +
            "    if ((overflowY === 'auto' || overflowY === 'scroll') && element.scrollHeight > element.clientHeight) {" +
            "      return element;" +
            "    }" +
            "    element = element.parentElement;" +
            "  }" +
            "  return document.scrollingElement;" +
            "}";

    /** args: listSelector, cardSelector, cardKeyPrefix, stepPx. Returns {ids, scrollTopBefore, scrollTopAfter}. */
    private static final String COLLECT_IDS_AND_SCROLL_SCRIPT = FIND_SCROLL_CONTAINER_FUNCTION +
            "const list = document.querySelector(arguments[0]);" +
            "if (!list) { return null; }" +
            "const container = findScrollContainer(list);" +
            "const ids = Array.from(list.querySelectorAll(arguments[1]))" +
            "  .map(card => card.getAttribute('componentkey').substring(arguments[2].length));" +
            "const scrollTopBefore = container.scrollTop;" +
            "container.scrollBy(0, arguments[3]);" +
            "return {ids: ids, scrollTopBefore: scrollTopBefore, scrollTopAfter: container.scrollTop};";

    /** args: listSelector, px, fromTop. Returns true if the list was scrolled. */
    private static final String SCROLL_JOB_LIST_SCRIPT = FIND_SCROLL_CONTAINER_FUNCTION +
            "const list = document.querySelector(arguments[0]);" +
            "if (!list) { return false; }" +
            "const container = findScrollContainer(list);" +
            "const scrollTopBefore = container.scrollTop;" +
            "if (arguments[2]) { container.scrollTop = 0; } else { container.scrollBy(0, arguments[1]); }" +
            "return container.scrollTop !== scrollTopBefore;";

    /** Text like "99+ results", "1.234 Ergebnisse", "1 result", "25 результатов", "120 résultats". */
    private static final String FIND_AD_COUNT_SCRIPT =
            "const pattern = /^\\s*[\\d.,\\s\\u00a0]+\\+?\\s+(results?|Ergebnisse?|результат\\S*|résultats?|resultados?|risultati|resultaten|wynik\\S*)\\s*$/i;" +
            "const root = document.querySelector('main') || document.body;" +
            "for (const element of root.querySelectorAll('span, div, small, p, h1, h2, h3')) {" +
            "  if (element.children.length === 0 && pattern.test(element.textContent)) {" +
            "    return element.textContent;" +
            "  }" +
            "}" +
            "return null;";

    /**
     * arg: the /jobs/view/ link (job title) in the detail pane.
     * The description ("About the job") is cut and has a "… more" button; clicks it if present.
     * Returns true if the button was clicked.
     */
    private static final String EXPAND_JOB_DESCRIPTION_SCRIPT =
            "const detailsColumn = arguments[0].closest(\"[data-testid='lazy-column']\") || document;" +
            "const description = detailsColumn.querySelector(\"[data-testid='expandable-text-box']\");" +
            "let element = description && description.parentElement;" +
            "while (element && element !== detailsColumn) {" +
            "  const moreButton = element.querySelector(\"[data-testid='expandable-text-button']\");" +
            "  if (moreButton) { moreButton.click(); return true; }" +
            "  element = element.parentElement;" +
            "}" +
            "return false;";

    /**
     * arg: the /jobs/view/ link (job title) in the detail pane.
     * Top card = nearest ancestor of the title that contains a company link with text.
     * Location = first span of the "Remscheid, ... · 18 minutes ago · ..." line in the top card.
     * Description = first expandable text box ("About the job") in the detail pane column.
     * Returns {company, location, description}, missing values are ''.
     */
    private static final String FIND_JOB_DETAILS_SCRIPT =
            "const titleLink = arguments[0];" +
            "const result = {company: '', location: '', description: ''};" +
            "let topCard = titleLink.parentElement;" +
            "while (topCard && topCard !== document.body) {" +
            "  const company = Array.from(topCard.querySelectorAll(\"a[href*='/company/']\"))" +
            "    .find(link => link.textContent.trim());" +
            "  if (company) { result.company = company.textContent.trim(); break; }" +
            "  topCard = topCard.parentElement;" +
            "}" +
            "if (topCard && topCard !== document.body) {" +
            "  const locationLine = Array.from(topCard.querySelectorAll('p'))" +
            "    .find(p => !p.querySelector('a') && p.textContent.includes('\u00b7') && p.querySelector('span'));" +
            "  if (locationLine) { result.location = locationLine.querySelector('span').textContent.trim(); }" +
            "}" +
            "const detailsColumn = titleLink.closest(\"[data-testid='lazy-column']\") || document;" +
            "const description = detailsColumn.querySelector(\"[data-testid='expandable-text-box']\");" +
            "if (description) { result.description = description.innerText.trim(); }" +
            "return result;";

    @Override
    protected void openJobAds() {
        String url = LinkedInSearchUrl.build(filter);
        logger.info("Opening job search: {}", url);

        Exception lastError = null;
        for (int attempt = 1; attempt <= OPEN_JOB_ADS_ATTEMPTS; attempt++) {
            try {
                get(url);
                if (getDriver().getPageSource().contains("HTTP ERROR")) {
                    throw new ScanException("LinkedIn returned an HTTP error page");
                }
                return;
            } catch (Exception e) {
                lastError = e;
                logger.warn("Opening the job search failed (attempt {}/{}): {}", attempt, OPEN_JOB_ADS_ATTEMPTS, e.getMessage());
                sleep(3000L * attempt);
            }
        }
        throw new ScanException("Could not open the LinkedIn job search after " + OPEN_JOB_ADS_ATTEMPTS + " attempts", lastError);
    }

    /**
     * Credentials come from application.properties (linkedin.user.login / linkedin.user.password)
     * via {@link LinkedInScannerFilter}. Element lookup does not depend on the UI language.
     */
    @Override
    protected void login() {
        String userLogin = filter.getLinkedInUserLogin();
        String userPassword = filter.getLinkedInUserPassword();
        if (isBlank(userLogin) || isBlank(userPassword)) {
            throw new ScanException("LinkedIn credentials are not set: fill linkedin.user.login and linkedin.user.password in application.properties");
        }

        if (isAlreadyLoggedIn()) {
            logger.info("Already logged in to LinkedIn (saved Chrome profile), login skipped");
            return;
        }

        get(LOGIN_URL);
        if (isLoggedInNow()) {
            // LinkedIn redirects /login to /feed/ when the browser already has a session
            logger.info("Already logged in to LinkedIn (redirected to {}), login skipped", getDriver().getCurrentUrl());
            return;
        }

        WebElement usernameField = waitForVisible("input#username, input[type='email']", "login field");
        usernameField.clear();
        usernameField.sendKeys(userLogin);
        sleep(500);

        WebElement passwordField = waitForVisible("input#password, input[type='password']", "password field");
        passwordField.clear();
        passwordField.sendKeys(userPassword);
        sleep(500);

        if (isLoggedInNow()) {
            // e.g. autofill / passkey signed in while the fields were being filled
            logger.info("Logged in to LinkedIn while filling the form, submit skipped");
            return;
        }
        submitLogin(passwordField);

        waitForLoginResult();
    }

    /**
     * The sign in button changes often (type, classes, text), so several ways are tried:
     * known selectors, a visible button with a "sign in" text in any language, and finally Enter
     * in the password field, which submits the form regardless of the button markup.
     */
    private void submitLogin(WebElement passwordField) {
        Optional<WebElement> button = findVisible(SIGN_IN_BUTTON_SELECTORS);
        if (button.isEmpty()) {
            button = getDriver().findElements(By.cssSelector("button, [role='button'], input[type='submit']")).stream()
                    .filter(this::isDisplayedSafe)
                    .filter(element -> SIGN_IN_TEXT.matcher(textOf(element)).matches())
                    .findFirst();
        }

        if (button.isPresent()) {
            try {
                clickByJs(button.get(), 500);
                return;
            } catch (Exception e) {
                logger.warn("Clicking the sign in button failed, pressing Enter instead: {}", e.getMessage());
            }
        } else {
            logger.warn("Sign in button not found, submitting the login form with Enter");
        }
        try {
            passwordField.sendKeys(Keys.ENTER);
        } catch (Exception e) {
            // the form is gone (page changed); waitForLoginResult decides whether the login worked
            logger.warn("Pressing Enter in the password field failed: {}", e.getMessage());
        }
    }

    /** Not on the login / checkpoint / authwall page and the session cookie is set. */
    private boolean isLoggedInNow() {
        String url = getDriver().getCurrentUrl();
        return url != null && url.contains("linkedin.com")
                && !isOnLoginPage(url) && !isOnCheckpoint(url) && !url.contains("/authwall")
                && getDriver().manage().getCookieNamed(SESSION_COOKIE) != null;
    }

    private Optional<WebElement> findVisible(List<String> cssSelectors) {
        for (String cssSelector : cssSelectors) {
            Optional<WebElement> element = getDriver().findElements(By.cssSelector(cssSelector)).stream()
                    .filter(this::isDisplayedSafe)
                    .findFirst();
            if (element.isPresent()) {
                return element;
            }
        }
        return Optional.empty();
    }

    private boolean isDisplayedSafe(WebElement element) {
        try {
            return element.isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    private static String textOf(WebElement element) {
        String text = element.getText();
        if (text == null || text.isBlank()) {
            text = element.getAttribute("value");
        }
        if (text == null || text.isBlank()) {
            text = element.getAttribute("aria-label");
        }
        return text == null ? "" : text.trim();
    }

    /**
     * Only possible with a saved Chrome profile (scanner.chrome.profile-dir): then the session cookie survives restarts.
     */
    private boolean isAlreadyLoggedIn() {
        if (!getBrowserSettings().hasProfileDir()) {
            return false;
        }
        get(FEED_URL);
        String url = getDriver().getCurrentUrl();
        return getDriver().manage().getCookieNamed(SESSION_COOKIE) != null
                && !isOnLoginPage(url) && !isOnCheckpoint(url) && url != null && !url.contains("/authwall");
    }

    /**
     * After sign in LinkedIn either redirects to the feed, stays on the login page (wrong credentials)
     * or shows a checkpoint (captcha, 2FA, e-mail code). A checkpoint can be solved manually in the browser window.
     */
    private void waitForLoginResult() {
        try {
            new WebDriverWait(getDriver(), LOGIN_REDIRECT_TIMEOUT).until(driver -> !isOnLoginPage(driver.getCurrentUrl()));
        } catch (TimeoutException e) {
            throw new ScanException("LinkedIn login failed: still on the login page, check linkedin.user.login / linkedin.user.password");
        }

        if (isOnCheckpoint(getDriver().getCurrentUrl())) {
            logger.warn("LinkedIn asks for a verification (captcha / 2FA). Complete it in the browser window within {} minutes",
                    CHECKPOINT_TIMEOUT.toMinutes());
            try {
                new WebDriverWait(getDriver(), CHECKPOINT_TIMEOUT).until(driver -> !isOnCheckpoint(driver.getCurrentUrl())
                        && !isOnLoginPage(driver.getCurrentUrl()));
            } catch (TimeoutException e) {
                throw new ScanException("LinkedIn login failed: the verification (captcha / 2FA) was not completed in time");
            }
        }
        logger.info("Logged in to LinkedIn");
    }

    private static boolean isOnLoginPage(String url) {
        return url != null && (url.contains("/login") || url.contains("/uas/login"));
    }

    private static boolean isOnCheckpoint(String url) {
        return url != null && url.contains("/checkpoint/");
    }

    private WebElement waitForVisible(String cssSelector, String description) {
        try {
            return getWait().until(driver -> driver.findElements(By.cssSelector(cssSelector))
                    .stream()
                    .filter(WebElement::isDisplayed)
                    .findFirst()
                    .orElse(null));
        } catch (TimeoutException e) {
            throw new ScanException("LinkedIn login page changed: " + description + " (" + cssSelector + ") not found", e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Override
    protected String getAdCount() {
        // The header shows e.g. "99+ results" / "1.234 Ergebnisse"; there is no stable class or test id for it,
        // so the leaf element with such text is searched for.
        Object count = getJs().executeScript(FIND_AD_COUNT_SCRIPT);
        return count instanceof String text && !text.isBlank() ? text.trim() : "0";
    }

    @Override
    protected List<JobAd> getJobList() {
        List<JobAd> jobs = new ArrayList<>();
        Set<String> processedJobIds = new HashSet<>();

        boolean moreElementsExist = true;
        int pageNum = 1;

        try {
            while (moreElementsExist) {
                List<String> jobIds = resolveCurrentPageAdIds();
                jobIds.removeAll(processedJobIds);
                logger.info("Page {}: found {} new job ads", pageNum, jobIds.size());

                if (jobIds.isEmpty()) {
                    moreElementsExist = false;
                } else {

                    for (String jobId : jobIds) {
                        processedJobIds.add(jobId);

                        Optional<WebElement> jobCard = findJobCard(jobId);
                        if (jobCard.isEmpty()) {
                            logger.warn("Job card {} not found on the page, skipped", jobId);
                            continue;
                        }

                        clickByJs(jobCard.get(), 500);
                        waitForJobDetails(jobId);

                        JobAd jobAd = resolveJobAd(jobId);
                        jobs.add(jobAd);
                        logger.info("Found job ad: {}", jobs.size());

                        if (filter.getLimit() > 0 && filter.getLimit() <= jobs.size()) {
                            moreElementsExist = false;
                            break;
                        }
                    }

                    if (moreElementsExist) {
                        moreElementsExist = openNextPage(jobIds.get(0));
                        pageNum++;
                    }
                }
            }
        } catch (Exception e) {
            if (jobs.isEmpty()) {
                throw new ScanException("Reading the job list failed: " + e.getMessage(), e);
            }
            logger.warn("Reading the job list stopped after {} ads, returning what was found: {}", jobs.size(), e.getMessage(), e);
        }
        return jobs;
    }

    /**
     * The job list renders lazily and re-renders while scrolling, so WebElements go stale quickly.
     * Therefore, only ids are collected here: the list is scrolled step by step and the ids of the
     * rendered cards are gathered on every step until the list cannot be scrolled any further.
     */
    @SuppressWarnings("unchecked")
    private List<String> resolveCurrentPageAdIds() {
        getWait().until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(JOB_CARD_SELECTOR)));

        Set<String> jobIds = new LinkedHashSet<>();
        int unchangedScrollSteps = 0;

        for (int step = 0; step < MAX_SCROLL_STEPS && unchangedScrollSteps < 2; step++) {
            Object result = getJs().executeScript(COLLECT_IDS_AND_SCROLL_SCRIPT,
                    JOB_LIST_SELECTOR, JOB_CARD_SELECTOR, JOB_CARD_KEY_PREFIX, SCROLL_STEP_PX);

            if (!(result instanceof Map)) {
                break;
            }
            Map<String, Object> scrollState = (Map<String, Object>) result;
            ((List<Object>) scrollState.get("ids")).forEach(id -> jobIds.add(String.valueOf(id)));

            long scrollTopBefore = toLong(scrollState.get("scrollTopBefore"));
            long scrollTopAfter = toLong(scrollState.get("scrollTopAfter"));
            unchangedScrollSteps = scrollTopBefore == scrollTopAfter ? unchangedScrollSteps + 1 : 0;

            sleep(300);
        }

        return new ArrayList<>(jobIds);
    }

    /**
     * Re-locates a job card by its id. If the card is currently not rendered (lazy list),
     * the list is scrolled from the top until the card appears.
     */
    private Optional<WebElement> findJobCard(String jobId) {
        String jobCardSelector = String.format("div[role='button'][componentkey='%s%s']", JOB_CARD_KEY_PREFIX, jobId);

        Optional<WebElement> jobCard = findElementOptionalByCssSelector(jobCardSelector);
        if (jobCard.isPresent()) {
            return jobCard;
        }

        getJs().executeScript(SCROLL_JOB_LIST_SCRIPT, JOB_LIST_SELECTOR, 0, true);
        sleep(300);
        for (int step = 0; step < MAX_SCROLL_STEPS; step++) {
            jobCard = findElementOptionalByCssSelector(jobCardSelector);
            if (jobCard.isPresent()) {
                return jobCard;
            }
            Object scrolled = getJs().executeScript(SCROLL_JOB_LIST_SCRIPT, JOB_LIST_SELECTOR, SCROLL_STEP_PX, false);
            if (!Boolean.TRUE.equals(scrolled)) {
                break;
            }
            sleep(300);
        }
        return findElementOptionalByCssSelector(jobCardSelector);
    }

    /**
     * After a click the right detail pane is re-rendered; the only /jobs/view/ link on the page lives there.
     */
    private void waitForJobDetails(String jobId) {
        try {
            getWait().until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(jobDetailsLinkSelector(jobId))));
        } catch (TimeoutException e) {
            logger.warn("Job details for {} were not loaded in time, reading what is on the page", jobId);
        }
    }

    private boolean openNextPage(String firstJobIdOfCurrentPage) {
        Optional<WebElement> nextPageButton = findElementOptionalByCssSelector(NEXT_PAGE_BUTTON_SELECTOR);
        if (nextPageButton.isEmpty()) {
            return false;
        }

        clickByJs(nextPageButton.get(), 1000);

        String firstJobCardOfCurrentPage = String.format("div[role='button'][componentkey='%s%s']",
                JOB_CARD_KEY_PREFIX, firstJobIdOfCurrentPage);
        try {
            getWait().until(driver -> driver.findElements(By.cssSelector(firstJobCardOfCurrentPage)).isEmpty()
                    && !driver.findElements(By.cssSelector(JOB_CARD_SELECTOR)).isEmpty());
        } catch (TimeoutException e) {
            logger.warn("Next page was not loaded in time");
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private JobAd resolveJobAd(String id) {
        JobAd jobAd = new JobAd();

        jobAd.setId(id);
        jobAd.setUrl(String.format(JOB_VIEW_URL, id));

        try {
            Optional<WebElement> jobDetailsLink = findElementOptionalByCssSelector(jobDetailsLinkSelector(id));

            jobDetailsLink.ifPresent(link -> {
                if (Boolean.TRUE.equals(getJs().executeScript(EXPAND_JOB_DESCRIPTION_SCRIPT, link))) {
                    sleep(300);
                }
            });

            Map<String, Object> jobDetails = jobDetailsLink
                    .map(link -> getJs().executeScript(FIND_JOB_DETAILS_SCRIPT, link))
                    .filter(Map.class::isInstance)
                    .map(details -> (Map<String, Object>) details)
                    .orElse(Map.of());

            Optional<String> jobTitle = jobDetailsLink.map(WebElement::getText).map(String::trim).filter(text -> !text.isBlank());
            jobAd.setTitle(jobTitle.orElse("Job Title Not Found"));
            jobAd.setFirmaName(detailValue(jobDetails, "company").orElse("Firma Name Not Found"));
            jobAd.setLocation(detailValue(jobDetails, "location").orElse("Location Not Found"));
            jobAd.setDescription(detailValue(jobDetails, "description").orElse("Job Description Not Found"));
        } catch (Exception e) {
            logger.warn("Could not read the details of job ad {}: {}", id, e.getMessage(), e);
        }

        return jobAd;
    }

    private Optional<String> detailValue(Map<String, Object> jobDetails, String key) {
        return Optional.ofNullable(jobDetails.get(key))
                .map(String::valueOf)
                .map(String::trim)
                .filter(value -> !value.isBlank());
    }

    private String jobDetailsLinkSelector(String jobId) {
        return String.format("a[href*='/jobs/view/%s']", jobId);
    }
}
