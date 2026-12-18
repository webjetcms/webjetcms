Feature('admin.data-deleting');

Before(({ I, login }) => {
    login('admin');
});

Scenario("overenie prvotneho zoznamu", async ({ I, DT, DTE }) => {
  I.amOnPage("/admin/v9/settings/database-delete/");
  DTE.waitForLoader();
  I.seeElement("div.toast-message");
  let rows = await I.getTotalRows();
  I.assertAbove(rows+1, 20, "Nedostatocny pocet zaznamov");

  I.fillField({css: "#dateDependentEntriesTable_extfilter input.dt-filter-from-from"}, "15.06.2020");
  I.fillField({css: "#dateDependentEntriesTable_extfilter input.dt-filter-to-from"}, "21.06.2020");
  I.seeElement("div.toast-message");
  I.toastrClose();
  I.click({css: "#dateDependentEntriesTable_extfilter button.filtrujem"});
  // Counting records across all cleanup tables can exceed the generic 40-second wait on production data.
  I.waitForInvisible("#dateDependentEntriesTable_processing", 90);
  DT.waitForLoader("dateDependentEntriesTable");
  I.dontSeeElement("div.toast-message");

  //chybne stranky
  I.see("54", {css: "tr:nth-child(4)"});
  //monitorovanie servera
  I.see("79 343", {css: "tr:nth-child(12)"});
  //CRON
  I.see("2", {css: "tr:nth-child(19)"});

  rows = await I.getTotalRows();
  I.assertAbove(rows+1, 20, "Nedostatocny pocet zaznamov");
});

Scenario('cache-objects', async ({ I, DT }) => {
  // A public request with its own User-Agent creates a fresh BrowserDetector cache entry.
  const userAgent = 'cache-objects-autotest-' + I.getRandomText();
  await I.sendGetRequest('/test-stavov/test_volnych_poli_sablony.html', {
    'User-Agent': userAgent,
    'x-auth-token': ''
  });
  I.seeResponseCodeIs(200);
  I.amOnPage("/admin/v9/settings/cache-objects/");
  I.waitForText('Čistenie databázy', 10);
  I.waitForText('Cache objekty', 10, '.nav-link.active');
  DT.filterContains("name", userAgent);
  I.see(userAgent, "#datatableInit tbody td.dt-row-edit");
  // Audit notification caches can be cleared by other tests and are not a fixture of this screen.
  DT.filterContains("name", "missing-cache-autotest-" + I.getRandomText());
  I.seeElement("#datatableInit tbody td.dt-empty");
  DT.filterContains("name", userAgent);
  I.see(userAgent, "#datatableInit tbody td.dt-row-edit");

  I.amOnPage("/admin/v9/settings/persistent-cache-objects/");
  I.waitForText('Persistent cache objekty', 10, '.nav-link.active');
  const cacheRow = locate('#datatableInit tbody tr').withText(I.getDefaultDomainName() + '/admin/mem.jsp');
  I.waitForVisible(cacheRow);
  const intervalText = await I.grabTextFrom(cacheRow.find('td').at(4));
  const refreshMinutes = Number(intervalText.replace(/\s/g, ''));
  const nextRefresh = I.parseDateTime(await I.grabTextFrom(cacheRow.find('td').at(5)));
  I.assertAbove(refreshMinutes, 0, 'The fixture must have a refresh interval.');
  I.assertTrue(nextRefresh !== null, 'The next refresh must be a date and time.');
  // The table shows the next scheduled refresh, which can fall after midnight.
  const lastRefresh = nextRefresh.getTime() - refreshMinutes * 60000;
  const age = Date.now() - lastRefresh;
  I.assertTrue(age >= 0 && age < 24 * 60 * 60000, 'The cache entry must have been refreshed in the past 24 hours.');
});

Scenario('test permissions', ({ I }) => {
  I.amOnPage("/admin/v9/settings/database-delete/?removePerm=cmp_data_deleting");
  I.see("Na túto aplikáciu/funkciu nemáte prístupové práva");
  I.amOnPage("/admin/v9/settings/cache-objects/");
  I.see("Na túto aplikáciu/funkciu nemáte prístupové práva");
  I.amOnPage("/admin/v9/settings/persistent-cache-objects/");
  I.see("Na túto aplikáciu/funkciu nemáte prístupové práva");
});

Scenario('logout', ({ I }) => {
  I.logout();
});
