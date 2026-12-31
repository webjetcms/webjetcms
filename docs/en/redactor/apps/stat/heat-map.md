# Click map

The click map shows which parts of the page visitors are clicking on. Open **Statistics → Click Map**, select a date range, and click on the page name. The list contains pages on the current domain with recorded clicks that you have access to.

![List of pages with click counts](heat-map-list.png)

## Turning on the measurement

In the template or template group, select **Statistics + Clickmap**. The script will be inserted automatically. **Statistics** measures only traffic, **Off** stops measurement, and **Inherit Settings** applies the parent level. The template takes precedence over the template group. Also enter a value in the CSS selector of the clickmap container, you can separate multiple selectors with a comma, for example `section div.container,article div.container`.

![Enabling click map in Article_heatmap template](heat-map-tracking.png)

The global setting `statMode=none` disables all measurement; `statEnableClickTracking=false` disables only the click map even when enabled in the template.

Clicks are only recorded with consent to statistical cookies. In an existing installation, add the missing cookie definition:

- **Cookie name:** `wj_hm_*`
- **Category:** Statistical
- **Type:** `http`
- **Validity:** 24 hours
- **Purpose:** Temporarily stores clicks until they are sent to create a map.

Then enable statistical cookies on the website. New installations already include the definition.

On the **Basic** tab in your template or template group, set the **CSS Clickmap Container Selector**, for example `#article`. If you leave the field empty in the template, the selector from the template group will be used. If the selector is not set in the group either, `statHeatMapMainContainerSelector` from **Settings → Configuration** will be used (default `.container`). If this value is also empty, the entire page will be measured.

### Transition from an older component

1. In the pages, including the common headers and footers, search for the term `sk.iway.iwcm.components.stat.StatApp` and the path `/components/stat/heat_map_tracker.jsp`. Find out which selector was stored in the parameter `container`.
2. In the relevant templates, set the selector according to the current page layout and enable **Statistics + Click Map** in the template or template group. Remove the entire original application embed and publish the pages. WebJET will add the script automatically.
3. On the page of each affected template, enable statistical cookies, click into the measured area and go to the next page. In the administration, open the click map and verify the click location.

## Width selection and preview

The preview shows a click map and a panel of the most clicked areas.

![Clickmap page preview](heat-map-preview.png)

**Map Width** offers groups with click counts and defaults to the most commonly used one. It groups fixed centered containers by container width, others by exact window width. Groups remain separate even with the same numeric width.

![Map for a container with a width of 1760 pixels](heat-map-width.png)

When a selector is set, only clicks in matching containers are recorded. Use a standard CSS selector. Clicks are not recorded when an invalid selector or a missing container is used.

If a fixed container width cannot be reliably determined, the window width is used. If a matching container is missing from the preview, a warning is displayed and the map is hidden; saved data is preserved.

### Display size

**View** scales the preview, not the page width.

![Zoom out to 50 percent](heat-map-scale.png)

### Page scrolling

Scroll the preview with the mouse wheel. The pinned header also hides the click markers below it.

![Click map after scrolling page content](heat-map-scroll.png)

### Map overlay and hiding

**Map Opacity** adjusts the intensity of the color layer.

![Color layer opacity set to 25 percent](heat-map-opacity.png)

The **Show Map** toggle hides or shows the layer.

![Preview with temporarily hidden color layer](heat-map-hidden.png)

### Restore preview

If a loading error occurs, use **Refresh Preview**. The button reloads the preview without clearing the server cache.

Click counts for individual widths are cached in the server cache for up to 30 seconds, and color map layer images are cached for 5 minutes (300 seconds) by default. Therefore, a new click may be counted in the selected area or in the top clicks panel before you see it on the map. Refresh the preview after the images expire when verifying new clicks.

In **Settings → Configuration**, the administrator can set the image validity time in seconds using the `statHeatMapImageTimeout` variable.

![Reload Preview Button](heat-map-reload.png)

### Full screen

Use the button in the upper right corner to enlarge the preview to full screen or to go back.

