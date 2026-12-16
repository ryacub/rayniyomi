<div align="center">

<a href="https://github.com/ryacub/rayniyomi">
    <img src="./.github/assets/logo.png" alt="Rayniyomi logo" width="80"/>
</a>

# Rayniyomi

Fork of Aniyomi with anime/manga/light novel tracking, reading, and watching.

[![CI](https://img.shields.io/github/actions/workflow/status/ryacub/rayniyomi/build_push.yml?labelColor=27303D)](https://github.com/ryacub/rayniyomi/actions/workflows/build_push.yml)
[![License: Apache-2.0](https://img.shields.io/github/license/ryacub/rayniyomi?labelColor=27303D&color=818cf8)](/LICENSE)

</div>

## Why Rayniyomi?

- **AI translation.** Translate manga pages in the reader with Claude, OpenAI, Google Gemini, or OpenRouter. You use your own API key and pick the model for each provider. Chapters translate in the background with a progress notification.
- **Light novels.** An optional plugin adds light novel sources, a Browse tab, and backup support.
- **CloudStream plugins.** An optional runtime APK loads anime plugins from CloudStream repositories. See [License](#license).
- **Source recovery.** When a source stops working, a guided flow moves your titles to a different source. It keeps chapters or episodes, read state, history, trackers, categories, and custom covers.
- **10 trackers with sync.** MyAnimeList, AniList, Kitsu, Shikimori, Bangumi, MangaUpdates, Simkl, Komga, Kavita, and Jellyfin. The app pulls progress from linked trackers on a schedule and when it opens.
- **Resumable downloads.** Anime downloads resume after an interruption and can use up to 4 connections. The queue shows stalls and tells you whether a failed download can resume.
- **PIN lock.** A salted, hashed PIN locks the app. Each run of failed attempts makes the lockout longer.
- **Webtoon auto-scroll.** Read hands-free. Tap to pause.
- **Library search.** Combine terms with `&&`, `||`, `-`, and parentheses. Compare fields, for example `unread>=1` or `added>=2024-01-01`.

## Features

- Local manga and anime
- Reader with paged and webtoon viewers, several reading directions, a page curl transition, and layouts for foldable book and tabletop postures
- mpv-based player with subtitles, video filters, a long-press speed boost, and Chromecast casting
- Filler episode marks from AnimeFillerList
- Library update progress in the library, then a summary of updated, skipped, and failed titles
- Android 16 Live Updates for manual library updates and downloads
- Related titles on anime details, when the extension provides them
- Entry screens tinted from the cover art, and a custom accent color theme
- Backup and restore, with automatic backups
- Scheduled library updates
- Light and dark themes

## Contributing

[Code of conduct](./CODE_OF_CONDUCT.md) · [Contributing guide](./CONTRIBUTING.md)

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change.

### Repositories

[![aniyomiorg/aniyomi-website - GitHub](https://github-readme-stats.vercel.app/api/pin/?username=aniyomiorg&repo=aniyomi-website&bg_color=161B22&text_color=c9d1d9&title_color=818cf8&icon_color=818cf8&border_radius=8&hide_border=true&description_lines_count=2)](https://github.com/aniyomiorg/aniyomi-website/)
[![aniyomiorg/aniyomi-mpv-lib - GitHub](https://github-readme-stats.vercel.app/api/pin/?username=aniyomiorg&repo=aniyomi-mpv-lib&bg_color=161B22&text_color=c9d1d9&title_color=818cf8&icon_color=818cf8&border_radius=8&hide_border=true&description_lines_count=2)](https://github.com/aniyomiorg/aniyomi-mpv-lib/)

### Credits

Thank you to all the people who have contributed!

<a href="https://github.com/aniyomiorg/aniyomi/graphs/contributors">
    <img src="https://contrib.rocks/image?repo=aniyomiorg/aniyomi" alt="Aniyomi app contributors" title="Aniyomi app contributors" width="800"/>
</a>

### Disclaimer

The developer(s) of this application does not have any affiliation with the content providers available, and this application hosts zero content.

## Download

Get it from [releases](https://github.com/ryacub/rayniyomi/releases). The app needs Android 8.0 or later. The CloudStream runtime has its own releases there.

## Privacy

Release builds send usage analytics with Firebase Analytics. Analytics is on by default. To turn it off, use the switch in onboarding or in Settings > Security and privacy. Turning it off stops collection and deletes the analytics data on the device.

The app sends only this data:

- Active use, the app version and the Android version.
- A device class: phone, small tablet or large tablet.
- Feature use counts, as the `feature_open` event with one `feature` value: `video_player`, `manga_reader`, `light_novel`, `anime_download` or `manga_download`.
- Home tab use, as the `home_tab_view` event with one `tab` value: `anime_library`, `manga_library`, `library`, `updates`, `history`, `browse` or `more`.

What the counts mean:

- `video_player` and `manga_reader` count each time the player or reader opens. `video_player` also counts each new player request that reaches an open player, and each next, previous or picked episode inside the player. Autoplay to the next episode does not count. A rotation or a restore after process death does not count.
- `light_novel` counts each time the app launches the Novels plugin. A launch that fails does not count.
- `anime_download` and `manga_download` count download requests that were queued, from any path including automatic downloads. A batch for several titles counts once per title. Their `item_count` is the size of the list passed in, bucketed `1`, `2-10` or `11+`. A request for 0 items sends no event.
- `home_tab_view` counts the first tab after a cold start, then each change of the shown tab from any source. A rotation and a return from a pushed screen do not count. A tab opened from More is not counted. After process death the restored tab is not logged again. Switching the new interface or the navigation style can log one extra event for the remapped tab.

Firebase also adds this data automatically, and the app cannot turn it off: the device model and brand, country, language, first open time, app store, engagement time, a random app instance ID, and the automatic events (`first_open`, `session_start`, `user_engagement`, `app_update`, `os_update`, `app_remove`, `app_exception`).

The app never sends titles, search terms, extension or source names, URLs, reading or watch history, or the advertising ID. Crash logs (Firebase Crashlytics) are separate.

## License

Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2024 Aniyomi Open Source Project

The base application is licensed under the Apache License, Version 2.0. See [LICENSE](./LICENSE).

The optional CloudStream runtime modules (`cloudstream-runtime`, `cloudstream-runtime-host`, and `cloudstream-runtime-contract`) are licensed under GPL-3.0. The runtime is built and distributed as a separate APK. See the [runtime LICENSE](./cloudstream-runtime/LICENSE), [host LICENSE](./cloudstream-runtime-host/LICENSE), and [contract LICENSE](./cloudstream-runtime-contract/LICENSE).
