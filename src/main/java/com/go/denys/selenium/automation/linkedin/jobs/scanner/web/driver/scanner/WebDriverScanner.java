package com.go.denys.selenium.automation.linkedin.jobs.scanner.web.driver.scanner;

import lombok.Data;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Data
public abstract class WebDriverScanner {

    private WebDriver driver;
    private WebDriverWait wait;
    private static final String SCROLL_SCRIPT = "window.scrollBy(0, %s);";

    private final BrowserSettings browserSettings;

    public WebDriverScanner() {
        this(BrowserSettings.defaults());
    }

    public WebDriverScanner(BrowserSettings browserSettings) {
        this.browserSettings = browserSettings;

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--start-maximized");
        options.addArguments("--disable-search-engine-choice-screen");
        if (browserSettings.headless()) {
            options.addArguments("--headless=new");
            options.addArguments("--window-size=1920,1080");
            // required to run Chrome inside a Docker container
            options.addArguments("--no-sandbox");
            options.addArguments("--disable-dev-shm-usage");
        }
        if (browserSettings.hasProfileDir()) {
            options.addArguments("--user-data-dir=" + Path.of(browserSettings.profileDir()).toAbsolutePath());
        }

        setDriver(new ChromeDriver(options));
        setWait( new WebDriverWait(getDriver(), Duration.ofSeconds(10)));
    }

    /**
     * Opens the url and waits 2-3 s. The random part makes the request pattern look less like a bot.
     */
    protected void get(String url) {
        driver.get(url);
        sleep(2000 + ThreadLocalRandom.current().nextLong(1000));
    }

    protected JavascriptExecutor getJs() {
        return (JavascriptExecutor) getDriver();
    }

    protected List<WebElement> findElementsByXpath(String xpath) {
        return driver.findElements(By.xpath(xpath));
    }

    protected List<WebElement> findElements(By by) {
        return driver.findElements(by);
    }

    protected Optional<WebElement> findElementOptionalByXpath(String xpath) {
        return driver.findElements(By.xpath(xpath)).stream().findFirst();
    }
    protected Optional<WebElement> findElementOptionalByCssSelector(String cssSelector) {
        return driver.findElements(By.cssSelector(cssSelector)).stream().findFirst();
    }
    protected Optional<WebElement> findElementOptionalById(String id) {
        return driver.findElements(By.id(id)).stream().findFirst();
    }

    protected WebElement findElementByCssSelector(String cssSelector) {
        return driver.findElement(By.cssSelector(cssSelector));
    }

    protected WebElement findElementById(String id) {
        return driver.findElement(By.id(id));
    }

    protected Optional<WebElement> findOptionElementById(String id) {
        return findOptionElement(By.id(id));
    }

    protected Optional<WebElement> findOptionElementByCssSelector(String cssSelector) {
        return findOptionElement(By.cssSelector(cssSelector));
    }

    protected Optional<WebElement> findOptionElement(By by) {
        List<WebElement> elements = findElements(by);
        if (!elements.isEmpty()) {
            return Optional.of(elements.get(0));
        }
        return Optional.empty();
    }

    protected WebElement findElementByXpath(String xpathExpression) {
        return driver.findElement(By.xpath(xpathExpression));
    }

    protected void clickElementIfExists(By by, long millis) {
        List<WebElement> elements = findElements(by);
        if (!elements.isEmpty()) {
            click(elements.get(0), millis);
        }
    }

    protected void clickElementByXpathIfExists(String xpath) throws InterruptedException {
        List<WebElement> elements = findElementsByXpath(xpath);
        if (!elements.isEmpty()) {
            click(elements.get(0));
        }
    }

    protected void click(WebElement element, long millis) {
        element.click();
        sleep(millis);
    }

    protected void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected void click(WebElement element) throws InterruptedException {
        click(element, 500);
    }

    protected void scroll(WebElement element, long millis) throws InterruptedException {
        getJs().executeScript("arguments[0].scrollIntoView(false);", element);
        sleep(millis);
    }

    protected void scrollIntoView(WebElement element, long millis) {
        getJs().executeScript("arguments[0].scrollIntoView(true);", element);
        sleep(millis);
    }

    protected void scroll(WebElement element) throws InterruptedException {
        scroll(element, 500);
    }


    protected void scroll(int px, long millis) {
        getJs().executeScript(String.format(SCROLL_SCRIPT, px));
        sleep(millis);
    }

    protected void scroll(int px) {
        scroll(px, 500);
    }

    /**
     * Smoothly scrolls the scrollable {@code container} until {@code scrollTo} is visible inside it
     * (or the container cannot scroll any further).
     * Works with the container's own scrollTop, not with window offsets.
     */
    protected void scrollSmooth(WebElement scrollTo, WebElement container) {
        long previousScrollTop = -1;
        long currentScrollTop = toLong(getJs().executeScript("return arguments[0].scrollTop;", container));

        while (currentScrollTop != previousScrollTop && !isVisibleInContainer(scrollTo, container)) {
            previousScrollTop = currentScrollTop;
            getJs().executeScript("arguments[0].scrollBy(0, 300);", container);
            sleep(100);
            currentScrollTop = toLong(getJs().executeScript("return arguments[0].scrollTop;", container));
        }
    }

    protected boolean isVisibleInContainer(WebElement element, WebElement container) {
        Object visible = getJs().executeScript(
                "const e = arguments[0].getBoundingClientRect();" +
                "const c = arguments[1].getBoundingClientRect();" +
                "return e.top >= c.top && e.bottom <= c.bottom;", element, container);
        return Boolean.TRUE.equals(visible);
    }

    /**
     * Click through JavaScript. Helps when a native click fails with ElementClickInterceptedException
     * (sticky headers, overlays etc.).
     */
    protected void clickByJs(WebElement element, long millis) {
        getJs().executeScript("arguments[0].scrollIntoView({block: 'center'}); arguments[0].click();", element);
        sleep(millis);
    }

    /**
     * executeScript returns Long or Double for numbers depending on the value, so never cast directly.
     */
    protected long toLong(Object jsNumber) {
        return jsNumber instanceof Number number ? number.longValue() : 0L;
    }

}
