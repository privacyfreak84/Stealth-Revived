# Local Reddit transport

The app fetches Reddit data directly. It does not depend on a public Redlib or Teddit instance.

The local adapter now prefers Reddit's persisted Android GraphQL operations for the broken or unreliable paths:
- Post, subreddit and people search use SearchPosts, SearchCommunities and SearchPeople.
- Subreddit listings use SubredditFeedElements.
- Post metadata uses /by_id/t3_<id>.json, while comments use the Android PostComments operation on gql-fed.reddit.com.
- GraphQL feed and search pages are enriched with one `/by_id/t3_a,t3_b,….json` request per page, which swaps in Reddit's full post data (gallery items, previews, video, crossposts). If that request fails, the GraphQL `gallery`, `media.still` and `media.streaming` fields are converted instead, so galleries still show every image.
- The GraphQL feed applies the logged-out session's mature-content filter. With **Show NSFW content** on, feeds and searches try their REST endpoints first (`/r/<names>/<sort>.json`, `/search.json` with `include_over_18=on`) and fall back to GraphQL. Reddit's anonymous `SearchPosts` operation still suppresses NSFW posts despite its filter, and REST global post search is blocked for this OAuth client. Post search therefore supplements the first page with posts from up to three matching NSFW communities returned by community search. Those extra posts are deduplicated and capped at 25; later pages retain the regular search cursor and never mix in community-feed cursors. Multireddit names are joined with `%2B`, not a literal `+`, as upstream's `RedditPathInterceptor` does.
- When a REST request fails and the app falls back to GraphQL, the reason is appended to `Android/data/<app id>/files/diagnostics.log`, so NSFW problems can be reported without adb.
- Comment continuation cursors are adapted to Stealth's existing MoreChild model, preserving the app's current load-more UI. Comment bodies are rendered from Reddit's `content.richtext` RTJSON document (with Markdown fallback), rather than looking for the absent `content.html` field. Inline comment images are preserved as image spans and loaded by the app's existing Coil pipeline; Coil's configured GIF decoder allows animated GIFs to play directly in the comment body.
- Transient network errors, HTTP 429 and HTTP 5xx responses get a bounded retry. The older JSON source remains a fallback for operation drift and other endpoints. The post-list paging boundary also converts unexpected transport/parser exceptions into a recoverable Paging error state (while preserving coroutine cancellation), rather than allowing an exception to escape and crash the search screen. Community search colours are restricted to Android-compatible hex values before entering the legacy subreddit mapper, which uses `Color.parseColor()`.

Operation hashes are based on the public Android operation catalogue at https://github.com/Amqx/reddit-gql, checked 2026-11-10. Reddit's persisted operations are undocumented implementation details and can change without notice. The comment conversion is implemented in this project; Redlib PR https://github.com/redlib-org/redlib/pull/603 was used as a protocol reference. No Redlib Rust source is embedded.

The token flow uses Reddit's unofficial Android app-only OAuth endpoint and sends an installation identifier to Reddit. Reddit may change or revoke these endpoints, operation hashes or required headers. This remains account-free and read-only; it does not add login, voting, posting or messaging. Reddit, CDN and media hosts are still contacted. CI verifies compilation and local path tests, not live availability on every network.

The pinned Stealth Android codebase is GPLv3. Redlib is a separate AGPL-3.0-only project and is not copied into the APK.
