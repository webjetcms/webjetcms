Feature('ai.ai-stat');

Before(({ I, login }) => {
    login('admin');
});

Scenario('statistics charts apply the provider filter', async ({ I }) => {
    I.amOnPage("/admin/v9/settings/ai-stats/");

    I.say("Check elements");

    I.seeElement("#aiStatDataTable_extfilter");
    within("#aiStatDataTable_extfilter", () => {
        I.seeElement("div.dt-extfilter-created");
        I.seeElement("div.dt-extfilter-assistantAction");
        I.seeElement("div.dt-extfilter-assistantProvider");
        I.seeElement("div.dt-extfilter-assistantGroupName");
    });

    within("#graphsDiv > div:nth-child(1) > div:nth-child(1)", () => {
        I.seeElement( locate("h6.amchart-header").withText("Najčastejšie používaný AI asistenti") );
        I.seeElement( locate("#ai-pieChartMostUsed > div").withChild("div.am5-html-container") );
    });

    within("#graphsDiv > div:nth-child(1) > div:nth-child(2)", () => {
        I.seeElement( locate("h6.amchart-header").withText("AI asistenti s najvyšou spotrebou tokenov") );
        I.seeElement( locate("#ai-pieChartMostTokens > div").withChild("div.am5-html-container") );
    });

    within("#graphsDiv > div:nth-child(2)", () => {
        I.seeElement( locate("h6.amchart-header").withText("Použitie AI asistentov za jednotlivé dni") );
        I.seeElement( locate("#ai-lineChartDaysUsage > div").withChild("div.am5-html-container") );
    });

    within("#graphsDiv > div:nth-child(3)", () => {
        I.seeElement( locate("h6.amchart-header").withText("Počet použitých tokenov AI asistentami za jednotlivé dni") );
        I.seeElement( locate("#ai-lineChartDaysTokens > div").withChild("div.am5-html-container") );
    });

    I.waitForElement("#ai-barChartTop10Users .am5-html-container");
    I.seeElement("table#aiStatDataTable");

    const filter = "#aiStatDataTable_extfilter .dt-extfilter-assistantProvider";
    I.clickCss(filter + " button.dropdown-toggle");
    I.click(locate("div.dropdown-menu.show .dropdown-item").withText("OpenAI"));
    I.startRecordingTraffic();
    I.clickCss(filter + " button.dt-filtrujem-assistantProvider");

    const base = "/admin/rest/ai/stat/";
    await I.seeTraffic({ name: "Top users by date", url: base + "barChartTop10Users" });
    const topUsers = new URL(await I.grabTrafficUrl(base + "barChartTop10Users")).searchParams;
    I.assertDeepEqual([...topUsers.keys()], ["created"]);
    I.assertTrue(topUsers.get("created").startsWith("daterange:"));
    for (const chart of ["pieChartMostUsed", "pieChartMostTokens", "lineCharts"]) {
        await I.seeTraffic({ name: chart, url: base + chart, parameters: { created: topUsers.get("created"), provider: "openai" } });
    }
    I.stopRecordingTraffic();
});
