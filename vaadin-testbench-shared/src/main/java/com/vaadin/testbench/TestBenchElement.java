/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testbench;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.openqa.selenium.By;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NotFoundException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.SearchContext;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WrapsElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.FluentWait;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.vaadin.testbench.commands.CanCompareScreenshots;
import com.vaadin.testbench.commands.ScreenshotComparator;
import com.vaadin.testbench.commands.TestBenchCommandExecutor;
import com.vaadin.testbench.commands.TestBenchCommands;
import com.vaadin.testbench.elementsbase.Element;
import com.vaadin.testbench.parallel.BrowserUtil;

/**
 * TestBenchElement is a WebElement wrapper. It provides Vaadin specific helper
 * functionality. TestBenchElements are created when you search for elements
 * from TestBenchTestCase or a context relative search from TestBenchElement.
 */
@Element("*")
public class TestBenchElement implements WrapsElement, WebElement, HasDriver,
        CanCompareScreenshots, HasTestBenchCommandExecutor, HasElementQuery,
        HasPropertySettersGetters, HasCallFunction {

    private WebElement wrappedElement = null;
    private TestBenchCommandExecutor commandExecutor = null;

    protected TestBenchElement() {

    }

    protected TestBenchElement(WebElement webElement,
            TestBenchCommandExecutor commandExecutor) {
        init(webElement, commandExecutor);
    }

    /**
     * TestBenchElement initialization function. If a subclass of
     * TestBenchElement needs to run some initialization code, it should
     * override {@link #init()}, not this function.
     *
     * @param element
     *            WebElement to wrap
     * @param commandExecutor
     *            TestBenchCommandExecutor instance
     */
    protected void init(WebElement element,
            TestBenchCommandExecutor commandExecutor) {
        if (this.commandExecutor == null) {
            this.commandExecutor = commandExecutor;
            wrappedElement = element;
            init();
        }
    }

    /**
     * Checks if the current test is running on Chrome.
     *
     * @return <code>true</code> if the test is running on Chrome,
     *         <code>false</code> otherwise
     */
    protected boolean isChrome() {
        return BrowserUtil.isChrome(getCapabilities());
    }

    /**
     * Checks if the current test is running on Firefox.
     *
     * @return <code>true</code> if the test is running on Firefox,
     *         <code>false</code> otherwise
     */
    protected boolean isFirefox() {
        return BrowserUtil.isFirefox(getCapabilities());
    }

    /**
     * Returns information about current browser used
     *
     * @see Capabilities
     * @return information about current browser used
     */
    protected Capabilities getCapabilities() {
        WebDriver driver = getDriver();
        if (driver instanceof HasCapabilities) {
            return ((HasCapabilities) driver).getCapabilities();
        } else {
            return null;
        }
    }

    /**
     * This is run after initializing a TestBenchElement. This can be overridden
     * in subclasses of TestBenchElement to run some initialization code.
     */
    protected void init() {

    }

    @Override
    public WebElement getWrappedElement() {
        return wrappedElement;
    }

    protected void waitForVaadin() {
        if (getCommandExecutor() != null) {
            getCommandExecutor().waitForVaadin();
        }
    }

    /**
     * Gets the id set for this element.
     *
     * @return String value, can be null
     * @since 9.4
     */
    public String getId() {
        return getAttribute("id");
    }

    /**
     * Sets the number of pixels that an element's content is scrolled from the
     * top.
     *
     * @param scrollTop
     *            value set to Element.scroll property
     */
    public void scroll(int scrollTop) {
        setProperty("scrollTop", scrollTop);
    }

    /**
     * Sets the number of pixels that an element's content is scrolled to the
     * left.
     *
     * @param scrollLeft
     *            value set to Element.scrollLeft property
     */
    public void scrollLeft(int scrollLeft) {
        setProperty("scrollLeft", scrollLeft);
    }

    /**
     * Checks if the current element is the focused element on the page.
     *
     * @return {@code true} if this element is the currently focused element,
     *         {@code false} otherwise.
     * @since 9.4
     */
    public boolean isFocused() {
        return this.getWrappedElement()
                .equals(getDriver().switchTo().activeElement());
    }

    /**
     * Clicks the element.
     * <p>
     * By default, the click is performed with JavaScript. This avoids "element
     * not clickable at point" issues that can occur when the element is behind
     * an overlay or otherwise not directly reachable by Selenium, but it does
     * not correctly simulate a real user interaction in the browser (e.g.,
     * browser event properties such as click count may be missing or
     * incorrect).
     * <p>
     * If {@link TestBenchCommands#isNativeClick()} is enabled, the click is
     * performed with Selenium Actions instead, which simulates a real user
     * click in the browser.
     */
    @Override
    public void click() {
        if (getCommandExecutor().isNativeClick()) {
            ensureInteractable();
            waitForVaadin();
            new Actions(getDriver()).click(wrappedElement).build().perform();
        } else {
            javascriptClick();
        }
    }

    private void javascriptClick() {
        // JS call to click does not focus element, hence ensure focus
        focus();
        try {
            // Avoid strange "element not clickable at point" problems
            callFunction("click");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage()
                    .contains("Inspected target navigated or closed")) {
                // This happens with chromedriver although e.g. navigation
                // succeeds
                return;
            }
            // SVG elements and maybe others do not have a 'click' method
            ensureVisible();
            waitForVaadin();
            wrappedElement.click();
        }
    }

    @Override
    public void submit() {
        click();
    }

    @Override
    public void sendKeys(CharSequence... keysToSend) {
        // Viewport check: some drivers need the element in viewport for
        // reliable text entry.
        ensureInteractable();
        waitForVaadin();
        wrappedElement.sendKeys(keysToSend);
    }

    @Override
    public void clear() {
        ensureVisible();
        waitForVaadin();
        wrappedElement.clear();
    }

    @Override
    public String getTagName() {
        waitForVaadin();
        return wrappedElement.getTagName();
    }

    /**
     * @param name
     *            The name of the attribute.
     * @return The attribute/ property's current value or null if the value is
     *         not set.
     */
    @Override
    public String getAttribute(String name) {
        waitForVaadin();
        return wrappedElement.getAttribute(name);
    }

    @Override
    public @Nullable String getDomAttribute(String name) {
        waitForVaadin();
        return wrappedElement.getDomAttribute(name);
    }

    @Override
    public @Nullable String getDomProperty(String name) {
        waitForVaadin();
        return wrappedElement.getDomProperty(name);
    }

    /**
     * Checks if the given attribute is present on the element.
     *
     * @param attribute
     *            the name of the attribute
     * @return <code>true</code> if the attribute is present, <code>false</code>
     *         otherwise
     */
    public boolean hasAttribute(String attribute) {
        return (boolean) callFunction("hasAttribute", attribute);
    }

    @Override
    public boolean isSelected() {
        ensureVisible();
        waitForVaadin();
        return wrappedElement.isSelected();
    }

    /**
     * Returns whether the Vaadin component, that this element represents, is
     * enabled or not.
     *
     * @return true if the component is enabled.
     */
    @Override
    public boolean isEnabled() {
        waitForVaadin();
        return !hasClassName("v-disabled") && !hasAttribute("disabled")
                && wrappedElement.isEnabled();
    }

    /**
     * Returns whether the Vaadin component, that this element represents, is
     * having readonly attribute set or not.
     *
     * @return true if the component has readonly attribute set.
     * @since 9.4
     */
    public boolean isReadOnly() {
        waitForVaadin();
        return hasAttribute("readonly");
    }

    @Override
    public String getText() {
        ensureVisible();
        waitForVaadin();
        return wrappedElement.getText();
    }

    @Override
    public List<WebElement> findElements(By by) {
        return (List) TestBenchElement.wrapElements(
                wrappedElement.findElements(by), getCommandExecutor());
    }

    @Override
    public TestBenchElement findElement(By by) {
        waitForVaadin();
        return wrapElement(wrappedElement.findElement(by),
                getCommandExecutor());
    }

    @Override
    public boolean isDisplayed() {
        waitForVaadin();
        return wrappedElement.isDisplayed();
    }

    @Override
    public Point getLocation() {
        waitForVaadin();
        return wrappedElement.getLocation();
    }

    @Override
    public Dimension getSize() {
        waitForVaadin();
        return wrappedElement.getSize();
    }

    @Override
    public String getCssValue(String propertyName) {
        waitForVaadin();
        return wrappedElement.getCssValue(propertyName);
    }

    public void click(int x, int y, Keys... modifiers) {
        ensureInteractable();
        waitForVaadin();
        Actions actions = new Actions(getDriver());
        actions.moveToElement(wrappedElement, x, y);
        // Press any modifier keys
        for (Keys modifier : modifiers) {
            actions.keyDown(modifier);
        }
        actions.click();
        // Release any modifier keys
        for (Keys modifier : modifiers) {
            actions.keyUp(modifier);
        }
        actions.build().perform();
    }

    public void doubleClick() {
        ensureInteractable();
        waitForVaadin();
        new Actions(getDriver()).doubleClick(wrappedElement).build().perform();
    }

    public void contextClick() {
        ensureInteractable();
        waitForVaadin();
        new Actions(getDriver()).contextClick(wrappedElement).build().perform();
    }

    public <T extends TestBenchElement> T wrap(Class<T> elementType) {
        return TestBench.wrap(this, elementType);
    }

    @Override
    public TestBenchCommandExecutor getCommandExecutor() {
        return commandExecutor;
    }

    @Override
    public WebDriver getDriver() {
        return getCommandExecutor().getDriver();
    }

    /**
     * Returns this TestBenchElement cast to a SearchContext. Method provided
     * for compatibility and consistency.
     */
    @Override
    public SearchContext getContext() {
        return this;
    }

    /**
     * Move browser focus to this Element
     */
    public void focus() {
        waitForVaadin();
        getCommandExecutor().focusElement(this);
    }

    /**
     * Removes browser focus from this element, or from the focused element
     * inside it, including elements inside its shadow root.
     * <p>
     * This triggers the blur listeners of the element, for example committing a
     * value with {@code ValueChangeMode.ON_BLUR} or running validation. Waits
     * for Vaadin before and after the blur, so that server round trips caused
     * by the blur have finished when this method returns.
     * <p>
     * Does nothing if the focus is not on this element or inside it.
     *
     * @see #focus()
     * @see #isFocused()
     */
    public void blur() {
        waitForVaadin();
        executeScript(
                """
                        var element = arguments[0];
                        var active = document.activeElement;
                        while (active && active.shadowRoot && active.shadowRoot.activeElement) {
                          active = active.shadowRoot.activeElement;
                        }
                        for (var node = active; node; node = node.parentNode || node.host) {
                          if (node === element) {
                            active.blur();
                            return;
                          }
                        }
                        """,
                this);
        waitForVaadin();
    }

    protected static List<TestBenchElement> wrapElements(
            List<WebElement> elements,
            TestBenchCommandExecutor commandExecutor) {
        List<TestBenchElement> wrappedList = new ArrayList<>();

        for (WebElement e : elements) {
            wrappedList.add(wrapElement(e, commandExecutor));
        }

        return wrappedList;
    }

    protected static TestBenchElement wrapElement(WebElement element,
            TestBenchCommandExecutor commandExecutor) {
        if (element instanceof TestBenchElement) {
            return (TestBenchElement) element;
        } else {
            return TestBench.createElement(element, commandExecutor);
        }
    }

    @Override
    public <X> X getScreenshotAs(OutputType<X> target)
            throws WebDriverException {
        waitForVaadin();
        return wrappedElement.getScreenshotAs(target);
    }

    @Override
    public Rectangle getRect() {
        waitForVaadin();
        return wrappedElement.getRect();
    }

    /**
     * Gets all the class names set for this element.
     *
     * @return a set of class names
     */
    public Set<String> getClassNames() {
        String classAttribute = getDomAttribute("class");
        Set<String> classes = new HashSet<>();
        if (classAttribute == null) {
            return classes;
        }
        classAttribute = classAttribute.trim();
        if (classAttribute.isEmpty()) {
            return classes;
        }

        Collections.addAll(classes, classAttribute.split("[ ]+"));
        return classes;
    }

    /**
     * Checks if this element has the given class name.
     * <p>
     * Matches only full class names, i.e. has ("foo") does not match
     * class="foobar bafoo"
     *
     * @param className
     *            the class name to check for
     * @return <code>true</code> if the element has the given class name,
     *         <code>false</code> otherwise
     */
    public boolean hasClassName(String className) {
        if (className == null || className.isEmpty()) {
            return false;
        }

        return getClassNames().contains(className);
    }

    @Override
    public boolean equals(Object obj) {
        if (wrappedElement == null) {
            return false;
        }
        return wrappedElement.equals(obj);
    }

    @Override
    public int hashCode() {
        if (wrappedElement == null) {
            return 32;
        }

        return wrappedElement.hashCode();
    }

    @Override
    public boolean compareScreen(String referenceId) throws IOException {
        return ScreenshotComparator.compareScreen(referenceId,
                getCommandExecutor().getReferenceNameGenerator(),
                getCommandExecutor().getImageComparison(), this,
                (HasCapabilities) getDriver());
    }

    @Override
    public boolean compareScreen(File reference) throws IOException {
        return ScreenshotComparator.compareScreen(reference,
                getCommandExecutor().getImageComparison(),
                (TakesScreenshot) this, (HasCapabilities) getDriver());

    }

    @Override
    public boolean compareScreen(BufferedImage reference, String referenceName)
            throws IOException {
        return ScreenshotComparator.compareScreen(reference, referenceName,
                getCommandExecutor().getImageComparison(),
                (TakesScreenshot) this, (HasCapabilities) getDriver());
    }

    /***
     * Scrolls the element into the visible area of the browser window
     */
    public void scrollIntoView() {
        callFunction("scrollIntoView");
    }

    /**
     * Scrolls the element into the visible area of the browser window with the
     * given options.
     *
     * @param options
     *            the scroll options, e.g.
     *            {@code Map.of("block", "end", "inline", "end")}
     * @see <a href=
     *      "https://developer.mozilla.org/en-US/docs/Web/API/Element/scrollIntoView">Element.scrollIntoView()</a>
     * @since 10.1
     */
    public void scrollIntoView(Map<String, Object> options) {
        callFunction("scrollIntoView", options);
    }

    /**
     * Ensures the element is interactable by scrolling it into the browser
     * viewport if {@link TestBenchCommands#isAutoScrollIntoView()} is enabled
     * and the element is outside the viewport or clipped by a scrollable
     * ancestor.
     * <p>
     * Intended for methods that use the Selenium Actions API
     * ({@code moveToElement}, {@code doubleClick}, {@code contextClick}), which
     * require the element to be physically within the viewport.
     * <p>
     * After scrolling, waits for the browser to render a couple of animation
     * frames, because components such as {@code vaadin-grid} reposition their
     * content in a {@code requestAnimationFrame} callback triggered by the
     * scroll event. Without the wait, the Actions API may read the element
     * position before it has been updated and throw
     * {@link org.openqa.selenium.interactions.MoveTargetOutOfBoundsException}.
     */
    private void ensureInteractable() {
        try {
            if (getCommandExecutor().isAutoScrollIntoView()) {
                if (!isElementVisibleInViewport()) {
                    scrollIntoView(
                            Map.of("block", "nearest", "inline", "nearest"));
                    waitForAnimationFrames();
                }
            }
        } catch (Exception e) {
        }
    }

    /**
     * Waits until the browser has rendered two animation frames, so that
     * {@code requestAnimationFrame} callbacks scheduled by scroll listeners
     * have run, including any follow-up updates they schedule. Falls back to a
     * short timeout in case the page does not render frames, e.g. when it is in
     * a background tab.
     */
    private void waitForAnimationFrames() {
        ((JavascriptExecutor) getDriver()).executeAsyncScript("""
                var done = arguments[arguments.length - 1];
                var timeout = setTimeout(done, 200);
                requestAnimationFrame(function() {
                  requestAnimationFrame(function() {
                    clearTimeout(timeout);
                    done();
                  });
                });
                """);
    }

    /**
     * Ensures the element is visible by scrolling it into view if
     * {@link TestBenchCommands#isAutoScrollIntoView()} is enabled and the
     * element is not displayed (e.g. {@code display:none} or detached).
     * <p>
     * Intended for methods that use the WebElement API ({@code clear},
     * {@code getText}, etc.), where WebDriver handles its own scrolling
     * internally and only needs the element to be rendered.
     */
    private void ensureVisible() {
        try {
            if (getCommandExecutor().isAutoScrollIntoView()) {
                if (!wrappedElement.isDisplayed()) {
                    scrollIntoView();
                }
            }
        } catch (Exception e) {
        }
    }

    /**
     * Checks whether the element is visible within the browser viewport and not
     * clipped by any scrollable ancestor container.
     *
     * @return {@code true} if the element is in the viewport, {@code true} on
     *         error as a safe fallback
     */
    private boolean isElementVisibleInViewport() {
        try {
            return (boolean) executeScript(
                    """
                            try {
                              var elem = arguments[0];
                              var rect = elem.getBoundingClientRect();
                              if (rect.width === 0 && rect.height === 0) return false;
                              var vw = window.innerWidth || document.documentElement.clientWidth;
                              var vh = window.innerHeight || document.documentElement.clientHeight;
                              if (rect.bottom < 0 || rect.top > vh || rect.right < 0 || rect.left > vw) return false;
                              var parent = elem.parentElement;
                              while (parent) {
                                var style = getComputedStyle(parent);
                                var overflow = style.overflow + style.overflowX + style.overflowY;
                                if (/auto|scroll|hidden/.test(overflow)) {
                                  var parentRect = parent.getBoundingClientRect();
                                  if (rect.bottom <= parentRect.top || rect.top >= parentRect.bottom
                                      || rect.right <= parentRect.left || rect.left >= parentRect.right) return false;
                                }
                                parent = parent.parentElement;
                              }
                              return true;
                            } catch(e) { return true; }
                            """,
                    this);
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * Waits the given number of seconds for the given condition to become
     * neither null nor false. {@link NotFoundException}s are ignored by
     * default.
     * <p>
     * Use e.g. as
     * <code>waitUntil(ExpectedConditions.presenceOfElementLocated(by), 10);</code>
     *
     * @param <T>
     *            The return type of the {@link ExpectedCondition} and this
     *            method
     * @param condition
     *            Models a condition that might reasonably be expected to
     *            eventually evaluate to something that is neither null nor
     *            false.
     * @param timeoutInSeconds
     *            The timeout in seconds for the wait.
     * @return The condition's return value if it returned something different
     *         from null or false before the timeout expired.
     *
     * @throws TimeoutException
     *             If the timeout expires.
     *
     * @see FluentWait#until
     * @see ExpectedCondition
     */
    protected <T> T waitUntil(ExpectedCondition<T> condition,
            long timeoutInSeconds) {
        return new WebDriverWait(getDriver(),
                Duration.ofSeconds(timeoutInSeconds)).until(condition);
    }

    /**
     * Waits up to 10 seconds for the given condition to become neither null nor
     * false. {@link NotFoundException}s are ignored by default.
     * <p>
     * Use e.g. as
     * <code>waitUntil(ExpectedConditions.presenceOfElementLocated(by));</code>
     *
     * @param <T>
     *            The return type of the {@link ExpectedCondition} and this
     *            method
     * @param condition
     *            Models a condition that might reasonably be expected to
     *            eventually evaluate to something that is neither null nor
     *            false.
     * @return The condition's return value if it returned something different
     *         from null or false before the timeout expired.
     *
     * @throws TimeoutException
     *             If 10 seconds passed.
     *
     * @see FluentWait#until
     * @see ExpectedCondition
     */
    protected <T> T waitUntil(ExpectedCondition<T> condition) {
        return waitUntil(condition, 10);
    }

    @Override
    public void setProperty(String name, String value) {
        internalSetProperty(name, value);
    }

    @Override
    public void setProperty(String name, Boolean value) {
        internalSetProperty(name, value);
    }

    @Override
    public void setProperty(String name, Double value) {
        internalSetProperty(name, value);
    }

    @Override
    public void setProperty(String name, Integer value) {
        internalSetProperty(name, value);
    }

    @Override
    public String getPropertyString(String... propertyNames) {
        Object value = getProperty(propertyNames);
        if (value == null) {
            return null;
        }
        if (value instanceof String) {
            return (String) value;
        }

        throw new IllegalArgumentException("The property is of type "
                + value.getClass().getName() + ", not String");
    }

    @Override
    public Boolean getPropertyBoolean(String... propertyNames) {
        Object value = getProperty(propertyNames);
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        throw new IllegalArgumentException("The property is of type "
                + value.getClass().getName() + ", not Boolean");
    }

    @Override
    public TestBenchElement getPropertyElement(String... propertyNames) {
        return (TestBenchElement) getProperty(propertyNames);
    }

    @Override
    public List<TestBenchElement> getPropertyElements(String... propertyNames) {
        return (List<TestBenchElement>) getProperty(propertyNames);
    }

    @Override
    public Double getPropertyDouble(String... propertyNames) {
        Object value = getProperty(propertyNames);
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        throw new IllegalArgumentException("The property is of type "
                + value.getClass().getName() + ", not Number");
    }

    @Override
    public Integer getPropertyInteger(String... propertyNames) {
        Double number = getPropertyDouble(propertyNames);
        return (number == null) ? null : number.intValue();
    }

    private void internalSetProperty(String name, Object value) {
        if (isFirefox() && value instanceof Double) {
            executeScript("arguments[0][arguments[1]]=Number(arguments[2])",
                    this, name, String.valueOf((value)));
        } else {
            executeScript("arguments[0][arguments[1]]=arguments[2]", this, name,
                    value);
        }
    }

    @Override
    public Object getProperty(String... propertyNames) {
        String script = "var value = arguments[0];"
                + createPropertyChain(propertyNames) + ";";
        Object[] jsParameters = Stream
                .concat(Stream.of(this), Stream.of(propertyNames)).toArray();

        if (isFirefox()) {
            String isNumberScript = script + "return typeof value == 'number';";
            boolean number = (boolean) executeScript(isNumberScript,
                    jsParameters);

            if (number) {
                String str = (String) executeScript(
                        script + "return value.toString();", jsParameters);
                return Double.parseDouble(str);
            }
        }
        return executeScript(script + "return value;", jsParameters);
    }

    private static String createPropertyChain(String[] propertyNames) {
        String result = "";
        for (int i = 0; i < propertyNames.length; i++) {
            result += "if (typeof value != 'undefined') value = value[arguments["
                    + (i + 1) + "]];";

        }
        return result;
    }

    /**
     * Executes the given JavaScript in the context of the currently selected
     * frame or window. The script fragment provided will be executed as the
     * body of an anonymous function.
     * <p>
     * This method wraps any returned {@link WebElement} as
     * {@link TestBenchElement}.
     *
     * @param script
     *            the script to execute
     * @param args
     *            the arguments, available in the script as
     *            {@code arguments[0]...arguments[N]}
     * @return whatever
     *         {@link JavascriptExecutor#executeScript(String, Object...)}
     *         returns
     * @throws UnsupportedOperationException
     *             if the underlying driver does not support JavaScript
     *             execution
     * @see JavascriptExecutor#executeScript(String, Object...)
     */
    protected Object executeScript(String script, Object... args) {
        return getCommandExecutor().executeScript(script, args);
    }

    @Override
    public Object callFunction(String methodName, Object... args) {
        // arguments[0].method(arguments[1],arguments[2],arguments[3])
        String paramPlaceholderString = IntStream.range(1, args.length + 1)
                .mapToObj(i -> "arguments[" + i + "]")
                .collect(Collectors.joining(","));
        Object[] jsParameters = Stream.concat(Stream.of(this), Stream.of(args))
                .toArray(size -> new Object[size]);

        return executeScript("return arguments[0]." + methodName + "("
                + paramPlaceholderString + ")", jsParameters);
    }

    /**
     * Dispatches (fires) a custom event of the given type on the element.
     * <p>
     * The event is created without any parameters.
     *
     * @param eventType
     *            the type of custom event to dispatch
     */
    public void dispatchEvent(String eventType) {
        executeScript(
                "arguments[0].dispatchEvent(new CustomEvent(arguments[1]));",
                this, eventType);
    }

    /**
     * Dispatches (fires) a custom event of the given type on the element with
     * the given properties
     *
     * @param eventType
     *            the type of custom event to dispatch
     * @param customEventInit
     *            map with properties and values that will be used to initialize
     *            the event
     * @since 6.1
     */
    public void dispatchEvent(String eventType,
            Map<String, Object> customEventInit) {
        executeScript(
                "arguments[0].dispatchEvent(new CustomEvent(arguments[1], arguments[2]));",
                this, eventType, customEventInit);
    }

    /**
     * Gets the parent element of this element.
     *
     * @return The parent as TestBenchElement, can be null.
     * @since 9.4
     */
    public TestBenchElement getParent() {
        return getPropertyElement("parentElement");
    }

    /**
     * Not implemented. This method is not supported for the
     * {@link TestBenchElement}. Use {@code $} instead to find elements in the
     * shadow root.
     *
     * Example usage:
     *
     * <pre>
     * {@code
     * TestBenchElement element = ...;
     * TestBenchElement child = element.$(TestBenchElement.class).id("elementid");
     * }
     * </pre>
     *
     * @return the {@link SearchContext} representing the shadow root.
     * @deprecated This method is deprecated. Use {@code $} instead to find
     *             elements in the shadow root.
     * @since 9.4
     */
    @Override
    @Deprecated
    public SearchContext getShadowRoot() {
        throw new UnsupportedOperationException("getShadowRoot");
    }

    /**
     * Get list of immediate children of this element.
     *
     * @return List of TestBenchElements
     * @since 9.4
     */
    public List<TestBenchElement> getChildren() {
        return getPropertyElements("children");
    }

    /**
     * Hover mouse pointer on this element.
     *
     * Note: This works well only if this element is atomic.
     *
     * @since 9.4
     */
    public void hover() {
        ensureInteractable();
        waitForVaadin();
        Actions action = new Actions(getDriver());
        action.moveToElement(this).perform();
    }
}
