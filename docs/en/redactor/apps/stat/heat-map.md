# Click map

The click map shows where visitors click on a page. Open **Statistics → Click map**, select a period, then select a page name. The list contains accessible pages in the current domain with recorded clicks.

## Enable measurement

Select **Statistics + click map** in the template or template group. The tracker is inserted automatically. **Statistics** measures traffic only, **Disabled** stops measurement, and **Inherit setting** uses the parent setting. The template takes precedence over its group.

Globally, `statMode=none` disables all measurement; `statEnableClickTracking=false` disables only the click map, even when enabled in a template.

Clicks are recorded only with statistical cookie consent. In existing installations, add the cookie definition if missing:

- **Cookie name:** `wj_hm_*`
- **Category:** Statistical
- **Type:** `http`
- **Lifetime:** 24 hours
- **Purpose:** Temporarily stores clicks until they are delivered to generate the map.

Then allow statistical cookies on the website. New installations already include the definition.

On the **Basic** tab of a template or template group, set **Click map container CSS selector**, for example `#article`. A template with a blank field inherits the selector from its template group. If the group has no selector, WebJET uses `statHeatMapMainContainerSelector` from **Settings → Configuration** (default `.container`). If that value is also blank, the tracker measures the entire page.

### Migrate from the legacy component

1. Search pages, including shared headers and footers, for `sk.iway.iwcm.components.stat.StatApp` and `/components/stat/heat_map_tracker.jsp`. Check the selector saved in the old `container` parameter.
2. Set the selector for each affected template to match its current layout and enable **Statistics + click map** in the template or template group. Remove the entire legacy include and publish the pages. WebJET inserts the tracker automatically.
3. On a page from each affected template, allow statistical cookies, click in the area you want to measure, and visit another page. Open the click map in the administration and check the position of the click.

## Preview

The preview shows the click map and top hotspots. **Map width** lists groups with click counts and defaults to the most popular. Fixed, centered containers are grouped by container width. Other groups use the exact window width. Groups remain separate even at the same numeric width.

When a selector is set, the tracker records clicks inside matching containers. Use standard CSS selector syntax. An invalid selector or a missing container prevents recording.

If a fixed container width cannot be reliably determined, window width is used. If a matching container is missing from the preview, a warning appears and the map is hidden; stored data is preserved.

- **Display** changes the preview scale, not the page width.
- Scroll with the mouse wheel. Sticky headers also cover click markers beneath them.
- **Map opacity** adjusts the color overlay; **Show map** hides or displays it.
- Use **Reload preview** after a loading error. The button reloads the preview without clearing the server cache.
- The button in the upper-right corner toggles full-screen view.

Colors from blue to red indicate increasing click density. The scale adapts to the selected data and stays unchanged while scrolling. Color does not represent an area's percentage of clicks.

The server caches click counts by width for up to 30 seconds and the color overlay images for 5 minutes (300 seconds) by default. A new click may appear in the count for a selected area or in the top hotspots panel before it appears on the map. To check for recent clicks, reload the preview after the image cache expires.

Administrators can change how long the server caches images by setting `statHeatMapImageTimeout` in seconds under **Settings → Configuration**.

## Page versions

The preview defaults to published content at the end of the period. If unavailable, a notice explains whether current content is shown or no preview is available. Use **Page version** to select a specific version or **All versions**. The list contains up to 100 of the latest published versions in the period; select an earlier period for older versions.

Selecting a version changes both the preview content and the click map. **Period** beside the version selector shows the days used to filter clicks. When comparing versions, each version shows its own date range. The map includes clicks at the selected width for the days when that version was published within the reporting period. If no clicks are available, the message shows this date range and the map width. The version remains available with a zero click count.

Clicks are assigned by whole days. Versions published on the same day can therefore include the same clicks; **All versions** counts each click once. Scheduled publication times are approximate.

Templates, headers, footers, menus, applications and images use current resources. For example, the **News** application loads current articles using the settings saved in the selected page version. Changes to layout or content height can shift the map relative to the original clicks.

The preview runs inline JavaScript and local JavaScript files when the site's security policy allows them. Files must share the preview's scheme, host and port. The preview blocks third-party scripts, including scripts from a CDN. Components that depend on these scripts may look different.

## Compare two versions

If the period contains at least two published versions, click **Compare versions**. Select different versions in **Version A** and **Version B**. Previews share width, scale, opacity and map visibility, but scroll independently.

Each version has its own click count and color scale; matching colors do not mean equal counts. Counts are not adjusted for traffic or how long a version was published. Versions without clicks appear without the overlay. Click **Compare versions** again to restore the original preview.

## Clicks in an area

Enable **Select area** and drag a rectangle. The count and percentage of clicks for the selected period, version and width appear below the preview. You can scroll with the mouse wheel while selecting. Area selection is unavailable when comparing versions.

Disable **Select area** or click **Clear area** to remove the selection. Changing the version or width, or reloading the preview, also clears it.

## Top hotspots

Use <button class="btn btn-sm btn-primary" type="button" title="Hotspots" aria-label="Hotspots"><i class="ti ti-list-numbers" aria-hidden="true"></i></button> to show or hide up to five of the busiest non-overlapping areas, with click counts and percentages for the current selection. Click a row to scroll to the highlighted area. Hiding the panel gives the preview more space. The panel is hidden when comparing versions.

## Delivery and limitations

Clicks wait in cookies for the next server request. Final clicks before leaving, or clicks on cached pages, may remain undelivered. The limit is 16 cookies, totaling 2 KiB, with a 24-hour lifetime; exceeding it discards the oldest pending clicks. The map does not record mouse movement or sessions.

Administrators can [aggregate historical clicks](../../../admin/settings/cronjob/README.md#aggregate-historical-clicks) or remove data with the database cleanup tool. `statHeatMapCellSize` controls cell size for rendering and aggregation (default `5`, meaning 5 × 5 CSS pixels). Larger cells reduce precision; reducing the size later cannot restore merged coordinates.

## Existing data

Older records are preserved. Clicks without a window width appear under **1920 px**; their positions are approximate. They are not recalculated or merged with container groups.

The domain is assigned from the source page's current domain. Records whose page or domain cannot be found remain stored but are not displayed. Historical domain changes are not reconstructed.
