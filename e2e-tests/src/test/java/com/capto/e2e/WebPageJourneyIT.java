package com.capto.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Page.GetByRoleOptions;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** A new user on a phone, in a real browser. */
class WebPageJourneyIT {

    private static final String EMAIL = "phone@capto.test";
    private static final Pattern VERIFICATION_LINK = Pattern.compile("http://localhost:8180/\\S+");

    private Playwright playwright;
    private Page page;

    @BeforeEach
    void openThePage() {
        playwright = Playwright.create();
        BrowserContext phone = playwright.chromium().launch().newContext(new Browser.NewContextOptions()
                .setViewportSize(390, 844).setHasTouch(true).setIsMobile(true)
                .setTimezoneId("Africa/Tunis"));
        page = phone.newPage();
        page.navigate(CaptoStack.webPage());
    }

    @AfterEach
    void closeTheBrowser() {
        playwright.close();
    }

    @Test
    void aNewUserFollowsTheirTasksFromAPhone() {
        signUp();
        assertThat(page.locator("#statistics")).containsText("No task completed or overdue yet");

        paste("The mini project is due on 31 December before midnight.");
        Locator project = suggestion("Submit the mini project");
        Locator presentation = suggestion("Prepare the presentation");
        assertThat(project.getByLabel("Deadline")).hasValue("2026-12-31T23:59");
        presentation.getByLabel("Task").fill("Prepare the slides");
        project.getByText("Add to my tasks").click();
        assertThat(tasks()).containsText("Submit the mini project");

        presentation.getByText("Add to my tasks").click();
        assertThat(presentation.getByText("Ignore")).isVisible();
        assertThat(tasks()).not().containsText("Prepare the slides");
        assertThat(presentation.getByLabel("Task")).hasValue("Prepare the slides");
        presentation.getByLabel("Deadline").fill("2099-01-05T18:00");
        presentation.getByText("Add to my tasks").click();
        assertThat(tasks()).containsText("Prepare the slides");
        assertThat(page.locator("#statistics")).containsText("1 of 2 accepted without correction");

        paste("Reminder: the mini project is due on 31 December.");
        assertThat(page.locator(".warning")).hasText("You may already have this task: “Submit the mini project”.");
        suggestion("Submit the mini project").getByText("Ignore").click();
        assertThat(page.locator("#statistics")).containsText("1 of 3 accepted without correction");

        page.getByLabel("Prepare the slides").first().check();
        assertThat(tasks()).not().containsText("Prepare the slides");
        assertThat(page.locator("#statistics")).containsText("done before the deadline");
        button("Done").click();
        assertThat(tasks()).containsText("Prepare the slides");

        assertThat(widthOfTheContent()).isLessThanOrEqualTo(390);
        button("Sign out").click();
        assertThat(button("Create an account")).isVisible();
    }

    @Test
    void aFailedAnalysisCanBeStartedAgain() {
        CaptoStack.signUp("retry@capto.test");
        button("Sign in").click();
        page.locator("#username").fill("retry@capto.test");
        page.locator("#password").fill(CaptoStack.PASSWORD);
        page.locator("#kc-login").click();

        paste("Dentist on 1 February at 9.");
        assertThat(page.locator(".failure")).containsText("Your message is saved, but it could not be read.");
        button("Try again").click();

        assertThat(suggestion("Go to the dentist").getByLabel("Deadline")).hasValue("2027-02-01T09:00");
    }

    private void signUp() {
        button("Create an account").click();
        page.locator("#email").fill(EMAIL);
        page.locator("#firstName").fill("Amal");
        page.locator("#lastName").fill("Ben Salah");
        page.locator("[type=submit]").click();
        assertThat(page.locator("body")).containsText("verify your email");
        page.navigate(verificationLink());
        page.locator("#password-new").fill(CaptoStack.PASSWORD);
        page.locator("#password-confirm").fill(CaptoStack.PASSWORD);
        page.locator("[type=submit]").click();
        assertThat(page.locator("#profile")).hasText("Amal Ben Salah");
    }

    private static String verificationLink() {
        String id = await().until(() -> CaptoStack.mailbox().get().uri("/search?query=to:{email}", EMAIL)
                .retrieve().body(JsonNode.class).get("messages").path(0).path("ID").asString(""), found -> !found.isEmpty());
        Matcher link = VERIFICATION_LINK.matcher(CaptoStack.mailbox().get().uri("/message/{id}", id)
                .retrieve().body(JsonNode.class).get("Text").asString());
        assertThat(link.find()).isTrue();
        return link.group();
    }

    private void paste(String message) {
        page.getByLabel("Message", new Page.GetByLabelOptions().setExact(true)).fill(message);
        button("Find my tasks").click();
        assertThat(page.locator(".capture").first()).containsText(message);
    }

    /** The suggestions of the last pasted message come first. */
    private Locator suggestion(String title) {
        Locator titles = page.locator(".suggestion input:not([type])");
        assertThat(titles.first()).isVisible();
        int index = titles.all().stream().map(Locator::inputValue).toList().indexOf(title);
        String form = "suggestion-" + title.hashCode() + "-" + System.nanoTime();
        page.locator(".suggestion").nth(index).evaluate("(node, id) => node.id = id", form);
        return page.locator("#" + form);
    }

    private Locator tasks() {
        return page.locator("#engagements");
    }

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new GetByRoleOptions().setName(name).setExact(true));
    }

    private int widthOfTheContent() {
        return (int) page.evaluate("document.documentElement.scrollWidth");
    }
}
