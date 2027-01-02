# Changelog

All notable changes to this project will be documented in this file.

The format is a modified version of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
- `Added` - for new features.
- `Changed ` - for changes in existing functionality.
- `Improved` - for enhancement or optimization in existing functionality.
- `Removed` - for now removed features.
- `Fixed` - for any bug fixes.
- `Other` - for technical stuff.

## Unreleased

### Added

- Title pages in the new interface use the strongest cover hue for readable colors.
- Arabic is a target language of the page translation. The app draws Arabic text in speech bubbles in the correct order (#1730).
### Changed

- Title pages have Sort and Filter buttons under the list header, and each opens its own sheet (new UI only) (#1729).
- The settings, tracking and episode options sheets of a title page have the same cover colors as the page (new UI only) (#1663).
- The new Library interface puts Sort, Filter and list or grid controls in a pinned row on All, Manga and Anime (#1664).
- Update the selected colors, icons, and unselected choice styling of Browse, global search, migration search, and source browse chips in the new interface (#1661).
- With "Use new interface" on, Update and Install on the Extensions tab turn into a ring with a cancel cross. The row says Pending, Downloading and Installing, shows a check mark, and then moves to its new group (#1672).
- "Update all" on the Extensions tab skips an update that just finished (#1672).
- "Update all" on the Extensions tab has the size and color of Update, and the filled buttons end on one line (new UI only) (#1672).
- When an install or update finishes, the groups on the Extensions tab slide open and closed with their first or last row (new UI only) (#1672).
- Show the anime and manga library settings as separate Filter, Sort and Display options sheets. Each choice is one row with a blue pill when it is on. Sort is one list with the first title of your library at the top, and Display shows your covers with their badges. Display options is in the menu, and the sort button shows "Sort: name" (new UI only) (#1657).
- Show the All Library settings in separate Filter, Sort and Display options sheets. Combine each tracker's anime and manga filters in one row and show unfiltered covers and counts (new UI only) (#1659).
- Show the Sort and Display tabs of the episode and chapter sheets as calm rows, reverse the order with a tap on the chosen sort, and add a sort Reset (new UI only) (#1707).
- Show the season settings sheet with filter pairs, season counts, calm sort rows, layout tiles and a live cover card (new UI only) (#1658).
- The download queue shows color only on the item that runs. An item that has not started has no bar, and messages are on the percentage line, so rows keep one height (new UI only) (#1669).
- Anime and manga title pages fade out below the filled header, so there is no hard line (new UI only) (#1670).
- Settings pages have calmer rows. Long names show in full, group labels use the accent color, and an arrow marks category, extension repo and player settings rows that open another page (new UI only) (#1678).
- Choices, texts and category filters in Settings and in extension source settings open as bottom sheets, with one row style and a blue pill on what is chosen (new UI only) (#1679).
- The More tab has the calmer rows of the new Settings pages. A paused queue shows "Paused · 8", and a light novel plugin row that cannot do anything yet does not react to a tap (new UI only) (#1697).
- Updates and Upcoming filter categories in a new sheet, show the active filter count in the top bar, offer Clear filters when everything is hidden, and include a Reset in the sheet (new UI only) (#1698).
- Source filters open in a redesigned sheet that keeps changes until you tap Filter, offers Reset to the source defaults, and an edit without Filter no longer changes later pages (new UI only) (#1698).

### Improved

- Words in translated speech bubbles stay whole when a smaller, still readable text size fits them. Japanese, Chinese and Korean pages do not change (#1730).

### Fixed

- Linked manga chapter filters follow the entry that opened the title page or reader, and local chapters count as downloaded.
- The release extension ABI check ignores unstable R8 synthetic parameter type names.

- The icon of the selected navigation item, and the text of the selected media chip, selected updates and selected library cards, are readable in every built-in theme (#1660).
- "Set as default" in the season settings now saves the Downloaded filter, and quick changes to different season settings are all saved. If you saved a Downloaded default before, set the filter and tap "Set as default" once more (#1716).
- The percentage and the bar in the download queue now update while an item downloads, in both the old and the new interface (#1669).

### Changed

### Removed

### CI

- Pull requests and main now run the unit tests of the domain, core common, light novel contract, light novel plugin and widget modules in a separate job. A failed test in these modules stops a release (#1719).
- Main now runs the Cloudstream unit tests too, so that pull requests can reuse the saved test libraries. A failed unit test job prints the crashes that the test log leaves out (#1719).
- Run the source cover grid and global search field tests on pull requests, and fail when the list of preview tests misses a class (R1336).

### Other

- Save the Robolectric native library in the Actions cache of main, and read it from disk in pull request checks, so that they do not ask Maven Central for it on each run (R1295).

## [0.18.1.565] - 2026-12-24

### Added

- With "Use new interface" on, the library Filter, Sort and Display settings open in a new sheet with hints, Included/Excluded badges, wrapping display mode chips and Reset (#1647).
- With "Use new interface" on, the episode, season and chapter settings open in the same new sheet, with a footer that names the entry (and Reset to defaults for chapters). The season settings have "Set as default" next to the title and Included/Excluded badges. The Upcoming category filter uses the new sheet too, with a Reset (#1648).
- With "Use new interface" on, the episode and chapter settings have filter pairs with counts, a result count with Reset, and sort chips with an order pair. Titles with more than 100 episodes or chapters also have a number range that is not saved. The sheet keeps one height on every tab, and it follows the cover when cover colors are on (#1656).

### Changed

- The Doom and Matrix themes have new colors, with a real light mode and a new dark mode (#1665).
- The loaded part of the player bar uses the main theme color (#1665).
- With "Use new interface" on, Update and Install on the Extensions tab are the same soft tinted button. Their text is readable in every built-in theme (#1666).

### Improved

- With "Use new interface" on, the cards of the Continue row on Library > All fade out at each side where more cards follow. When a card gets keyboard focus, the row shows the whole card without a fade (#1667).

### Fixed

- Text and icons on selected library cards, updates and sort options are readable where the theme's colors allow it. Small notes in Browse and list headers have more contrast (#1665).
- Release builds can now install the Light Novel plugin. The plugin details are read from the plugin-stable release, because the old link pointed at the app release and returned a 404 (#1652).
- Settings > Light novels shows the plugin status: not installed, ready, not trusted, not compatible, or the reason why an install failed (#1709).
- The first start after a new install no longer shows "Updated to" on top of the Welcome screen (#1709).
- "Enable light novels" turns off when you uninstall the Light Novel plugin. An update of the plugin keeps it on (#1709).
- On the anime screen, the Continue button hides while episodes are selected, and Back clears the selection before it leaves the screen (#1656).
- Quick taps on filters, sort, display and Reset in the episode and chapter settings are all saved (#1656).
- Select and Invert on the anime and manga screens stay right when the list updates at the same moment (#1656).
- On the anime and manga screens, a long press no longer selects rows outside the range from the nearest selected row in the list, and no longer crashes after the list changes (#1656).
- Installing the Light Novel plugin from Settings > Light novels no longer fails with "There was a problem parsing the package" (#1708).

### Changed

### Removed

### CI

- A `v*` tag now creates a draft app release. After the owner publishes it, a workflow moves only the entries of that release into its version section on main (#1711).

### Other


## [0.18.1.553] - 2026-12-17

### Added
- Usage analytics now count which features are used: the video player, the manga reader, light novels, and queued downloads with a count bucket, plus which home tab is shown. No titles or other content are sent, and the same off switch applies (#1633).
- Add usage analytics (Firebase), on by default, with an off switch in onboarding and Settings > Security and privacy (#1632).
- With "Use new interface" on, Downloads uses Anime and Manga chips and Browse queue cards. The selected chip survives rotation and process death (#1618).
- Settings > Advanced has a Beta group with a "Use new interface" switch. It is off by default. Screens that are not redesigned yet do not change (#1548).
- With "Use new interface" on, Browse shows the tabs Sources, Extensions, and Migrate, and a chip row that picks Anime, Manga, or Novels. The Novels chip shows only when the Novels plugin is ready. The tab, the chip, and the extension search survive rotation and process death (#1513).
- The redesigned Sources tab opens on All and adds source search, a Last used card, and Undo for disabling or unpinning sources (#1514).
- The redesigned Extensions tab adds an All chip, a Needs action group for untrusted and obsolete extensions, and Update all across anime and manga. A merged Extension repos screen with Anime and Manga sections replaces the two repo screens when "Use new interface" is on (#1515).
- Extension details use the Browse redesign when "Use new interface" is on. Source rows show the source name and language, and clearing cookies confirms the action (#1516).
- With "Use new interface" on, global search is one screen with All, Anime and Manga chips and a hint before the first search. Browse opens it on the chip that Browse shows. Tapping the empty Sources search field lists your recent searches, which you can remove one by one or clear (#1543).
- The redesigned Migrate tab adds an All chip for anime and manga sources, source search, and a labeled sort control (#1517).
- Browse source screens use the new toolbar, filter chips, result cards, and error layout when "Use new interface" is on. Cover-only display works for saved display modes. Add and remove actions offer Undo, and removed artwork stays available until Undo closes (#1542).
- With "Use new interface" on, Updates shows Anime and Manga chips instead of the tab row, and the list uses the Browse cards. Selection mode shows a close icon and the count, and the category filter sheet shows the state of each category. The chips remember your last choice (#1616).
- With "Use new interface" on, History shows All, Anime and Manga chips instead of the tab row, a search field under the top bar, and the Browse cards. All lists anime and manga together, newest first. Clear history on All clears both. The chips remember your last choice (#1617).
- Tapping the History tab again now resumes the newest item of the page or chip on screen. It no longer skips manga, and it no longer starts an episode from the Manga page (#1617).
- Source settings use the Browse redesign when "Use new interface" is on: joined section cards, a bar while loading, and a snackbar when a source rejects a change (#1545).
- Migrate and Copy run in the background, continue after you close the dialog, and post a result notification. A running migration shows its progress in the dialog and in a notification. With "Use new interface" on, the migrate list, the migration search, and the migrate dialog use the Browse redesign (#1544).
- With "Use new interface" on, one Library tab replaces the Anime and Manga library tabs. A chip row picks All, Anime, Manga, or Novels. The Novels chip shows only when the Novels plugin is ready. The All view merges both libraries with a Continue row, a Library Catalog header, category tabs, shared filters and sorts, and selection actions for mixed lists. The new Card grid is the default layout. Navigation, the start screen, and the tag and shortcut paths follow the new tab (#1551).
- With "Use new interface" on, the Anime and Manga views show category chips, a hero card that resumes the title you viewed last, a collection header with sort and filter buttons, and the Card grid. The reader now records how many pages each chapter has (#1552).

### Changed
- The default user agent now reports Chrome 159 instead of Chrome 149, so sources that reject old browsers keep loading (#1595).

### Improved
- Upgrade Compose to 1.13.0 and Material 3 to 1.5.0 (#1560).
- Upgrade OkHttp to 5.5.1, okio to 3.18.2 and kotlinx-serialization to 1.13.0. OkHttp now blocks 8 compromised eMudhra certificates on all devices. With DNS over HTTPS on, a failed lookup is cached for 10 seconds (#1563).

### Fixed
- With "Use new interface" on, the obsolete-extension banner on extension details uses the softer error container colour, and TalkBack reads "In library" on global search covers you already have (#1645).
- Settings > About > Open source licenses now shows generated library and license data (#1615).
- A cover resume button on an anime tells you when no next episode is left, and opens the details screen of a title that has seasons. It used to do nothing (#1552).
- The cover resume button no longer disappears when the unread or unseen badge is turned off (#1552).
- The light novel plugin now shows as compatible when the host meets its minimum version. It always showed as incompatible before, so the Novels chip never appeared (#1613).
- The light novel plugin keeps Import EPUB enabled after completion when a late stall check runs (#1607).
- With "Use new interface" on, the global search field shows a search icon before the query (#1598).
- Source settings: a disabled setting looks disabled and does not open. The multi-select dialog opens with the saved values checked, keeps your choices after the app restarts, and no longer saves an empty set on OK without a change (#1545).
- With "Use new interface" on, anime and manga source results and their Retry and Undo messages stay above the keyboard (#1601).
- Global search no longer drops one of two sources that have the same name and language. The chip row clears the navigation bar and the display cutout in landscape (#1543).
- Both Browse interfaces stop showing the Sources spinner when a source query fails (#1514).
- Both Browse interfaces show an error and stop the Migrate spinner when a source query fails (#1517).
- A failed extension install shows "Install failed" and a failed update shows "Update failed" next to Retry and Dismiss, in both interfaces (#1515).
- The add-repo confirmation opens when the link is opened before the repo list loads, and an open repo dialog stays open when the repo list refreshes, in both interfaces (#1515).
- The app returns to the last tab and its state after Android closes it in the background (#1587).
- NSFW extensions no longer show a "Failed to load extension" toast at each start when "Show in sources and extensions lists" is off. Trusting such an extension now says it stays hidden because NSFW sources are turned off (#1550).
- When every server fails to play an episode, the player stays open and shows Retry and Back. Retry loads fresh links for the same episode and keeps the playback position and pause state (#1570).
- An episode switch that fails shows an error and stops loading without reusing the previous episode's links.
- Pending chapter and episode downloads survive an interruption during startup. Items moved to the front stay there after restart (#1556).
- Cover refresh Cancel stops the displayed refresh. Each library update keeps its own progress notification and Cancel action (#1556).
- Recovery Results has a "Review failed" button when titles fail to apply, so you can change their match. Retry and Review stay disabled while a retry runs (#1569).
- Clear database keeps an unsaved manga that is linked to a manga in your library. It keeps the chapters, reading progress, bookmarks and history. The source list no longer counts these manga (#1567).
- Migration search keeps the source of the title you migrate and lists it first, and it keeps hidden migration flags.
- Moving the source link of a title is one database step, so a failure cannot leave the link on both titles. A failed migration shows its reason.
- After a migration from History, the screen opens the new title.
- The season list in migration shows a Retry snackbar when loading more titles fails.

### Changed

### Removed

### CI
- Pull requests now check that preview builds skip google-services and the Crashlytics mapping upload, debug builds skip google-services, and release builds keep both (#1640).
- Outside contributors can pass PR validation without a Rayniyomi ticket number (#1597).
- Pull requests now check screenshots of shared Compose components on phone and foldable layouts (#1555).
- Pull requests now check a screenshot of every Compose preview in `:app` and `:presentation-core` in a separate "Verify preview screenshots" job, and fail when a preview reads a random value or the clock (#1562).

### Other
- Preview builds (`assembleStablePreview`) work again. They skip the google-services setup and the Crashlytics mapping upload, like debug builds, because Firebase has no app registered for the preview package (#1635).
- Crash reports carry four extra keys: `identity_changed`, `android_id_count`, `user_is_monkey` and `firebase_test_lab`. They mark reports from automated or identity-changing devices so triage can filter them. No report is dropped (#1582).
- Upgrade Conscrypt to 2.10.0 for TLS on Android 8 and 9, and WorkManager to 2.12.0 for background scheduling fixes (#1571).
- Upgrade jsoup to 1.23.2 to fix two security advisories, GHSA-65r4-943x-97jj and GHSA-pmhh-3w7g-xqp8 (#1558).
- Upgrade Gradle to 9.7.1 and the Android Gradle plugin to 9.3.3. AGP 9.3.3 supports compile SDK 37.1 and fixes R8 bugs in minified builds (#1625).
- Upgrade the Firebase BoM to 35.3.0, which brings Crashlytics 21.1.1, with the Crashlytics Gradle plugin 3.0.8 and google-services 4.6.0. Crashlytics 21.1.1 fixes crash reporting that bad server settings could turn off silently (#1626).
- Upgrade mediarouter to 1.9.0 and Cast to 23.0.0. mediarouter 1.9.0 fixes wrong Cast route selection and crashes from other apps' route providers (#1627).


## [0.18.1.504] - 2026-11-18

### Added
- Anime details show related titles when the extension provides them (#1472).
- Linked manga sources stay linked in backups, including unread editions outside the library (#1535).

### Improved
- Find another source from manga details or the source error message. The search starts with the manga title (#1535).
- Tablet sheets fade out before closing. Reader page numbers and selection toolbars fade between states. Filtered chapters, episodes, and download queue rows slide into place. Queue progress bars move smoothly, and dragging a source header moves the whole group (#1466).
- Extended action buttons collapse and expand on a spring, as in mihon. The icon now stops when the button stops (#1468).

### Fixed
- Local manga and anime covers load when the folder or file name contains spaces (#1532).
- Full anime and manga library updates show "Updating library". The "List size" slider changes list rows without changing grid columns (#1520).
- The reader loads each chapter once, even when a preload and the "next chapter" button ask for it at the same time. A preload of one adjacent chapter no longer stops the load of the other. When you turn translated pages on or off while the next chapter loads, that chapter now loads again in the new language. Before, it stopped and showed nothing until you reached it. A change of the target language now reloads the open chapter. Before, the open chapter showed no pages (#1527).
- Anime details show a blurred copy of the poster behind the header when the extension gives no background image or the background fails to load. Before, the header was plain for every extension that gives no background image (#1508).
- On the anime screen, the fast scroller thumb now moves the episode list evenly, reaches the first and last episode, and stays below the title bar. Before, the list jumped by whole episodes, the last part of the track did nothing, and each new grab started lower (#1483).
- Accept a manual recovery search as soon as the screen reports that the previous search is finished (#1506).
- When you read near the end of a chapter, the reader no longer restarts the load of the next chapter on each page turn. Before, the chapter transition page could show a load error for the next chapter after a cancelled load (#1496).
- If you invalidate the download index while the app loads it at startup, the app now rescans the downloads folder. Before, it kept the old index for up to one hour, so download badges could be wrong (#1493).
- Jellyfin tracker requests can safely share cached API keys during concurrent updates (#1492).
- Keep Recover titles actions above the system navigation bar, wrap review buttons, and place the review list and details on opposite sides of a separating vertical hinge (#1489).
- An extension install or update no longer shows a false "Failed to load extension ...: package is not found" message. The manga side reported every anime extension as not found, and the anime side reported every manga extension (#1487).
- When an extension update installs, the extension list no longer draws the Installed header on top of the extension. The rows now move to their new place in one step (#1488).
- Category confirmation messages preserve backslashes before quotes in names (#1479).
- When you add a manga or anime tracker, it receives your progress through numbered chapters or episodes even if an unnumbered item is incomplete (#1481).
- The player now passes the saved episode memo to anime extensions. Before, it passed an empty memo (#1480).
- With system animations off, the reader turns pages, jumps from the slider, zooms wide pages, pans, and scrolls webtoons in one step. Before, page turns and jumps still slid, and the wide-page zoom and the key pan still moved (#1465).
- Crash logs show the mpv, libplacebo, and FFmpeg build versions of the bundled player library. Before, they showed older hardcoded versions (#1474).
- With "Reduce player animation" on, the video chapter label, the side panels, and the quality sheet only fade. Before, they still slid. The player lock button now fades on the same timing as the controls (#1468).

### Changed
- The Resume button shows a short episode code or chapter number when available (#1486).
- Anime extensions now support library versions 14, 16, and 17. Extensions on versions 12, 13, or 15 need an update (#1472).

### Removed
- Remove duplicate library merging and scanning. Adding a title still warns you when the library has a title with the same name (#1519).
- The Suwayomi tracker. Updating the app deletes its tracking links, and old backups restore without them (#1473).
- Firebase Analytics. The app no longer sends translation run counts, and no longer enables advertising ID collection. Crash reports through Crashlytics stay on (#1537).

### CI
- Treat Kotlin compiler warnings as errors in `domain`, `data`, and `core:common` (#1498).
- Fail the pull request build on new Android lint errors (#1497).
- Print full unit test failure messages and stack traces in CI (#1506).
- Fail pull request checks when production Kotlin sources add a `catch` of `Throwable` or `Exception` that does not rethrow `CancellationException` (#1496).

### Other
- Remove obsolete Kotlin call sites and warning suppressions, and document the APIs still needed for compatibility (#1524).
- Remove unused internal classes and Compose helpers (#1490).


## [0.18.1.472] - 2026-11-11

### Added
- Anime extension repositories accept `repo.json` and `index.pb` links, as manga repositories already do (#1410).
- A guided recovery flow moves library titles from a source that stopped working to a different source. Open it from a source error, the migration list, a failed library update, or a failed refresh of a library title. It searches the sources you pick, shows each match for review, and then moves chapters or episodes, read state, history, trackers, categories, and custom covers. Each title reports its own result. A cancel or an app restart does not damage a title that is not finished. Anime with seasons are not supported in the batch flow; the screen tells you to migrate them one at a time (#1413).

### Improved
- The heart button on a manga or anime screen confirms a library change. The icon bounces once and the phone gives a short vibration after the add or remove succeeds. With animations off, the icon changes at once. TalkBack reads the new label. If the change fails, a message offers Retry. A second tap while a change runs does nothing (#1456).
- Manga and anime covers animate between the library and title details. Back uses a fade when the original tile is out of view (#1449).
- Chapter and episode lists show the percentage inside the download ring, distinct queued and paused icons, and a filled checkmark after completion (#1455).
- The download queue explains whether a transfer can resume, needs repair, or must start over. Retry a failed download from its own row (#1442).
- Opening a title from its detail page, with Start or a chapter, expands the cover into the reader. When the cover is off screen, the reader slides in as before. Resume opens the reader with a short fade. With animations off, the fade does not play. The Resume cue no longer draws a highlight stroke (#1447).
- The Resume button on a manga or anime screen names the chapter or episode it opens, with a short highlight stroke when the value is new. An episode name with a code such as S04-E24 shows only the code. In the list, that row shows its saved page or time in the accent color. When the reader opens, its menu stays up until the saved page shows, then withdraws unless you touch it. A library unread badge briefly tints when its count goes down after you read, and grows when new chapters raise it (#1446).
- The player tries the server you last chose when you reopen the same episode. If that server is unavailable, playback can still use another server (#1438).
- In landscape on a phone, the recovery Review step shows its actions in one row. Before, the three stacked buttons took about 43% of the screen height (#1434).

### Fixed
- Multi-thread anime downloads complete in a storage folder that you picked outside the standard Android folders. Before, every chunk write failed and the episode went to Error. The app now keeps the partial chunks in its cache and writes the finished file to your folder. An interrupted download still resumes from its saved chunks. A multi-thread download therefore needs free space on internal storage, also when the folder is on an SD card (#1458).
- In library selection mode, TalkBack reads each title as selected or not selected, and announces the change while selection mode stays on (#1454).
- Anime extensions that set `memo` on hosters and videos, such as MovieBox, can list servers. Before, the player reported them as incompatible.
- Extension update checks read package metadata without creating sources again at startup. This also keeps the CloudStream crash guard tied to active plugins (#1425).
- Extension trust dialogs no longer crash when Trust and Uninstall taps overlap. The dialog accepts only the first action. See #1428.
- The player tries another available video after a startup failure, including after rapid selections. It waits for hosters that still load and keeps unopened hosters available for manual selection. Playback recovery keeps the pause state and position (#1417).
- CloudStream links that set no User-Agent now send the app's default one, as CloudStream does. Links a CloudStream plugin found before an error are kept instead of dropped (#1417).
- The app updater offers only app releases. Before, a newer CloudStream runtime or plugin release showed as an app update, and the download picked its `SHA256SUMS.txt` file and always failed (#1409).
- The automatic Cloudflare check now waits for the challenge to finish. Before, it stopped at the first page load and failed. It also stops at once on a challenge that needs a tap, solves challenges of non-GET requests on the site root, and lets concurrent requests to one site share one check. A WebView crash during the check no longer closes the app (#1411).
- The player no longer crashes when you return to it while mpv has the video height but not the video aspect. The picture-in-picture window then opens without a fixed aspect ratio (#1421).
- A CloudStream plugin that needs a library the runtime does not have, such as MOOSAHub, no longer closes the app. The plugin drops out of the source list and the other plugins load. A plugin whose activity callback throws is detached, and a plugin that crashes the app is turned off until it or the app changes (#1422).
- A fast double tap on a settings entry no longer closes the app. Settings now opens once, and one back press closes it. Before, the second tap opened a second settings screen, and the two screens registered the same saved-state key (#1427).

### Changed

### Removed

### CI
- After a CloudStream runtime or plugin release is published, a workflow sets the newest app release as the latest release again, so older installed builds see the app update (#1409).
- Remove the unused macrobenchmark module, the `benchmark` build type, and the baseline-profile dry-run jobs. The committed `baseline-prof.txt` still ships in the APK. Also remove four unused verify scripts, the autoloop installer, and the TLA+ specs (#1407).

### Other


## [0.18.1.448] - 2026-10-14

### Added
- Add an optional CloudStream runtime APK for anime plugins from CloudStream repositories (#1405).

### Improved
- Entry download progress updates individual rows without rebuilding the chapter or episode list. Browse rows release database subscriptions when they leave the screen, and data settings reads chapter cache size in the background (#1363).
- Backup and restore read reading history with two database queries for each entry, instead of one or two queries for each history row. Restore reads the category list once, instead of once for each entry. The library update summary now has its own preferences file, so a long list of skipped titles no longer makes every settings change rewrite it. Auto-populated filler marks match titles against the catalog in one lookup, and wait 10 minutes after a failed catalog download before they try again (#1361).
- The anime library reads the episode table once per refresh instead of four times, and only for library entries. "Apply to all" for item display settings now saves all entries in one write. Browse no longer writes every source to the database each time the source list opens. Chapter and episode refresh compares lists in linear time (#1365).
- Local source browse lists each folder once and reads its modified time once. Before, the Latest sort read the time again for each comparison, and each local anime folder was listed three times. Pages of solid 7z, RAR, and compressed tar chapters now decode once into a cache that the reader deletes when it closes the chapter. Before, each page decoded every page in front of it again (#1366).
- The storage screen builds and sorts its list once, instead of once for each library entry (#1355).
- The storage screen reads entry sizes from the download index, which keeps them across app restarts. Before, it read the size of every downloaded file again each time it opened or a download finished. The app reads a size from disk again after it adds or removes a chapter or episode, or writes or deletes a translation. Files changed outside the app show after the next index scan, as chapter counts already do. Partial downloads no longer count toward the size (#1381).
- The updates widgets decode covers again only when the visible covers change. Before, every chapter or episode change during a library update decoded all visible covers from disk again (#1368).
- The library filters and sorts once for each download change, instead of three times, and the tracker filter no longer copies the track map for each entry. Library pages no longer add a display-mode or column listener on each redraw. The updates list converts fetch dates once when it loads, instead of on every download progress tick. The stats screen loads tracks and anime watch time in one query each, instead of one query for each library entry (#1362).
- An external player launch reads the one episode it plays, instead of every episode of the anime. The reader checks chapter downloads only when the downloaded filter is on. Library selection and the excluded categories of the library update use set lookups instead of list scans. The database drops duplicate and unused indexes, so a history write updates one index instead of two (#1371).

### Fixed
- A paused, cancelled, or removed anime download with multi-thread downloads on now stops its network reads at once. Before, each active chunk downloaded to the end of its range after the cancel, which can be hundreds of MB for each episode (#1391).
- Multi-thread anime chunks on a slow connection now finish. Before, a chunk failed after 60 seconds, or after 2 minutes by the network call limit, even while data still arrived. A chunk with no data for 30 seconds still fails, and it now reports a timeout instead of a network error (#1391).
- A retried multi-thread anime chunk, or a download paused and resumed in the same app session, now continues each chunk from the data already saved. Before, each unfinished chunk downloaded again from its start, which could discard up to 100 MB for each chunk. After an app restart, a download continues only if the source gives the same video link (#1391).
- An extension that is installed, updated, or removed during the startup extension scan now shows the correct state in the extension list. Before, the scan could erase the change until the next restart (#1388).
- The reSmush.it data saver now uses HTTPS and preserves the original page URL when the service fails or returns an invalid result (#1368).
- Next-episode times from Simkl now skip episodes that already aired. Shows without a MyAnimeList ID no longer show a past airing time (#1368).
- Download queue headers now collapse and expand immediately while the queue is idle (#1363).
- A finished download no longer waits for a running download index scan. A chapter or episode added or deleted during the scan stays correct in the index. A resumed anime download that lost its chunk files downloads them again instead of failing on every retry. Removing an anime episode from the download queue, or clearing the queue, now deletes its partial download files and saved resume state. The download queue picks the next downloads in O(n log n) time instead of scanning the queue for each comparison (#1360).
- Extensions installed while the extension list refreshes no longer disappear from the installed list. A repo that fails to load no longer marks its extensions as obsolete, and an obsolete mark clears when a repo lists the extension again. Startup parses each private extension APK once, and source icons load from a cache instead of on every redraw (#1359).
- A chapter or episode refresh now removes, adds, and updates items in one database transaction. Before, a failed insert or a killed app between the steps could delete chapters with their read state, bookmarks, and history (#1365).
- Queued tracker updates that the tracker already reached are now removed, so the update job no longer retries them until it fails (#1365).
- Reader mode and orientation changes now keep the current page in incognito. Stale split-page callbacks no longer insert a misplaced page or crash. Downloaded chapters resolve translated files once per load (#1358).
- Merging duplicate entries now keeps bookmarks and reading or watch history on shared chapters and episodes, and no longer shows the entry twice in a shared category. Duplicate detection now finds similar titles and every entry on the same tracker ID, and the library scan runs in one pass. Migration shows an error when it fails, and it removes the old entry and its downloads only after the new entry is in the library (#1364).
- The player now sends tracker updates and deletes seen downloads once per episode. Before, it repeated them every second after the seen point. It also saves progress every 10 seconds and on pause instead of every second, and checks downloads for download-ahead off the main thread (#1356).
- External players now save returned progress after the app pauses, update trackers on first completion, and find downloads to remove by episode ID (#1357).
- AniSkip preserves embedded and extension chapters and respects the setting to disable it when chapters exist (#1357).
- Player startup closes script, option, and shader streams and skips rewriting unchanged user files (#1357).
- Cast queues now keep protected stream URLs available until their items leave the queue (#1350).
- Local anime episodes with upper-case extensions, such as `Episode 01.MKV`, now show in the episode list. A malformed `episodes.json` or `details.json` no longer hides the episodes or stops the details refresh, and local metadata files now close after they are read (#1366).
- Local anime refreshes reuse saved episode thumbnails and remove temporary image files after extraction (#1354).
- Global search retains every anime and manga source result when sources finish at the same time (#1353).
- Restore anime without backup IDs as separate entries and remap season links to the restored parent.
- The reader now checks each page of a downloaded or local chapter for its own size. Before, it used the first page's result for all pages, so tall webtoon strips could load the wrong way (#1349).
- Tracker sync no longer unlinks an entry when a refresh fails. It reports the failure instead (#1352).
- Startup now warms network and download dependencies on a background thread to avoid main-thread storage queries (#1346).

### Changed

### Removed

### CI
- Build and test the CloudStream runtime modules in pull requests. Owner tags create draft runtime releases (#1405).

### Other


## [0.18.1.418] - 2026-10-09

### Added

- Manual library updates and downloads can now show progress as Android 16 Live Updates, with the existing Cancel and Pause actions. Dismissed progress stays hidden for the current run (#1285).
- Source error screens now offer Help and Migrate. A failed reader page adds both buttons for a library manga. A failed browse source adds Migrate when the source has library entries. Help opens the Cloudflare section of the troubleshooting page for a Cloudflare block. A failed source row in global search and migration search now has Retry and, for an HTTP source, Open in WebView (#1281).
- Library updates now show their active title and progress in the anime and manga libraries, with an action to cancel the update (#1282).
- Finished library updates now leave a summary in the anime and manga libraries. It shows updated, skipped, and failed entries until dismissed (#1283).
- The anime and manga entry screens now show "Chapter list may be outdated" or "Episode list may be outdated" with a Refresh button when a library entry is past its expected update. Entries that the library update skips show no hint (#1284).
- A manual library update now shows a low-priority notification when smart update skips titles. The notification opens a list of each skipped title with its reason and source (#1248).

### Improved

### Fixed
- The onboarding storage step now shows the selected folder right after you pick it. Before, it kept showing "No storage location set" even though the app had saved the folder.
- A pull-to-refresh on an anime or manga entry now finishes after you leave the screen. The new chapters, episodes, and seasons are saved, new items are queued for download when the download settings apply, and the anime airing time is updated. If you come back while the refresh runs, the entry shows the refresh indicator until it ends, and you cannot start another refresh until then (#1280).
- Multi-thread anime downloads no longer fail at the merge step. The downloader now records the bytes written for each chunk, and the merger writes the episode file through the storage folder instead of a raw file path (#1265).
- A finished download queue no longer logs a download job failure, adds to the job crash count, or schedules a retry. The download job now lets the cancellation from the downloader pass through (#1265).
- Multi-thread anime downloads now report a range error or a full disk to the downloader. The downloader falls back to FFmpeg on a range error and pauses on a full disk (#1268).
- The "Refresh library covers" action in Advanced settings now refreshes manga metadata as well as anime metadata. The anime and manga metadata jobs now use separate WorkManager names, so one job no longer blocks the other (#1269).
- Backup restore now creates categories before it restores library entries and app settings. A restore into an empty library no longer drops category memberships (#1266).
- Backup restore now keeps anime and manga category settings apart. Default categories and category filters no longer point to a category in the other library when the two use the same category ID (#1267).
- Background jobs no longer fail silently when Android starts the app to run them. WorkManager now starts after the app sets up its dependencies, and a job that still fails to start is reported to Crashlytics (#1271).
- Opening a manga that already has details and chapters no longer calls the source. Some extensions showed a "nothing to fetch" error when they received a request for nothing (#1270).
- Preserve the extension ProtoBuf binding after the Metro migration so MANGA Plus can decode its live catalog (#1257).
- Light-novel restore failures now appear in the backup completion result.
- Manga extensions built on extension-lib 1.6 no longer fail when they call `runBlockingK`, `Job.cancel`, `Source.supportsLatest`, or `HttpException.code`. The app now updates kotlinx-coroutines to 1.11.0 (#1252).
- Manga extensions built on extension-lib 1.6 no longer fail when they save extra data on a manga or chapter. The app now stores that data in the library and in backups (#1253).

### Changed

- Moved screen state holders to AndroidX ViewModel and upgraded Voyager to 2.2.21-1.10.3 (R1077).

### Removed

### CI

- Update the release ABI baseline for the Metro source-manager constructors and their generated classes (#1257).
- `scripts/check_extension_links.py` lists the host members that extension APKs call and a release APK does not define. The release ABI check now requires the five members from R1078.
- Main CI runs format, unit tests, the baseline profile check and the release build as parallel jobs. A tag release publishes only after all four pass. PR jobs read the Gradle cache that main writes and no longer save their own. `WebtoonAutoScrollControllerTest` no longer leaves its scroll loop running, which cut 60 s of `runTest` timeout from every unit test run (#1343).

### Other
- Upgrade AGP to 9.2.1 and Gradle to 9.4.1 for SDK 37 support. Use AGP's bundled R8 9.2.14 (#1342).
- Upgrade Kotlin to 2.4.20 and build release APKs with R8 9.1.56, which reads Kotlin 2.4 metadata (#1339).
- Use MetroX injection for the remaining app ViewModels, including reader and player construction (#1300).
- Use MetroX injection for the manga and anime statistics ViewModels (#1297).
- Use MetroX injection for the manga and anime migration source-list ViewModels (#1296).
- Build with JDK 21 instead of JDK 17. App bytecode still targets Java 17 (#1293).
- Upgrade Metro to 1.4.5 and use MetroX injection for the manga and anime source-filter and migration-list ViewModels (#1286).
- Move the host dependency graph to Metro and keep the extension Injekt registry read-only (#1257).
- Document and test the host Injekt bindings that extension APIs use before the Metro migration (#1256).


## [0.18.1.388] - 2026-09-29

### Added

- Anime library updates can populate filler marks from AnimeFillerList when enabled.

### Improved

### Fixed

- Extension linkage failures during shared HTTP requests no longer stop the app.
- Extension installation failures now remain visible so users can retry or dismiss them.
- Settings no longer crash when the settings layout changes from one pane to two panes.
- Player settings no longer crash when the settings layout changes from one pane to two panes.
- Settings no longer crash when an installed external player or downloader has no application metadata.
- Player settings no longer crash when Android saves the screen state.

### Changed

### Removed

### CI
- Branding guardrail now handles binary documentation fixtures.

### Other


## [0.18.1.379] - 2026-09-11

### Added

- Added privacy-safe aggregate translation run telemetry for coverage, retries, duration, and failure classes.
- Casting now warns before playback when the episode's subtitles cannot be shown on the receiver.
- Casting now continues to the next unseen episode instead of stopping at the end of one, and marks episodes seen with their real watched progress.
### Improved

- Cast now proxies header-dependent progressive streams through a temporary local HTTP endpoint.
- Cast now serves downloaded MP4, WebM, and MPEG-TS episodes through a temporary local HTTP endpoint with seeking support.
- Cast now offers a temporary MP4 conversion for downloaded containers that Chromecast cannot play directly.

### Fixed
- Reader EPUB loading now skips image references to files that the archive does not contain.
- Manga downloads now ignore unnamed filesystem entries when they resume a page.
- Screenshot actions now show an inline retry error when MPV cannot create the screenshot.
- Tracker sync now reports malformed AniList, Jellyfin, Kavita, and Simkl responses instead of crashing or unlinking entries.
- Tracker sync now reports expired Bangumi, Kitsu, and Shikimori logins without a refresh token instead of crashing.
- Jellyfin tracking now reports an item URL without its required fragment instead of crashing.
- Malformed extension metadata no longer crashes extension loading.
- The outgoing page no longer appears mirrored during a left-to-right page curl.
- Rapid taps during a page curl now queue and play as sequential curls instead of falling back to slide transitions.
- Chapter translation now records each page outcome. Valid no-text pages remain resolved, while unreadable pages, invalid provider output, and storage failures report incomplete coverage and resume safely.
- Left-curl page shadows now fade away from the crease instead of darkening at the outer edge.
- An anime download directory that cannot be created now fails the one episode instead of stopping the whole download queue.
- Anime downloads to a storage location without a local file path no longer crash the external-downloader hand-off.
- A source or anime folder deleted while the download cache scans it no longer leaves the download index stuck.

### Changed
- Translation model picker is now a full-screen settings page with radio selection, wrapped model names, and details on demand (#1150).
- Playback speed now applies to the Cast receiver during a cast session (#1175)

### Removed

### CI
- Stabilize the translation model picker refresh test by holding the refresh loader until the loading state is observed.
- Fail pull request checks when production Kotlin sources add a new non-null assertion.

### Other


## [0.18.1.349] - 2026-08-27

### Added
- Translation settings now store an encrypted BYOK API key and a model for each provider. The settings also link to provider account controls.
- OpenRouter translation now shows the live image-capable model catalog, including paid models, pricing, modalities, and output limits. It caches the list for 24 hours and keeps cached entries when refresh fails.
- Claude, OpenAI, and Google Gemini translation now offer a model picker like the OpenRouter one. The app no longer falls back to a built-in default model, so each provider needs one selected model before use.
- The left-to-right and right-to-left reading modes now play a page curl animation when the page transition style is set to Curl. The reader falls back to the slide animation at chapter boundaries, on zoomed pages, and during rapid page turns.
- Reader settings now offer a page transition style picker with None, Slide, and Page curl. The picker replaces the "Animate page transitions" switch.
- Chapter translation now shows a progress notification while the app is in the background. A finished job posts a completion notice, and a failed job posts the failure message.
- The reader now shows a progress ring around the translate button while the open chapter is translating. The ring updates as pages finish and disappears when the job completes or fails.
- The manga screen now shows a translation summary card while chapters translate. The card shows the counts of translating, done, and failed jobs. Expand it to show each chapter's progress.

### Improved
- The page curl roll now takes 500 ms instead of 300 ms, so the turn reads more clearly.
- The page curl now rolls the page around a cylinder instead of sliding and lifting it. The roll keeps the flat part of the page still until the fold line reaches it.
- The page curl now shows the softened back of the folding page.
- The page curl now shades the curved fold with per-vertex lighting and casts the fold shadow onto the incoming page instead of the outgoing page.
- The chapter list translation indicator now shows the current page count and the total page count while a chapter translates.
- The chapter translation indicator now tells a screen reader which page is being retried, instead of reading the same text as steady progress.

### Fixed
- Page curl now stays inside the displayed image when the reader adds letterboxing or insets.
- Page curl now falls back to the slide animation when the live system
  animator scale disables animations, even when the stored setting reports
  animations enabled.
- The chapter translation progress ring no longer jumps backwards when a page retries after a transient failure. The ring keeps counting finished pages and turns amber while the retry runs.
- Manga chapter download failures now always show the real cause. A source error hidden as a cancellation no longer fails silently, and a page that exhausts its retries reports the actual exception instead of "Network retries exhausted". Permission-denied file errors now fail at once instead of retrying.
- Anime episode download failures now always show the real cause. A source error hidden as a cancellation no longer fails silently, and an episode that exhausts its retries reports the actual exception instead of "Network retries exhausted". Permission-denied file errors now fail at once instead of retrying.
- Broken or unreachable manga and anime deep links now show the failure instead of stopping the app.
- The player now shows the standard playback error when no hoster provides a video.
- Fixed a startup freeze caused by registering extension install receivers on the main thread.
- Fixed the reader translate toggle doing nothing until the chapter was reopened.
- The previous and the next chapter now show translated pages immediately after a translate toggle. Before, they kept the pages of the earlier setting until the chapter was reopened.
- Fixed a potential startup freeze (ANR) when many anime extensions are installed.
- Fixed a potential startup freeze (ANR) when many manga extensions are installed.
- Failed chapters now show an explicit "Failed" label in the translation summary card instead of a bare chapter name.
- Manga extensions built for a newer app version failed every details fetch with a compatibility error. The extensions can read the manga `memo` field again.
- Rapid taps during a page curl no longer lose page turns. Each tap inside a running curl now turns one page, and the curl yields to the new turn.
- A tap on a reader button or an error action no longer re-enables the reader chrome while a page curl is still running.
- Animated pages (for example GIFs) now animate with the page curl in left-to-right and right-to-left reading modes. They decoded as hardware bitmaps, which the curl could not capture, so those turns fell back to a plain page change.
- Chapter translation no longer fails with "No pages found" when chapters are downloaded as CBZ archives, which is the default.
- Translated pages are now stored next to chapters that are downloaded as CBZ archives, and the reader shows them when translated pages are on.
- A translation no longer fails the whole chapter when one page hits a transient API error. The manager retries rate limits and server errors with backoff, and a retry skips pages that were already written.
- When a translated manga page retries after a temporary API failure, the chapter list ring turns a different colour and spins until the page succeeds or fails for good. The page count stays visible.
- The chapter list translation ring showed an endless spin instead of filling up as pages completed. It tracks progress again.
- Renaming a downloaded manga chapter now moves its translated pages too. Before, the translation folder kept the old chapter name, so the translated output became unreachable and survived deleting the chapter.

### Changed
- The target language setting in Translation now uses a picker with readable language names instead of a free-text field. A language change now clears stale translation progress and results for chapters, and the reader reloads translated pages in the new language.
- Translation requests now name the target language in full, so a model is asked for "Brazilian Portuguese" instead of "pt-BR".

### Removed

### CI
- The release extension ABI gate now names `SManga.getMemo` in its curated
  required-methods list, so removing the member fails the gate with a named reason.
- Screen-model unit tests now drive completion with virtual time instead of
  wall-clock timeouts, so they no longer fail intermittently when CI runners
  are loaded.
- `docs/coroutine-test-dispatchers.md` now defines the canonical
  dispatcher-injection pattern for screen models and their coroutine tests.
  The document records constructor injection of dispatchers, virtual-time
  test scheduling, and a runnable example with an escape detector.

### Other
- The `source-api` module now hosts its own JVM unit tests. The extension ABI
  test for `SManga.getMemo` moved there from the app module, and the PR unit
  test job runs the new task.
- The MangaDownloader image URL failure test now waits on a deterministic completion gate instead of coroutine scheduling order.


## [0.18.1.267] - 2026-08-19

### Added
- The reader keeps page content and controls clear of an occluding vertical hinge in book posture. The reader restores the normal layout when the device leaves book posture.
- The reader keeps content in the upper region during tabletop posture. The reader restores the normal layout when the device leaves tabletop posture.
- The reader places transient controls in the lower region during tabletop posture and keeps every interactive control clear of the occluding hinge. The reader restores normal control placement when the device leaves tabletop posture.
- Library search comparison parsing now uses only documented aliases. The help explains that malformed comparison values never match and that negating one matches every entry.
- Library search now supports the comparison fields `id`, `added`, `fetchinterval` (or `fi`), `nextupdate` (or `nu`), `unread`, `read`, and `total` with the operators `>=`, `<=`, `>`, `<`, and `=`; dates use the `yyyy-MM-dd` format. The `language:` (or `lang:`) field filters by source language, and the `notes:` (or `note:`) field is not supported. For anime, `unread` means unseen, `read` means seen, and `total` means total episodes.
- Library search now supports the operators `&&` (AND), `||` (OR), and `-` (NOT), grouped expressions with parentheses, and double-quoted values. Field filters search by `title`, `author`, `artist`, `description` (or `desc`), `genre` (or `tag`), and `source` (or `src`); the `source:local` value matches local entries. Queries without these markers keep the old behavior, including comma lists, a leading minus, and the `id:` prefix. The new Search help item in the library menu explains the syntax.
- The Manga and Anime Updates screens now filter their lists by category. Updates in excluded categories stay hidden even when those categories are also included.
- The Manga and Anime Upcoming screens now filter their calendar entries by category. Entries in excluded categories stay hidden even when those categories are also included.
- The manga Browse screen now reads the new Keiyoushi extension store format. Keiyoushi manga extensions were hidden because the app read the legacy `index.min.json`, which the repo replaced with a placeholder. The app now follows the `index_v2` pointer in `repo.json` and decodes the gzipped protobuf catalogue, while legacy repositories that still serve `index.min.json` keep working.
- The manga source API now implements the TachiyomiX 1.6 source contract. This work is the foundation for loading lib-1.6 manga extensions; the extension loader support that makes them installable ships separately.
- The manga extension loader now reads the declared TachiyomiX extension metadata. The lib version comes from `tachiyomix.extensionLib` instead of the version-name convention, and an extension counts as NSFW when either `tachiyomix.contentWarning` or the legacy `tachiyomi.extension.nsfw` key marks it. Extensions that do not declare the new keys keep loading through the version-name fallback.
- The manga loader and store listing now accept TachiyomiX extension lib 1.4 and 1.6, which restores 213 previously hidden Keiyoushi manga extensions. Lib 1.5 is rejected because no extension targets it.

### Improved
- The reader and player rotation controls now disable on Android 16 large screens, because the system ignores orientation requests there. The app shows a short explanation, and the stored orientation preference remains available for use on smaller screens.
- Home navigation now uses a bottom bar at Compact width, a navigation rail at Medium width, and a permanent drawer at Expanded width.
- Settings and player settings now use one-pane navigation at Compact and Medium widths and two-pane navigation at Expanded width, while retaining the selected destination when the window changes size.

### Fixed
- Backup restore now prunes deleted-category IDs from Updates and Upcoming category filter preferences.
- Manga extensions that declare TachiyomiX lib 1.6 can now browse and read. The extensions installed and registered their sources, but every network call failed. The app no longer adds the gzip and Brotli network interceptors, which the TachiyomiX 1.6 library refuses, so OkHttp handles gzip transparently. The app also supplies `okhttp-zstd`, which the library links against, and keeps the `com.squareup.zstd` classes that the release build previously removed. Lib 1.4 extensions are unaffected.
- Library search fetch interval comparisons now handle the minimum integer interval, and the help text explains absolute interval semantics.
- The app no longer crashes when it extracts the dominant color from a cover that was decoded as a hardware bitmap. The extraction now always reads from a software bitmap.
- Chapter and episode downloads now complete instead of stopping at 100% with a `Download stalled` message. The progress and stall monitors held the download open after the last page or video, which also kept the item in the queue, blocked the next download from the same source, and hid the `translate` action on the chapter list.
- Cancellation (pause, stop, queue change) during a chapter download now stops the download instead of marking the affected page as a download error.
- The app no longer crashes when it opens a Browse source screen. The default library display mode could initialize to null through a class initialization order problem, and the Browse toolbar rejected the null value.
- The player video surface now resizes correctly after the player returns from the background during a window-size change, for example when you exit split-screen. The video previously stayed pinned to the old pane size, which left a black area and made the player unresponsive.

### Changed

### Removed

### CI
- The pull request build now runs the full gate script test suite, so a change
  to a gate script or its tests fails the check instead of shipping unverified.

### Other


## [0.18.1.235] - 2026-08-14

### Added
- The launcher icon now supports themed icons on Android 13 and later, so it takes the colors of your wallpaper theme when themed icons are enabled.

### Improved

### Fixed
- Duplicate-library checks no longer crash on Android when you add manga or anime entries with normalized titles.
- The player "Reverse landscape" orientation setting now rotates to reverse landscape. It rotated to reverse portrait before, which is the wrong axis, and made the setting identical to "Reverse portrait".
- A defective extension no longer crashes the app when you open its Browse screen or run a global search. The app now shows a message that tells you to update or reinstall the extension, and browsing continues without its filters.
- The player can load its media libraries again on a 64-bit ARM device. The app packaged a version of FFmpeg that the player library cannot use.
- The player no longer crashes when you start an episode. The app spoke to the media engine before the engine had started.
- The audio channel setting now applies to playback. The app sent it to the media engine before the engine had started, and the setting was lost.
- A source that reports no language now shows its name instead of a long number, and the app finds the downloads that belong to it. The app treated a missing language as an unknown source.
- A backup restore no longer drops library entries when two entries contain the same chapter or episode URL. The app now reads the history of each entry inside that entry. Before, the restore failed and lost the entry.
- A defective extension no longer crashes the app when it loads a source list, plays an episode, or opens its settings. The app now reports the fault and continues. Update or reinstall the extension to use it again.
- A backup restore now refreshes the manga and anime download caches, so download indicators show the restored library state instead of stale data from before the restore.
- Extension linkage faults now pass through one manga or anime source gateway, so each report identifies the source at the host boundary.

### Changed

### Removed

### CI
- CI now compares the whole extension-facing ABI of the release build against a recorded baseline, so a minifier change that would break installed extensions fails the build instead of reaching users. The check covered 91 hand-listed methods before; it now covers 1254.
- CI now rejects direct extension source calls outside the manga and anime source gateways.

### Other


## [0.18.1.222] - 2026-08-12

### Added

### Improved
- WebView requests now spoof the `Sec-CH-UA` client hints to match the advertised user agent, so sites no longer see the real WebView brand and version contradicting it.
- Installed light novel plugins that fail signature or API compatibility checks now show package, version, trust, compatibility, and host/plugin API diagnostics with recovery guidance.
- Shikimori tracker search now uses GraphQL-backed media data and safer nullable chapter/episode mapping while preserving REST compatibility for list sync.
- Shikimori find-library operations (manga and anime) now use the GraphQL `userRates` query with correct enum types and a 50-entry limit; add/update/delete remain on REST v2 since Shikimori's GraphQL API has no mutation support yet.
- Settings main screen lazy list now uses stable, null-safe composite keys instead of `hashCode()`, eliminating spurious recompositions on rotation and theme changes
- Fork-owned custom back interceptors now use predictive-back gesture handling where Rayniyomi owns the commit/cancel behavior.
- Upcoming and History Compose lists now use stable item/header keys, reducing avoidable row churn during list updates, and update-install candidate checks now refresh off the composition thread while preserving the current CTA state
- Baseline profile generation now includes deterministic coverage attempts for discover, light-novel, browse, and enrichment-adjacent flows with retry/timeout diagnostics to keep startup profile maintenance aligned with newer app paths
- Reader SSIV long-strip loads now reuse cached per-source image analysis (tall-image + hardware-bitmap compatibility) across pager and webtoon holders, reducing repeated header parsing on warm page reopens
- Discover and entry-enrichment Compose screen state now uses explicit stability annotations, and discover feed items are stored as immutable collections at the UI-state boundary to reduce avoidable recompositions.

### Fixed
- Release APKs now keep the manga and anime extension source API ABI, so installed extensions can load after installation.
- Extension source factory failures are recoverable again and no longer persistently revoke trust or block the same extension package identity.
- WebView `X-Requested-With` spoofing now matches the newer Chromium `ApkInfo` caller as well as `BuildInfo`, so the real package name is no longer sent to sites on recent WebView versions, and the spoofed value no longer leaks to unrelated callers on other threads.
- Player episode switches now use the existing player error UI when initialization cannot resolve a source instead of crashing during hoster loading.
- Reader config reinitialization now cancels stale preference collectors before replacing the active manager.
- Player startup errors now use the local player failure path instead of replacing process-wide crash handling while the player screen is open.
- Reader and player gesture UI now use lifecycle-aware flow collection so inactive screens stop collecting targeted state updates.
- Translation provider API keys now migrate from plaintext preferences into encrypted secure preferences while preserving existing empty-key behavior.
- Tracker OAuth callbacks now require a matching one-time state token before accepting provider login results.
- Library display mode persistence now uses stable keys with a safe fallback for stale values, keeping display mode global while avoiding library render crashes.
- Exported search intents now ignore malformed search type extras instead of crashing, and anime custom search no longer routes through the manga deep-link activity.
- Episode options now shows a stable error state instead of crashing when episode, anime, source, hoster, or video state is unavailable.
- Player quality selection now ignores stale hoster/video taps instead of crashing when hoster state changes asynchronously.
- Manual backup creation now stages and validates new backup data before replacing the selected file, preserving existing backups when generation, validation, or final writes fail.
- Missing-extension sources now preserve readable stub source names from runtime and backup metadata (fallback to raw source ID only when metadata is unavailable), for both manga and anime source flows.
- Reader initialization now guards chapter loading with a descriptive `checkNotNull` for `ChapterLoader`, replacing an unsafe null assertion crash path in `ReaderViewModel`.
- Manga category deletion now clears deleted categories from both library update include and exclude preferences.

### Changed
- Default user agent is now a current Chrome-on-Android string instead of a stale desktop Firefox one, so it matches the WebView engine actually making the requests. Anyone who prefers the old value can set it under Settings -> Advanced -> User agent string.

### Removed
- Removed the anime extension availability badges because a single HTTP `HEAD` against a source landing page could not distinguish a working extension from an unreachable one; opening the Extensions tab no longer probes third-party hosts.
- Removed source health tracking and its badges from the Sources lists. Sources that had been marked broken are visible again — the "show broken sources" preference that was supposed to reveal them had no UI to toggle it, so a failed probe hid a source with no way to bring it back. Pull-to-refresh on the Sources lists is also gone, as it existed only to run health checks.
- Removed Discover and entry-detail recommendations because tracker title-search matches were not genuine related-title recommendations; tracker sync no longer performs the associated library-wide enrichment requests.
- Orphaned Compose reader migration benchmark gate scripts, artifacts, tests, and documentation were removed after the invoking CI workflow was deleted.

### CI
- Release CI now checks that optimized APKs keep extension source API methods callable and overridable.
- Custom lint guardrails now run cleanly with Gradle configuration cache enabled.
- PR CI now skips Gradle-heavy jobs for docs, workflow, and CI-test-only changes while keeping app-relevant build, format, unit-test, and baseline-profile coverage.
- Gitleaks PR scans now check out the pull request head with enough history to resolve commit ranges after queue delays, merges, or branch cleanup.
- SqlDelight now uses released artifacts instead of snapshot/local Maven bootstrap wiring, with CI guardrails preventing snapshot dependency regression.
- Baseline profile CI job now dry-runs `:app:generateBaselineProfile` and verifies `baseline-prof.txt` is committed and non-empty on every PR touching app or macrobenchmark paths.

### Other
- Gradle resource source-set declarations now use the current directory-set API.
- Anime and manga extension repository settings now share presentation content while keeping their typed entrypoints separate.
- Removed the deprecated top-level UI coroutine launch helper after migrating its remaining callers.
- Contributor docs now point PR authors at existing governance and guardrail files instead of removed policy paths.
- Core maintenance dependencies refreshed: OkHttp 5.4.0, Cast framework 22.3.1, jsoup 1.22.2, AndroidX SQLite 2.6.2, Coil BOM 3.5.0, Material Components 1.14.0, JUnit 6.1.0, Kotest 6.2.1, and MockK 1.14.11.
- OkHttp and JUnit test dependencies now use BOM-managed versions so related artifacts stay aligned across app, core, and test modules.
- Anime and manga tracking screens now share common presentation components while keeping their typed entrypoints separate.
- Category interactors now share common domain mechanics while keeping anime and manga entrypoints separate.
- Track previews now share sample fixture builders between anime and manga preview providers.
- Storage preferences now use the concrete Android storage folder provider directly instead of a single-implementation abstraction.
- Data saver compression bypass logic now uses one shared jpg/gif ignore helper across supported image proxy backends.
- Added a repeatable installer for the local `autoloop` command used by ticket-gated agent workflows.
- Baseline profile generation is now a real executable Gradle task via the AndroidX Baseline Profile plugin; removed the placeholder stub task added in an earlier pass.
- Native library dependencies updated for 16 KB page-size alignment on Android 15+ devices: `libarchive` 1.1.6, `sqlite-android` 3.49.0, `image-decoder` (Mihon fork), `quickjs-android` (zhanghai fork), `ffmpeg-kit-16kb` 6.1.1. Compile SDK bumped to 37. APK alignment verifier wired into release builds.


## [0.18.1.162] - 2026-05-06

### Added

### Fixed
- Updater now preserves an in-app install path when notification permission is denied on Android 13+, with validated downloaded-APK install actions surfaced in About and New Update details
- Extension repo restore now skips database insertions for exact duplicate repo records already present in local storage, preventing restore failures from primary-key/unique-key collisions when restoring the same backup more than once
- Localized string format placeholders were normalized to Android-compatible positional syntax and malformed locale placeholders were corrected, unblocking stable release resource merge/build failures

### Changed
- Added `rayniyomi://` deep-link alias support for add-repo and tracker auth callbacks while keeping `aniyomi://` and `tachiyomi://` compatibility routes intact
- Replaced remaining user-facing `Aniyomi` naming artifacts with `Rayniyomi` across app-facing labels and update-related UI paths

### CI
- R637/#672: Added a diff-only PR branding guardrail that blocks newly introduced user-facing upstream-brand tokens in scoped app/docs paths with a path-aware allowlist

### Other


## [0.18.1.154] - 2026-04-22

### Added

### Fixed
- Extension installer download-completion receivers now use atomic registration guards, preventing duplicate receiver registration during concurrent install starts
- R588/#593: Backup restore progress and error tracking are now concurrency-safe so parallel restore branches cannot lose progress increments or drop captured restore errors
- Download queue mutations now run through a single-writer actor/reducer path with ID-based command normalization to prevent stale concurrent queue operations from resurrecting removed entries
- Manga battery optimization prompt check is now mutex-serialized so concurrent 10+ chapter queue actions cannot emit the prompt twice in one app session
- Download queue `start now` is now mutex-serialized with safe removal so cancelled entries cannot be reinserted during concurrent queue mutations
- Manga delete queue removal now executes under the shared download queue mutex so stale reorder snapshots cannot resurrect deleted manga entries
- Added regression coverage proving anime downloader crash counter reset behavior in `downloaderStart()` so retries cannot be silenced after prior crash counts
- Added regression coverage proving anime battery optimization prompt emission remains active for 10+ queued episodes even when crash count is non-zero

- Manga downloader now dismisses the stale crash-threshold notification when a subsequent successful start resets the crash counter
- Download queue reorder and add-to-start operations are now mutex-serialized with removals to prevent canceled items from being restored by concurrent queue mutations
- Download queue add-to-start now runs downloader start callbacks outside the queue mutex to prevent callback re-entrancy deadlocks while preserving queue mutation serialization
- R586/#590: Anime `deleteAnime(removeQueued=true)` queue removal is now mutex-serialized so stale reorder snapshots cannot resurrect deleted anime entries
- Extension installers now serialize per-package download slot ownership so concurrent install requests cannot spawn orphaned duplicate downloads
- R626/#659: Queue reorder/prioritize callsites now dispatch ID-based commands (including reader/player priority hooks), removing production full-snapshot reorder payloads across anime and manga flows
### Changed
- Extension names now strip both `Rayniyomi: ` and `Aniyomi: ` prefixes for smooth migration from Aniyomi extension repos
- All tracker and service HTTP clients now identify as `Rayniyomi` in the User-Agent header
- Export filenames and error logs now use the `Rayniyomi` app name

### CI
- Branding guardrail PR checks now handle zero added allowlist lines without failing under `pipefail`, eliminating false-negative failures on unrelated pull requests

### Other


## [0.18.1.136] - 2026-04-02

### Added

### Fixed

- Tracker enrichment header/actions now adapt on narrow screens to prevent the recommendations refresh control from overlapping or clipping
- Entry enrichment refresh no longer shows a `0 updated, 0 failed` announcement when there are no result changes
- Manually-trusted extensions no longer lose their trusted status after an update; trust is now matched by package name and signature hash, ignoring the version code

### Changed

### CI

### Other


## [0.18.1.134] - 2026-04-01

### Added

- Reader compose migration governance gate: added versioned baseline/schema artifacts, UTC-phased PASS/WARN/FAIL evaluator with dual-threshold checks and bypass guardrails, CI workflow contract, a11y checks, benchmark smoke jobs, and migration contract documentation
### Fixed

- Extension reinstalls and updates no longer silently fail when `ACTION_PACKAGE_REPLACED` fires before Android commits the new package info to the process cache; both anime and manga receivers now retry up to 3× with a 500ms delay before surfacing a final error
- Concurrent calls to `startDownloads()` no longer cancel an already-enqueued download job; WorkManager policy changed from `REPLACE` to `KEEP` for both anime and manga downloaders

### Changed

### CI

### Other


## [0.18.1.131] - 2026-03-31

### Added

### Fixed

- Invalid trusted manga extensions now fail closed, auto-revoke trust, and surface a one-shot uninstall prompt instead of crashing source loading
- Invalid trusted anime extensions now fail closed, auto-revoke local trust, and surface a one-shot uninstall dialog instead of crashing source loading
- Repaired macrobenchmark target wiring so benchmark startup tests and baseline profile generation point at the `xyz.rayniyomi.benchmark` app package instead of stale package IDs
- Stable benchmark builds now skip Google Services application and Crashlytics symbol/mapping uploads that are invalid for the benchmark application ID, allowing `stableBenchmark` assembly and installation to complete
- Anime and manga extension update scans now run on the I/O dispatcher instead of inheriting the startup coroutine context, reducing launch-time contention from package/file scanning work

### Changed

- Benchmark builds now skip the app's artificial splash minimum/maximum hold and exit animation so startup measurements reflect app work instead of benchmark-only delay
- Reader host/error bridge now uses shared Compose error UI with UDF callbacks across pager/webtoon holders, includes explicit holder cleanup to prevent stale error overlay leaks, and removes `ReaderActivityBinding` host dependency while preserving viewer container insertion behavior

### CI

### Other

- Removed 5 dead XML layout files (download_header, download_item, download_list, player_layout, reader_error) whose screens were already migrated to Compose; added `checkDeadXmlLayouts` and `checkNoXmlForMigratedScreens` Gradle verification tasks to keep the layout directory clean and prevent future regressions


## [0.18.1.123] - 2026-03-28

### Added

- **Custom accent color theme** — Material 3 app-wide theming from a user-selected accent seed; generates light/dark color schemes with Android 14 contrast-awareness and readability guardrails (contrast clamp + fallback)
- **Download crash notification** — notifies the user when the anime or manga download job crashes repeatedly (threshold: 3 consecutive crashes), with a tap-to-open link to the download manager
- **Custom app theme accent controls** — custom app theme is now selectable in Appearance settings with curated accent swatches and one-tap reset to default palette
- **Advanced custom accent workflow** — Appearance settings now includes an advanced color editor route and recent custom accent recall (last 5 applied colors)
- **Custom accent a11y guardrails** — custom accent settings now include contrast-risk warnings across light/dark/AMOLED modes, live-region accessibility announcements for swatch/apply actions, and deterministic semantics traversal tags for picker controls
- **Theme instrumentation coverage** — added Android instrumentation tests for custom accent persistence, reset behavior, and unset-seed fallback to default `TachiyomiColorScheme`
- **LightNovelPluginManager unit tests** — 37 tests covering install flow, manifest validation, update policy, APK download/checksum verification, install launch, in-flight mutex deduplication, error recovery, and orphaned APK cleanup
- **Persist dialog/form state across rotation** — PIN setup, PIN change (step/value/error), and enrichment chooser source selection now survive configuration changes via `rememberSaveable`
- **PIN error feedback** — shows an error message when saving a new PIN fails (e.g., storage write error), instead of silently closing the dialog
- **Download queue** — migrated anime and manga download queue screens from RecyclerView/FlexibleAdapter to Jetpack Compose; supports drag-to-reorder sources, per-item progress display, and move-to-top/bottom actions; removes flexibleadapter dependency
- **Battery optimization prompt** — shows a one-time dialog when queuing 10 or more downloads while the app is subject to battery optimization; offers direct navigation to system settings to exempt the app
- **Release quality classification** — update candidates are now filtered by stability; pre-release, draft, and deprecated GitHub releases are excluded from the default update path; preview builds opt-in to pre-release updates automatically
- **Update prompt cadence controls** — users can now set how often the app prompts for updates (always, once per day, once per week, or never) and skip individual versions from the About screen; skipped versions auto-clear when a newer stable release is available
- **Startup update modal with details-first flow** — stable update checks now surface a startup/manual-check modal with `Update now`, `Later`, and `Skip this version`, plus a `View details` path into the full in-app release details screen (version/date/changelog/source metadata + GitHub link)
- **Pre-release update toggle** — users can opt in to pre-release (beta) update notifications from the update settings; stable releases are always shown regardless of this setting

### Fixed

- Browse tab reselect now opens anime or manga global search based on the current Browse context instead of always defaulting to anime search
- Coroutine cancellation no longer surfaces as a user-visible error in Discover and entry enrichment screens
- One-off UI events in Migrate and PlayerSettingsCustomButton screens no longer drop on delivery when the UI collector is temporarily inactive during lifecycle transitions; channels switched to buffered
- Migrate rayniyomi-specific screen state collection to `collectAsStateWithLifecycle()` — stops background Flow collection when UI is STOPPED
- Preserve Crashlytics build ID in release artifacts via release resource pipeline and shrinker keep rule
- Keep RoomDatabase subclass constructors in release builds to prevent WorkManager startup crash from R8 stripping the no-arg constructor
- MPV subtitle font sync now runs deterministically in initializer IO flow with idempotent copy/cleanup behavior and failure-safe per-file handling
- Guard source ID generation against invalid extension metadata to prevent `AnimeHttpSource.getId()`/`HttpSource.getId()` null-crash paths
- App update checks now handle malformed/blank release metadata safely and preserve user flow on fallback paths while recording explicit decision reasons for diagnostics

### Changed

- All scoped Compose screen-level state collection migrated from `collectAsState()` to `collectAsStateWithLifecycle()` across `app/` screens and tabs; lifecycle-aware `Preference<T>.collectAsStateWithLifecycle()` bridge added in `presentation-core`
- Remove redundant `collectAsState()` calls in `AnimeUpdatesTab` and `MangaUpdatesTab` actions bars — reuse already-collected `state` instead of re-subscribing to the same flow
- Player activity host shell now uses a Compose root with an embedded mpv AndroidView and controls overlay parity, removing the ViewBinding/XML host layout path

### CI

- Add `workflow_dispatch` trigger to build workflow for manual release runs when automatic tag-triggered CI is blocked by workflow-file security restrictions
- Replace `[skip ci]` auto-bump strategy with actor-based job condition to unblock tag-triggered release builds
- Add path-scoped PR theme instrumentation workflow running `:app:connectedDebugAndroidTest` on emulator with test-report/logcat artifact upload on failure

### Other

- Unit tests for `PlayerFileLoadedHandler` (29 tests) and `PlayerMpvInitializer` (16 tests); adds `MPVLibProxy` abstraction to both classes to enable JNI-safe unit testing
- Documented theming migration and fallback behavior (custom accent unset fallback, custom mode night-mode mapping, enum fallback safety, and lowercase legacy migration normalization) in README and inline code comments
- Compose stack upgrade: BOM → 2026.03.00, `activity-compose` → 1.13.0
- AndroidX step-up: `core-ktx` → 1.18.0, Lifecycle → 2.10.0, Paging → 3.4.2, WorkManager → 2.11.1, media/mediarouter bumps
- Core runtime dependency upgrade: jsoup → 1.22.1, Coil → 3.4.0, Material → 1.13.0, OkIO → 3.17.0
- Firebase BOM → 34.10.0; migrate analytics and crashlytics from deprecated `-ktx` modules to base modules
- Test/tooling upgrade: JUnit Jupiter → 6.0.3, Kotest → 6.1.7, MockK → 1.14.9, unifile snapshot update
- Align Firebase config comments in `build.gradle.kts` with actual runtime configuration
- Custom theme mode foundation: added `ThemeMode.CUSTOM` and `AppTheme.CUSTOM` enum values wired with safe fallback to system behavior; no UI exposure yet
- Pin real SHA-256 certificate fingerprint (`f3565300…`) for LightNovel plugin trust verification; removes placeholder fingerprints
- Remove unused `CoroutineScope` parameter from `PlayerMpvInitializer` constructor
- Remove dead `rollbackToLastGood()` stub and `ROLLBACK_NOT_AVAILABLE` error code from `LightNovelPluginManager`; converted 4 deferred TODO comments to tracked GitHub issues (#536–#539)
- Backfilled missing `Unreleased` entries from previously merged Codex PRs, deduped against existing changelog items
- Harden custom accent preference schema migration safety: schema-first read, malformed/unknown-version fallback to legacy/unset, dual-write compatibility for downgrade paths, and delete/isSet reactive stability improvements


## [0.18.1.75] - 2026-03-13

### Fixed

- Resolved startup crash on release builds: Crashlytics build ID was not being embedded because the Gradle plugin was applied conditionally via a task-name check that is unreliable under Gradle configuration cache. Plugin is now applied unconditionally; Firebase dependencies are scoped to release builds only so debug builds remain unaffected.

## [0.18.1.74] - 2026-03-13

### Fixed

- Resolved startup crash on release builds caused by missing Crashlytics Gradle plugin

## [0.18.1.73] - 2026-03-13

### Security

- **Encrypted credential storage** — PIN hash, PIN salt, and tracker API tokens (AniList, MAL, Kitsu, Shikimori, Bangumi, Simkl) are now stored using Android Keystore AES-256-GCM encryption instead of plaintext SharedPreferences; existing credentials are automatically migrated on first launch

## [0.18.1.66] - 2026-03-11

### Added

- **Library de-duplication** — intelligent duplicate detection on add-to-library using tracker IDs (MAL/AniList) and normalized title matching; merge two library entries while preserving read progress, categories, history, and tracker data; bulk de-duplication scan available in Library settings
- **Cast UI components** — mini-controller overlay with drag-to-seek progress bar, subtitle track picker with ASS/SSA format filtering, subtitle style settings (font size, color, edge type), and Cast button integrated into player controls
- **Long-press speed boost gesture** — hold during playback to temporarily increase speed, release to resume normal playback
- **Download status transparency** — real-time anime download progress with stall detection and automatic recovery, manga download progress with low-storage detection and guided recovery
- **Dynamic entry cover theming** ([#413](https://github.com/ryacub/rayniyomi/issues/413)) — optional cover-based accent colors for manga/anime entry screens and light novel main/reader surfaces with contrast-checked accessibility fallbacks
- **Light novel transfer status tracking** — explicit status contract for light novel imports with accessibility-hardened progress announcements
- **Source health tracking** — manga sources now show health status badges (green check, yellow warning, red error) indicating whether they return titles successfully. Broken sources are hidden by default with a preference toggle to show them. Pull-to-refresh re-checks all sources with a summary snackbar
- **Anime source health tracking** — anime sources now show health status badges indicating whether they return titles successfully. Broken sources are hidden by default with a preference toggle to show them. Pull-to-refresh re-checks all sources with a summary snackbar
- **Discover feed (phase 1)** — added a new Discover screen under More that aggregates tracker-based recommendations across your library with ranked reasons (multi-tracker, recent activity, high-score seeds, and genre affinity)
- **Tracker enrichment cache** — tracker metadata (ratings, genres, tags, related titles) aggregated across all logged-in services and cached locally per entry; manga and anime entry detail screens now surface a "More like this" recommendation row seeded by tracker data with a manual refresh action
- **Bidirectional tracker sync** — reading and watch progress now syncs back to MAL, AniList, Kitsu, and other linked trackers automatically on a configurable schedule and on app foreground; manual "Sync now" entry in Tracking settings; remote deletions unlink local tracker entries while preserving local read/seen state
- **Light novel sources browse tab** — dedicated Browse tab listing all installed light novel plugins with a call-to-action for first install; tab appears reactively when the plugin becomes available and collapses cleanly on uninstall

### Improved

- Enabled Gradle configuration cache for faster incremental builds by removing unmaintained shortcut-helper plugin
- Documented all Gradle build settings with rationale comments
- Unified download status tracking across anime and manga modules with shared status APIs
- Throttled light novel import progress updates to reduce UI jank with improved accessibility announcements
- Coroutine failures in extension managers caught and logged instead of silently crashing
- Improved recommendation accessibility in Discover and entry recommendation surfaces with clearer semantic labels, refresh announcements, and non-color-only status cues
- **BulkEnrichmentCoordinator parallel execution** — manga and anime enrichment jobs now await together in a single `awaitAll()` call instead of two sequential `forEach { it.await() }` groups; the first chronological failure propagates immediately without waiting for the remaining group to finish
- **EntryEnrichmentCoordinator deduplication** — extracted shared generic `refreshEntry` function to eliminate ~110 lines of duplicated manga/anime enrichment logic; `refreshManga` and `refreshAnime` now delegate via lambda-injected dependencies with identical behavior
- **DiscoverFeedCoordinator throughput** — `buildFeed` is 33% faster via single-pass library genre normalization, lazy sequence pipeline for recommendation deduplication, and direct HashSet accumulation replacing intermediate collection chains
- Migrated enrichment coordinator coroutine tests from `runBlocking` to `runTest` for proper virtual-time execution and consistency with project testing standards

### Fixed

- Applied FLAG_SECURE in UnlockActivity.onCreate() synchronously before setContent{}, closing the brief window where the PIN entry screen was visible in the task switcher and accessible to screen capture tools
- Volume gesture sensitivity normalized to device-independent float space matching brightness, ensuring consistent volume changes across devices with different audio step counts
- Fixed clean-build failure caused by locales config task running at configuration time instead of execution time
- App icon now renders with correct purple background instead of white
- Notification icons use vector resources instead of decoded bitmaps to prevent memory leaks
- Backup output streams properly closed and force-unwrap crashes eliminated in backup, download, and installer flows
- Anime download manager coroutine scope properly cancelled on shutdown to prevent leaked jobs
- Tracker source lists now stored as JSON instead of comma-delimited strings, preventing data corruption when tracker names contain ", "; legacy entries are migrated transparently on first read
- Anime downloader restore failures now logged and notification errors isolated
- Migration chain no longer silently passes when individual migrations fail
- Error-log notification URI creation guarded against file write failures
- Tracker HTTP 429 retry moved to non-blocking API layer instead of sleeping on the caller thread
- Enrichment refresh now times out gracefully instead of hanging indefinitely; recommendation scoring constants documented and capped to preserve low-confidence bucket ordering
- Error-log file write failures now return explicit sealed result types instead of silently failing
- Migrated PlayerActivity onBackPressed to OnBackPressedCallback for Android 16 compatibility
- Version name restored to correct upstream-tracking scheme
- Reduced release R8 missing-class warning noise for optional AndroidX Window vendor APIs and OkHttp Graal host-only stubs
- Upgraded Voyager to 1.1.0-beta03 to fix `IllegalStateException: State is 'DESTROYED'` crash from `AndroidScreenLifecycleOwner` firing after terminal lifecycle state
- Enrichment screen observer no longer gets permanently stuck after a refresh failure; supervisor scope now isolates the observer and refresh coroutines independently
- CrashActivity no longer crashes on launch in the `:error_handler` process due to uninitialized DI
- Discover screen no longer gets stuck in a permanent loading state when the recommendation flow throws an upstream exception
- WorkManager init no longer crashes the `:error_handler` process; periodic sync setup is now guarded to the main process only
- LightNovelPluginManager coroutine scope now cancelled on close, preventing a resource leak
- Removed unused `sqldelight-android-paging` dependency that was downgrading Compose Foundation at runtime and causing `NoSuchMethodError` on `AnchoredDraggableState`
- Enforced Compose Foundation 1.7+ floor as a dependency resolution constraint; fixed `junit-platform-launcher` missing-version build failure on modules without JUnit transitive deps

### Changed

- Migrated Kotlin context receivers to context parameters for Kotlin 2.2+ compatibility
- **Source health check refactor** — shared health check state machine extracted into a reusable abstraction used by manga, anime, and light novel sources

### Other

- Upgraded OkHttp from 5.0.0-alpha.14 to 5.3.2 stable
- Upgraded to AGP 9.0.1, Gradle 9.1, and compileSdk/targetSdk 36
- Upgraded Kotlin to 2.3.10
- Upgraded Gradle plugins to latest compatible versions
- Bumped target SDK to 35
- Updated version bump workflow for 4-part upstream-tracking scheme

## [v0.18.1.1] - Rayniyomi (First Stable Release)

### Added

- PIN lock authentication with SHA-256 salted hashing, escalating timeouts, and secure storage
- Light novel plugin system with complete reading support and dedicated plugin architecture
- LLM-powered manga translation with vision LLM integration and reader toggle
- Translation engines: Claude (Anthropic), OpenAI (GPT-4 Vision), OpenRouter (multi-model), Google (Gemini)
- Automatic webtoon auto-scroll with play/pause, speed controls, and tap-to-pause
- Improved categories with hierarchical organization and search
- List display size slider for adjustable library list density
- Resumable and multi-thread anime downloads with HTTP range resume and 1-4 concurrent connections
- Download priority and "Download Next Unread" mode
- Configurable page download concurrency
- WorkManager auto-retry with battery optimization guidance
- Plugin performance budgets and tracking
- Plugin compatibility governance with version matrix
- Plugin update policy with staged rollout controls
- Plugin offline/network resilience with cached manifests
- Plugin reliability telemetry and alerting
- Plugin data lifecycle and migration hardening
- Plugin security runbook with denylist support
- Consent-first plugin install flow
- Firebase Crashlytics integration for crash monitoring
- StrictMode dev checks for main-thread I/O
- Static guardrails against runBlocking on UI thread

### Improved

- AniSkip hardening — improved intro/outro auto-skip reliability with disk cache
- Entry screen refactoring — shared anime/manga screen components
- Jetpack Compose migration for plugin UI
- Database index optimization for library queries
- Cover image downsampling in grid views
- 50MB OkHttp network cache (up from 5MB)
- Library filtering moved to database layer
- Compose recomposition stabilization
- Deferred Firebase Crashlytics initialization
- Full async/threading refactoring (removed all runBlocking from UI paths)

### Other

- Rebranded from Aniyomi to Rayniyomi (app name, launcher icon, all UI text)
- Changed applicationId to xyz.rayniyomi
- Disabled upstream update checker
- Fork-owned Firebase configuration
- Disabled ACRA crash reporting

## Unreleased

### Added

- Added a description for the horizontal seek gesture setting ([@kenkoro](https://github.com/kenkoro)) ([#2224](https://github.com/aniyomiorg/aniyomi/pull/2224))
- Add long-press speed boost gesture for playback control
- Add Chromecast Cast SDK infrastructure, player integration, and cast UI components

### Fixed

- Swapped keyEvent listeners for left and right keyboard arrow keys as they were swapped in the code causing the opposite of the desired behavior([@alphastark](https://github.com/alphastark)) ([#2219](https://github.com/aniyomiorg/aniyomi/pull/2219))
- Fix some malformed translated strings that made the player quit when Aniskip was enabled ([@686udjie](https://github.com/686udjie)) ([#2217](https://github.com/aniyomiorg/aniyomi/pull/2217))
- Apply Google Services plugin only for release builds
- Resolve startup crashes by properly registering `OkHttpClient` in DI
- Fix app icon background rendering for launcher assets
- Harden version bump automation to correctly preserve fork versioning scheme
- Reduce crash risk and resource issues in notifications/download/backup flows (bitmap leak removal, safer streams, and defensive coroutine/error handling)
- Fix migration chain behavior so failed migrations do not silently pass
- Guard error-log notification URI creation when error-log files cannot be written

### Changed

- Migrate Kotlin context receivers to context parameters for Kotlin 2.2 compatibility

### Improved

- Improve local and CI build performance with Gradle configuration cache, Kotlin daemon tuning, and CI caching/parallelism updates

### Other

- Prune README content to concise bullet points
- Realign and document fork versioning workflow and housekeeping for automated bumps
- Update Rayniyomi launcher icon branding assets

## [v0.18.1.2] - 2025-10-28
### Fixed

- Fix Hosters feature detection (again) ([@hollowshiroyuki](https://github.com/hollowshiroyuki)) ([#2216](https://github.com/aniyomiorg/aniyomi/pull/2216))

## [v0.18.1.1] - 2025-10-26
### Fixed

- Fix source Seasons/Hosters feature detection ([@hollowshiroyuki](https://github.com/hollowshiroyuki)) ([#2195](https://github.com/aniyomiorg/aniyomi/pull/2195))
- Fix shared download cache messing up downloaded episodes detection ([@choppeh](https://github.com/choppeh)) ([#2184](https://github.com/aniyomiorg/aniyomi/pull/2184))
- Fix Shikimori anime tracking ([@danya140](https://github.com/danya140)) ([#2205](https://github.com/aniyomiorg/aniyomi/pull/2205))

### Improved

- Make volume gesture the same sensitivity as brightness ([@jmir1](https://github.com/jmir1))

## [v0.18.1.0] - 2025-10-02
### Fixed

- Fix list view resetting scroll upon exiting child ([@quickdesh](https://github.com/quickdesh)) ([#1982](https://github.com/aniyomiorg/aniyomi/pull/1982))
- Fix episode number parsing ([@Secozzi](https://github.com/Secozzi)) ([#2096](https://github.com/aniyomiorg/aniyomi/pull/2096))
- Fix tracking menu not opening on add to library ([@Secozzi](https://github.com/Secozzi)) ([#2098](https://github.com/aniyomiorg/aniyomi/pull/2098))
- Fix stop/continue anime download button ([@Secozzi](https://github.com/Secozzi)) ([#2099](https://github.com/aniyomiorg/aniyomi/pull/2099))
- Fix creating/restoring backups between mihon and aniyomi ([@Secozzi](https://github.com/Secozzi)) ([#2117](https://github.com/aniyomiorg/aniyomi/pull/2117))

### Added

- Add support for new parameters from ext lib 16 ([@quickdesh](https://github.com/quickdesh)) ([#1982](https://github.com/aniyomiorg/aniyomi/pull/1982))
- Add player settings to the main settings screen ([@jmir1](https://github.com/jmir1)) ([#2081](https://github.com/aniyomiorg/aniyomi/pull/2081))
- Add seasons support ([@Secozzi](https://github.com/Secozzi)) ([#2095](https://github.com/aniyomiorg/aniyomi/pull/2095))

## [v0.18.0.1] - 2025-07-06
### Fixed

- Fix crash on migration ([@Secozzi](https://github.com/Secozzi)) ([#2079](https://github.com/aniyomiorg/aniyomi/pull/2079))

## [v0.18.0.0] - 2025-07-05
### Added

- Set mpv's media-title property ([@Secozzi](https://github.com/Secozzi)) ([#1672](https://github.com/aniyomiorg/aniyomi/pull/1672))
- Add mpvKt to external players ([@Secozzi](https://github.com/Secozzi)) ([#1674](https://github.com/aniyomiorg/aniyomi/pull/1674))
- Add video filters ([@abdallahmehiz](https://github.com/abdallahmehiz)) ([#1698](https://github.com/aniyomiorg/aniyomi/pull/1698))
- Show hours and minutes in relative time strings ([@jmir1](https://github.com/jmir1)) ([`1f3be7b`](https://github.com/aniyomiorg/aniyomi/commit/1f3be7b523136039b3b60213f2cee7959a9367d7))
  - Fix some issues with relative date calculations ([@jmir1](https://github.com/jmir1)) ([`03e1ecd`](https://github.com/aniyomiorg/aniyomi/commit/03e1ecd75edd2ea15dc8732ffeab32c6af26b202))
- Add better auto sub select ([@Secozzi](https://github.com/Secozzi)) ([#1706](https://github.com/aniyomiorg/aniyomi/pull/1706))
- Copy the file location when using ext downloader ([@quickdesh](https://github.com/quickdesh)) ([#1758](https://github.com/aniyomiorg/aniyomi/pull/1758))
- Replace player with mpvKt ([@Secozzi](https://github.com/Secozzi)) ([#1834](https://github.com/aniyomiorg/aniyomi/pull/1834), [#1855](https://github.com/aniyomiorg/aniyomi/pull/1855), [#1859](https://github.com/aniyomiorg/aniyomi/pull/1859), [#1860](https://github.com/aniyomiorg/aniyomi/pull/1860))
  - Move player preferences to separate section ([@Secozzi](https://github.com/Secozzi)) ([#1819](https://github.com/aniyomiorg/aniyomi/pull/1819))
- Implement video hosters ([@Secozzi](https://github.com/Secozzi)) ([#1892](https://github.com/aniyomiorg/aniyomi/pull/1892))
- Add size slider for the "List Display" Mode ([@MavikBow](https://github.com/MavikBow)) ([#1906](https://github.com/aniyomiorg/aniyomi/pull/1906))
  - Make the default list a set size and make browse list scale ([@MavikBow](https://github.com/MavikBow)) ([#1914](https://github.com/aniyomiorg/aniyomi/pull/1914))
- Allow negative brightness values (dimming) ([@jmir1](https://github.com/jmir1)) ([#1915](https://github.com/aniyomiorg/aniyomi/pull/1915))
- Add new lua functions for custom buttons ([@Secozzi](https://github.com/Secozzi)) ([#1980](https://github.com/aniyomiorg/aniyomi/pull/1980))
- Use timestamps provided by extensions ([@Secozzi](https://github.com/Secozzi)) ([#1983](https://github.com/aniyomiorg/aniyomi/pull/1983))
- Add titles to player sheets + consistency with More sheet ([@quickdesh](https://github.com/quickdesh)) ([#2015](https://github.com/aniyomiorg/aniyomi/pull/2015))
- Add script & script-opts editor to player settings ([@Secozzi](https://github.com/Secozzi)) ([#2019](https://github.com/aniyomiorg/aniyomi/pull/2019))

### Improved

- Show "Now" instead of "0 minutes ago" ([@Secozzi](https://github.com/Secozzi)) ([#1715](https://github.com/aniyomiorg/aniyomi/pull/1715))
- Add headers when using 1dm as external player ([@Secozzi](https://github.com/Secozzi)) ([#2032](https://github.com/aniyomiorg/aniyomi/pull/2032))

### Fixed

- Fix enhanced tracking for jellyfin ([@Secozzi](https://github.com/Secozzi)) ([#1656](https://github.com/aniyomiorg/aniyomi/pull/1656), [#1658](https://github.com/aniyomiorg/aniyomi/pull/1658))
- Use different status strings for anime trackers ([@jmir1](https://github.com/jmir1)) ([`74b32a3`](https://github.com/aniyomiorg/aniyomi/commit/74b32a3a0b323ed2f6f7929e131dcb4901e7bf9b))
- Fix Shikimori tracking for anime ([@jmir1](https://github.com/jmir1)) ([`58817c7`](https://github.com/aniyomiorg/aniyomi/commit/58817c724e2808072ff273329cee261d12084927))
- Group updates by date and not time ([@jmir1](https://github.com/jmir1)) ([`c83ebf3`](https://github.com/aniyomiorg/aniyomi/commit/c83ebf322f48d41ca1ad0105262160ecb7cde991))
- Fix airing time not showing ([@Secozzi](https://github.com/Secozzi)) ([#1720](https://github.com/aniyomiorg/aniyomi/pull/1720))
- Don't invalidate anime downloads on startup ([@Secozzi](https://github.com/Secozzi)) ([#1753](https://github.com/aniyomiorg/aniyomi/pull/1753))
- Fix hidden categories getting reset after delete/reorder ([@cuong-tran](https://github.com/cuong-tran)) ([#1780](https://github.com/aniyomiorg/aniyomi/pull/1780))
- Fix episode progress not being saved and duplicate tracks ([@perokhe](https://github.com/perokhe)) ([#1784](https://github.com/aniyomiorg/aniyomi/pull/1784), [#1785](https://github.com/aniyomiorg/aniyomi/pull/1785))
- Fix subtitle select not matching two letter language codes ([@Secozzi](https://github.com/Secozzi)) ([#1805](https://github.com/aniyomiorg/aniyomi/pull/1805))
- Fix potential intent extra npe ([@quickdesh](https://github.com/quickdesh)) ([#1816](https://github.com/aniyomiorg/aniyomi/pull/1816))
- Fix history date header duplication ([@quickdesh](https://github.com/quickdesh)) ([#1817](https://github.com/aniyomiorg/aniyomi/pull/1817))
- Fix migrations not getting context correctly ([@Secozzi](https://github.com/Secozzi)) ([#1820](https://github.com/aniyomiorg/aniyomi/pull/1820))
- Fix various issues due to replacing the player with mpvKt
  - Fix gesture seeking not seeking to start and end ([@perokhe](https://github.com/perokhe)) ([#1865](https://github.com/aniyomiorg/aniyomi/pull/1865))
  - Fix crash when opening player settings in tablet ui ([@Secozzi](https://github.com/Secozzi)) ([#1868](https://github.com/aniyomiorg/aniyomi/pull/1868))
  - Fix episode list in player not respecting filters & crash when exiting while stuff is loading ([@Secozzi](https://github.com/Secozzi)) ([#1869](https://github.com/aniyomiorg/aniyomi/pull/1869))
  - Fix episode being marked as seen at start ([@perokhe](https://github.com/perokhe)) ([#1871](https://github.com/aniyomiorg/aniyomi/pull/1871))
  - Fix player not being paused when loading tracks after changing quality ([@Secozzi](https://github.com/Secozzi)) ([#1878](https://github.com/aniyomiorg/aniyomi/pull/1878))
  - Fix lag when toggling player ui ([@Secozzi](https://github.com/Secozzi)) ([#1887](https://github.com/aniyomiorg/aniyomi/pull/1887))
  - Fix audio selection not working on external audio tracks ([@Secozzi](https://github.com/Secozzi)) ([#1901](https://github.com/aniyomiorg/aniyomi/pull/1901))
  - Reset "hide player controls time" when pressing custom button ([@Secozzi](https://github.com/Secozzi)) ([#1902](https://github.com/aniyomiorg/aniyomi/pull/1902))
  - Don't unpause on share and save ([@Secozzi](https://github.com/Secozzi)) ([#1905](https://github.com/aniyomiorg/aniyomi/pull/1905))
  - Fix player pausing with gesture seek ([@perokhe](https://github.com/perokhe)) ([#1916](https://github.com/aniyomiorg/aniyomi/pull/1916))
  - Fix potential npe issues with mpv-lib ([@Secozzi](https://github.com/Secozzi)) ([#1921](https://github.com/aniyomiorg/aniyomi/pull/1921))
  - Dismiss chapter sheet on chapter select ([@Secozzi](https://github.com/Secozzi)) ([#1976](https://github.com/aniyomiorg/aniyomi/pull/1976))
  - Fix some issues caused by [`10e28cc`](https://github.com/aniyomiorg/aniyomi/commit/10e28cc4092758cf38d27cc14aadf539698738f2) ([@Secozzi](https://github.com/Secozzi)) ([#1981](https://github.com/aniyomiorg/aniyomi/pull/1981))
  - Fix npe issue caused in player controls ([@Secozzi](https://github.com/Secozzi)) ([#1986](https://github.com/aniyomiorg/aniyomi/pull/1986))
- Replace some manga strings with respective anime strings ([@perokhe](https://github.com/perokhe)) ([#1864](https://github.com/aniyomiorg/aniyomi/pull/1864))
- Open correct tab from extension update notifications ([@jmir1](https://github.com/jmir1)) ([`161471d`](https://github.com/aniyomiorg/aniyomi/commit/161471d94a2350c0c983eeeccd3b7ac0dc66d429))
- Fix sub-auto not loading all external subtitle files ([@perokhe](https://github.com/perokhe)) ([#1866](https://github.com/aniyomiorg/aniyomi/pull/1866))
- Fix `ALSearchItem.format` nullability ([@Secozzi](https://github.com/Secozzi)) ([#1910](https://github.com/aniyomiorg/aniyomi/pull/1910))
- Don't format mpv preferences ([@Secozzi](https://github.com/Secozzi)) ([#1939](https://github.com/aniyomiorg/aniyomi/pull/1939))
- Prevent crash on app death when watching in external player ([@Secozzi](https://github.com/Secozzi)) ([#1945](https://github.com/aniyomiorg/aniyomi/pull/1945))
- Don't run unnecessary stuff when exiting the player ([@Secozzi](https://github.com/Secozzi)) ([#1961](https://github.com/aniyomiorg/aniyomi/pull/1961))
- Fix some downloader issues ([@Secozzi](https://github.com/Secozzi)) ([#1964](https://github.com/aniyomiorg/aniyomi/pull/1964))
  - Fix downloader not working for certain types of tracks & duration sometimes not being logged ([@Secozzi](https://github.com/Secozzi)) ([#2001](https://github.com/aniyomiorg/aniyomi/pull/2001))
- Fix some issues with intro skip length ([@jmir1](https://github.com/jmir1)) ([`72cac57`](https://github.com/aniyomiorg/aniyomi/commit/72cac57d8e66366cbc0f3106eb351c82250c460b), [`25dd3ea`](https://github.com/aniyomiorg/aniyomi/commit/25dd3ea69fb217de7b0485c29e4a9b970737fd45))
- Force clipboard to use UI thread when copying path for external players ([@quickdesh](https://github.com/quickdesh)) ([#1994](https://github.com/aniyomiorg/aniyomi/pull/1994))
- Use application directory for storing files used by mpv ([@Secozzi](https://github.com/Secozzi)) ([#1995](https://github.com/aniyomiorg/aniyomi/pull/1995))
- Update backup warning string (follow Mihon) ([@cuong-tran](https://github.com/cuong-tran)) ([#2012](https://github.com/aniyomiorg/aniyomi/pull/2012))
- Fix issues with episode deletion & more ([@quickdesh](https://github.com/quickdesh)) ([#2017](https://github.com/aniyomiorg/aniyomi/pull/2017))
- Fix vertical slider width issues and shift boost volume value to slider ([@quickdesh](https://github.com/quickdesh)) ([#2018](https://github.com/aniyomiorg/aniyomi/pull/2018))
- Fix MyAnimeList login ([@choppeh](https://github.com/choppeh)) ([#2035](https://github.com/aniyomiorg/aniyomi/pull/2035))
- Call sort methods for videos and hosters ([@cuong-tran](https://github.com/cuong-tran)) ([#2058](https://github.com/aniyomiorg/aniyomi/pull/2058))
- Invalidate preferred languages in settings ([@Secozzi](https://github.com/Secozzi)) ([#2075](https://github.com/aniyomiorg/aniyomi/pull/2075))
- Fix crash when using sort by airing time ([@quickdesh](https://github.com/quickdesh)) ([#2076](https://github.com/aniyomiorg/aniyomi/pull/2076))

### Other

- Merge from mihon until 0.16.5 ([@Secozzi](https://github.com/Secozzi)) ([#1663](https://github.com/aniyomiorg/aniyomi/pull/1663))
  - Merge until latest mihon commits ([@Secozzi](https://github.com/Secozzi)) ([#1693](https://github.com/aniyomiorg/aniyomi/pull/1693))
  - Merge until latest mihon commits (v0.17.0) ([@Secozzi](https://github.com/Secozzi)) ([#1804](https://github.com/aniyomiorg/aniyomi/pull/1804))
  - Merge until latest mihon commits (v0.18.0) ([@Secozzi](https://github.com/Secozzi)) ([#1863](https://github.com/aniyomiorg/aniyomi/pull/1863))
- Remove ACRA crash report analytics ([@jmir1](https://github.com/jmir1)) ([`d3c6a15`](https://github.com/aniyomiorg/aniyomi/commit/d3c6a159d82ca239c10e8f5822c3b2046c5545f2), [`5ae35c8`](https://github.com/aniyomiorg/aniyomi/commit/5ae35c891b90ae927200185641240280effaf667))

## [v0.16.4.3] - 2024-07-01
### Fixed

- Fix extensions disappearing due to errors with the ClassLoader ([@jmir1](https://github.com/jmir1)) ([`959f84a`](https://github.com/aniyomiorg/aniyomi/commit/959f84ab41859f90c458c076d83d363ae086e47f))

## [v0.16.4.2] - 2024-07-01
### Fixed

- Hotfix to eliminate all proguard issues causing errors and crashes ([@jmir1](https://github.com/jmir1)) ([`a8cd723`](https://github.com/aniyomiorg/aniyomi/commit/a8cd7233dfdf26c98ff86b1871a7ac5774379b5e), [`a7644c2`](https://github.com/aniyomiorg/aniyomi/commit/a7644c268153fc0b9f10c27202591f960c6f6384), [`5045fa1`](https://github.com/aniyomiorg/aniyomi/commit/5045fa18ce5a1faa2130f1a33609e43d8453f078))

## [v0.16.4.1] - 2024-07-01
### Fixed

- Hotfix release to address errors with extensions ([@jmir1](https://github.com/jmir1)) ([`98d2528`](https://github.com/aniyomiorg/aniyomi/commit/98d252866e17beba7d9a4d094797e23c05ead6c1))

## [v0.16.4.0] - 2024-07-01
### Fixed

- Fix pip not broadcasting intent in A14+ ([@quickdesh](https://github.com/quickdesh)) ([#1603](https://github.com/aniyomiorg/aniyomi/pull/1603))
- Fix advanced player settings crash in android ≤ 10 ([@perokhe](https://github.com/perokhe)) ([#1627](https://github.com/aniyomiorg/aniyomi/pull/1627))

### Improved

- Hide the skip intro button if the skipped amount == 0 ([@abdallahmehiz](https://github.com/abdallahmehiz)) ([#1598](https://github.com/aniyomiorg/aniyomi/pull/1598))

### Other

- Merge from mihon until mihon 0.16.2 ([@Secozzi](https://github.com/Secozzi)) ([#1578](https://github.com/aniyomiorg/aniyomi/pull/1578))
  - Merge from mihon until 0.16.4 ([@Secozzi](https://github.com/Secozzi)) ([#1601](https://github.com/aniyomiorg/aniyomi/pull/1601))
