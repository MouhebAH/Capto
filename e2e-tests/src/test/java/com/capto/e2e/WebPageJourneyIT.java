package com.capto.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** The whole journey of a new user, on the screen of a phone. */
class WebPageJourneyIT {

    private static final String EMAIL = "phone@capto.test";
    private static final Pattern LINK = Pattern.compile("http\\S+");

    private final RestClient mailbox = CaptoStack.mailbox();

    private Playwright playwright;
    private Page page;

    @BeforeEach
    void openPhone() {
        playwright = Playwright.create();
        Browser browser = playwright.chromium()
                .launch(new BrowserType.LaunchOptions().setArgs(List.of("--no-proxy-server")));
        page = browser.newPage(new Browser.NewPageOptions()
                .setViewportSize(375, 667).setHasTouch(true).setIsMobile(true).setTimezoneId("Africa/Tunis"));
        page.navigate(CaptoStack.webPage());
    }

    @AfterEach
    void close() {
        playwright.close();
    }

    @Test
    void fromSignUpToATaskDoneOnTime() {
        signUp();
        assertThat(page.locator("#accuracy-detail")).hasText("No data yet");

        paste("The mini project is due on 31 December. A presentation follows.");
        Locator project = suggestion("Submit the mini project");
        assertThat(project.getByLabel("Deadline")).hasValue("2026-12-31T23:59");
        accept(project);
        assertThat(openTasks()).hasCount(1);

        Locator presentation = suggestion("Prepare the presentation");
        accept(presentation);
        assertThat(presentation.locator("[name=dueAt]:invalid")).hasCount(1);
        assertThat(openTasks()).hasCount(1);
        presentation.getByLabel("Deadline")
                .fill(LocalDateTime.now().plusDays(7).truncatedTo(ChronoUnit.MINUTES).toString());
        accept(presentation);
        assertThat(openTasks()).hasCount(2);
        assertThat(page.locator("#accuracy")).hasText("50%");

        openTasks().filter(new Locator.FilterOptions().setHasText("Prepare the presentation"))
                .getByRole(AriaRole.BUTTON).click();
        assertThat(openTasks()).hasCount(1);
        assertThat(page.locator("#done li")).containsText("Prepare the presentation");

        paste("This message fails once. The mini project is due on 31 December.");
        page.getByText("Try again", new Page.GetByTextOptions().setExact(true)).click();
        Locator duplicate = suggestion("Submit the mini project");
        assertThat(duplicate).containsText("Possible duplicate of “Submit the mini project”");
        duplicate.getByText("Reject").click();
        assertThat(page.locator(".suggestion")).hasCount(1);

        assertThat((Boolean) page.evaluate("document.documentElement.scrollWidth <= innerWidth"))
                .as("fits the width of the phone").isTrue();

        page.getByText("Sign out").click();
        assertThat(page.getByText("Create an account")).isVisible();
    }

    private void signUp() {
        page.getByText("Create an account").click();
        page.locator("[name=email]").fill(EMAIL);
        page.locator("[name=firstName]").fill("Phone");
        page.locator("[name=lastName]").fill("User");
        page.locator("[type=submit]").click();
        assertThat(page.getByText("You need to verify your email address")).isVisible();

        page.navigate(verificationLink());
        page.locator("[name=password-new]").fill("correct horse battery");
        page.locator("[name=password-confirm]").fill("correct horse battery");
        page.locator("[type=submit]").click();
        assertThat(page.getByLabel("Paste a message")).isVisible();
    }

    private String verificationLink() {
        String id = await().until(() -> mailbox.get().uri("/search?query={query}", "to:" + EMAIL)
                .retrieve().body(JsonNode.class).get("messages"), emails -> !emails.isEmpty())
                .get(0).get("ID").asString();
        Matcher link = LINK.matcher(mailbox.get().uri("/message/{id}", id)
                .retrieve().body(JsonNode.class).get("Text").asString());
        assertThat(link.find()).isTrue();
        return link.group();
    }

    private void paste(String message) {
        page.getByLabel("Paste a message").fill(message);
        page.getByText("Find the tasks").click();
    }

    private static void accept(Locator suggestion) {
        suggestion.getByText("Accept").click();
    }

    /** The first suggestion of the page, once it is the expected one. */
    private Locator suggestion(String title) {
        Locator first = page.locator(".suggestion").first();
        assertThat(first.getByLabel("Task")).hasValue(title);
        return first;
    }

    private Locator openTasks() {
        return page.locator("#open li");
    }
}