![Fullscreen map preview](heat-map-fullscreen.png)

### Map colors

Colors from blue to red indicate increasing click density. The scale adapts to the selected data and does not change as you scroll. The color does not indicate the percentage of clicks in the area.

## Page versions

By default, the preview shows published content towards the end of the period. If it is not available, it will warn that the current content is being used or that the preview is unavailable. In the **Page Version** field, select a specific version or **All Versions**. The list contains up to 100 of the most recent published versions for the period; look for older versions in an earlier period.

![Select a specific published version of the page](heat-map-version.png)

Selecting a version changes the preview content and the click map. After selecting a version, **Period** appears with the range of days used to filter the clicks. When comparing, each version has its own range. The map includes only the days during which the selected version was published within the selected period and clicks for the selected width. If clicks are missing, the message will indicate the range of those days and the width of the map. The version can be viewed further with zero clicks.

Clicks are attributed across days. Versions published on the same day may therefore have the same clicks; **All versions** will be counted each time. The scheduled publishing time is approximate.

The template, header, footer, menus, apps, and images use current sources. For example, the **News** app loads current articles according to the settings saved in the selected version of the page. Changes to the layout or content height may shift the map relative to the original clicks.

The preview runs JavaScript embedded directly in HTML as well as local JavaScript files if the site's security policy allows it. The file address must have the same protocol, host, and port as the preview address. The preview blocks scripts from external sources, including CDNs. Therefore, components that require them may display differently.

## Comparison of two versions

If the period contains at least two published versions, click **Compare Versions**. In the **Version A** and **Version B** fields, select the different versions.

![Comparison of two published versions of a page](heat-map-comparison.png)

The previews share the width, scale, opacity, and visibility of the map. You can scroll them independently.

![Independent scrolling of the left preview when comparing](heat-map-comparison-scroll.png)

Each version has its own click count and color scheme; the same color does not mean the same count. The counts are not adjusted for traffic or version validity. The version without clicks will be displayed without a color layer.

Clicking **Compare Versions** again will restore the original preview.

![Return from comparison to one version of the page](heat-map-comparison-closed.png)

## Number of clicks in the area

Turn on **Select area** and mark a rectangle with the mouse. Below the preview you will see the number and share of clicks for the selected period, version and width. You can scroll the page with the wheel while selecting. Selection is unavailable when comparing versions.

![Selected area with click count and share](heat-map-area.png)

To cancel the selection, turn off **Select Area**, use the **Cancel Area** button, change the version or width, or refresh the preview.

![Preview after clearing the selected area](heat-map-area-cleared.png)

## Most clicked areas

By button <button class="btn btn-sm btn-primary" type="button" title="Areas" aria-label="Oblasti"><i class="ti ti-list-numbers" aria-hidden="true"></i></button> show or hide up to five most clicked non-overlapping areas with click counts and shares for the current selection. Click a row to move to the highlighted area. The panel is hidden when comparing versions.

![Selected most clicked area and its click share](heat-map-hotspots.png)

Hiding the panel gives you more space for previewing.

![Preview with hidden panel of most clicked areas](heat-map-hotspots-hidden.png)

## Transfer and restrictions

Clicks are stored in cookies for the next server request. Last clicks before exiting or when serving from a cache may not be sent. The limit is 16 cookies, totaling 2 KiB, valid for 24 hours; if exceeded, the oldest unsent clicks are discarded. The map does not record mouse movements or sessions.

The administrator can [merge historical clicks](../../../admin/settings/cronjob/README.md#merge-historical-clicks) or remove the data with the database cleanup tool. `statHeatMapCellSize` specifies the cell size for both rendering and merging (defaults to `5`, i.e. 5 × 5 CSS pixels). Larger cells reduce accuracy; later reduction will not restore merged coordinates.

## Original data

Old records are preserved. Clicks without window width can be found under **1920 px** ; their location is approximate. They are not recalculated or merged with container groups.

The domain is assigned based on the current domain of the source page. Entries without a searchable page or domain will remain stored but will not be displayed. Historical domain changes are not restored.
