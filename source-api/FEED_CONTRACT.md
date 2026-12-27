# Reels Feed Contract

**Current version: 33** (`extensionLib` 12.0–33.0 accepted by the host; v18–v33 are
purely additive) ·
Owner module: [`:source-api`](build.gradle.kts) ·
API surface: [`AnimeFeedSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedSource.kt),
[`AnimeFeedLifecycleSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedLifecycleSource.kt),
[`AnimeCreatorFeedSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCreatorFeedSource.kt),
[`AnimeCreatorDisplaySource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCreatorDisplaySource.kt),
[`AnimeFeedPlaybackHeadersSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedPlaybackHeadersSource.kt),
[`AnimeReelsFeedbackSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeReelsFeedbackSource.kt),
[`AnimeFeedLoginSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedLoginSource.kt),
[`AnimeCustomFeedSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCustomFeedSource.kt),
[`CustomFeedRef`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/CustomFeedRef.kt),
[`CustomFeedDetail`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/CustomFeedDetail.kt),
[`FeedPage`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedPage.kt),
[`ShortVideoItem`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/ShortVideoItem.kt),
[`AnimeFeedWebLoginSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedWebLoginSource.kt),
[`AnimeFeedOriginScopedSessionSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedOriginScopedSessionSource.kt),
[`WebLoginCookie`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/WebLoginCookie.kt),
[`AnimeFeedMediaDescriptorSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedMediaDescriptorSource.kt),
[`FeedMediaDescriptor`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedMediaDescriptor.kt),
[`FeedMediaKind`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedMediaKind.kt),
[`AnimeFeedErrorClassifierSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedErrorClassifierSource.kt),
[`FeedError`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedError.kt),
[`AnimeFeedBrowseSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedBrowseSource.kt),
[`AnimeCategorizedSearchSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCategorizedSearchSource.kt),
[`FeedCategory`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedCategory.kt),
[`FeedCategoryPage`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedCategoryPage.kt),
[`SearchSuggestion`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/SearchSuggestion.kt),
[`SearchSuggestions`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/SearchSuggestions.kt),
[`AnimeCategoryFeedOrderSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCategoryFeedOrderSource.kt),
[`AnimeCategorySubscriptionSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeCategorySubscriptionSource.kt),
[`AnimeContentPreferencesSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeContentPreferencesSource.kt),
[`AnimeBlockedTagsSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeBlockedTagsSource.kt),
[`AnimeFeedLoginInstrumentationSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedLoginInstrumentationSource.kt),
[`AnimeFeedVideoResolverSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedVideoResolverSource.kt),
[`AnimeAlbumSearchSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeAlbumSearchSource.kt),
[`AnimeAlbumSearchOrderSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeAlbumSearchOrderSource.kt),
[`AlbumSearchOrder`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/AlbumSearchOrder.kt),
[`AnimeSearchHintsSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeSearchHintsSource.kt),
[`AnimeFeedAccountIdentitySource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedAccountIdentitySource.kt),
[`AnimeFeedReplaySource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedReplaySource.kt),
[`FeedReplayContext`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedReplayContext.kt),
[`FeedReplayItemResult`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedReplayItemResult.kt),
[`AnimeFeedRoundRobinSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedRoundRobinSource.kt),
[`FeedRoundRobin`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedRoundRobin.kt),
[`AnimeFeedVideoQualitySource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedVideoQualitySource.kt),
[`FeedVideoQuality`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedVideoQuality.kt),
[`AnimeFeedItemMetadataResolverSource`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/AnimeFeedItemMetadataResolverSource.kt),
[`FeedItemMetadataPatch`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/FeedItemMetadataPatch.kt),
[`ContentPreferenceOption`](src/commonMain/kotlin/eu/kanade/tachiyomi/animesource/model/ContentPreferenceOption.kt)

This document is the standalone reference for authors of short-video feed
(“Reels”) extensions. The Kotlin contracts live in `:source-api`; this file
explains the *protocol* rules that the signatures alone cannot express.
Whenever the contract classes change incompatibly, the host bumps
`AnimeExtensionLoader.LIB_VERSION_MAX`, and every feed plugin must be rebuilt
and reinstalled against the new `source-api`.

## Contract classes (`eu.kanade.tachiyomi.animesource`)

```kotlin
interface AnimeFeedSource : AnimeSource {
    val isFeedSource: Boolean            // default true — feed-source marker
    val supportsTags: Boolean            // default true; false => the host hides search UI
    fun getFilterList(): AnimeFilterList // default empty
    suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage
    suspend fun getSearchFeed(page: Int, cursor: String?, query: String, filters: AnimeFilterList): FeedPage
        = getFeed(page, cursor, filters)  // no search support? just don't override
}

data class FeedPage(
    val videos: List<ShortVideoItem>,
    val hasNextPage: Boolean,
    val nextCursor: String? = null,
)

interface AnimeCreatorFeedSource {
    suspend fun getCreatorFeed(creator: String, page: Int, cursor: String?): FeedPage
}

interface AnimeReelsFeedbackSource {
    suspend fun onVideoViewed(itemId: String, secondsWatched: Double, duration: Double)
    suspend fun onVideoLiked(itemId: String, liked: Boolean)
}
```

## Creator feeds (v18 capability interface)

`AnimeCreatorFeedSource` is an **optional capability**: a feed source that can also
serve one creator's own video feed. The host detects support with
`rawSource is AnimeCreatorFeedSource` (instanceof) and only then shows the creator
page, the follow button and the Following aggregation. Old plugins are untouched —
they simply don't opt in.

- The [sticky pagination protocol](#pagination-the-sticky-protocol-the-important-part)
  applies **per stream**: the creator page and each stream of the host's aggregated
  Following feed lock their own cursor independently.
- `creator` is exactly a `ShortVideoItem.author` value previously returned by this
  source; implementations must replay safely — the host retries failed pages with
  the identical `(page, cursor)` pair.
- A nonexistent/deleted creator should return an empty `FeedPage`, not throw.
- Implementing the capability means bumping `extensionLib` to 18.0.

## Creator display and playback headers (v30 additive capabilities)

```kotlin
interface AnimeCreatorDisplaySource {
    fun creatorDisplayName(creatorId: String): String?
}

interface AnimeFeedPlaybackHeadersSource {
    fun playbackHeaders(): Map<String, String>
}
```

Both interfaces are optional and have abstract methods, not new default members on an
existing interface. Implementing either requires `extensionLib` 30.0 so older hosts reject
the plugin before class loading; plugins declaring 12.0–29.0 remain accepted unchanged.
`ShortVideoItem` constructor and storage schema are unchanged.

- `ShortVideoItem.author` remains the opaque source-issued creator ID (for example, a
  canonical profile route or backend creator ID).
- The display method is a cheap local lookup only (no HTTP or blocking disk reads), returning
  null for unknown identities. Creator requests, routing, follows and new hidden-author rows
  always retain the original ID. Unknown legacy IDs remain stored: no migration/deletion
  or ambiguous alias guessing.
- For opted-in sources, old display-name hides also match the current cheap local label,
  preserving their former name-wide collision behavior without resolving names to routes.
  Canonical route hides remain exact-ID only. This compatibility check never writes rows.
- Playback headers are a fresh local snapshot of public `User-Agent`, `Origin`, `Referer`
  context after session/UA changes. The host accepts only those names and rejects CR/LF;
  never expose cookies, Authorization or session secrets to redirected media requests.
  Empty provider output is authoritative. An opted-in provider failure fails closed to an
  empty map, never raw HTTP credentials. Only sources without the capability keep their
  legacy `AnimeHttpSource.headers` behavior.

## View & like feedback (v18 capability interface)

`AnimeReelsFeedbackSource` is an **optional capability**: the source accepts
per-video signals so the remote service can adapt its recommendations to the
viewer's taste. The host detects support with `rawSource is AnimeReelsFeedbackSource`
(instanceof); sources without the interface are simply never asked for feedback,
and no default members are added to existing interfaces (same rule as creator feeds).

- `onVideoViewed` is called **once** when a clip is left (swiped away) or finishes:
  `secondsWatched` is the actual playback time, `duration` the full clip length
  (both seconds). A source that personalizes remotely pushes a "view" event here.
- `onVideoLiked` is called on every like/unlike toggle (`liked` reflects the new
  state). Whether unlike maps to a distinct remote action is up to the source.
- Both calls are fire-and-forget from the host's perspective: failures must be
  swallowed, never surfaced to the user or written into feed state.
- Implementing the capability does **not** change `LIB_VERSION` — it is additive
  and detected with instanceof only.

## Web login (v20 capability interface)

`AnimeFeedWebLoginSource` is an **optional capability** for services without password
credentials (email + one-time code, magic link, ...). Two cooperating paths: (1) the service's
own SPA runs in the host's WebView (`webLoginUrl()` = the web app) and the finished session is
lifted via `importWebSession(cookies, localStorage)`; (2) `webLoginUrl()` composes the source's
own OAuth2 authorize URL (PKCE + state) — the host intercepts only `isOwnLoginRedirect(url)`
state-matched redirects, skips loading them and calls `importWebRedirect(url, cookies)` (the
CookieManager dump taken at intercept time) so the SPA cannot consume the single-use code. The host retries the session import on every page-finished event
back on the service domain and on the dialog's explicit "Done" action; `false` keeps the WebView
open. Sources with this capability also implement `AnimeFeedLoginSource` for session state, and
the host never shows them the password dialog.

## Origin-scoped session import (v24 capability interface)

`AnimeFeedOriginScopedSessionSource` is an optional refinement of `AnimeFeedWebLoginSource`
for services that keep their session on more than one origin (web app + api host, or the same
host on two ports). The legacy dump is one merged `name → value` map, so same-named cookies
from different origins collapse there (last origin wins) and the source cannot tell which
value belongs to which service. Sources implementing this capability receive
`List<WebLoginCookie>` instead: each record carries `origin` (`scheme://host[:port]`, default
ports folded, path/query never included) next to `name`/`value`.

Host behavior: it checks `source is AnimeFeedOriginScopedSessionSource` at import time and
calls `importWebSessionScoped(cookies, localStorage)` / `importWebRedirectScoped(url, cookies)`
instead of the legacy methods. The dump origin set is the source's explicit
`extraSessionCookieOrigins` (contract v22) when supplied; otherwise the host seeds the start
origin plus its `api.` sibling (`www.` stripped) and grows the set with every page the WebView
visits. A source that implements only this capability but not `AnimeFeedWebLoginSource` is
never offered the web login; the unscoped methods must stay functional for hosts that predate
v24, because those hosts will call them.

Implementing the capability is additive: instanceof detection only, no `LIB_VERSION` bump,
and every member is abstract (no default members on existing interfaces, see the v22 note in
the evolution rules).

## Category browse (v20 capability interface)

`AnimeFeedBrowseSource` serves a public category directory (`getBrowseCategories`) and one
video feed per category (`getCategoryFeed`), both on the v17 sticky pagination protocol. The
host renders a category grid (preview image + name + count) and a per-category feed page.

## Categorized search (v20 capability interface)

`AnimeCategorizedSearchSource.getCategorizedSearch(query)` returns the search hits split into
niches/creators/tags sections with previews. The host renders them as tabs next to the flat
`getSearchFeed` stream; tapping a NICHE opens its category feed, a CREATOR the creator feed,
a TAG a plain search with the tag as query.

## Category subscriptions (v20 capability interface)

`AnimeCategorySubscriptionSource` exposes per-account category follows: the host shows a
follow/unfollow toggle on category feeds (mirroring the creator-follow toggle) and queries the
followed set via `getSubscribedCategoryIds`. Login-gated: logged-out sources answer with an
empty set / false.

## Content preferences (v20 capability interface)

`AnimeContentPreferencesSource` exposes the account's content-type toggles
(`getContentPreferences` / `setContentPreferences`) for services that shape the personalized
feed by per-account content preferences. Requires login; logged-out sources answer with an
empty list / false. The host renders them as a switch sheet from the account hub.

## Blocked tags (v20 capability interface)

`AnimeBlockedTagsSource` exposes the account's blocked-tag list (`getBlockedTags` /
`setBlockedTags`, replace-semantics). Login-gated; the host renders a tag editor sheet from
the account hub.

## Category feed ordering (v21 capability interface)

`AnimeCategoryFeedOrderSource` lets a browse-capable source expose source-defined category-feed
orders (niche hot/latest/top): the host renders `categoryFilters()` in the filter sheet while in
NICHE mode and passes the selected `AnimeFilterList` into the four-arg `getCategoryFeed`.
Instanceof-detected; sources without it keep the plain three-arg category feed and no filter
sheet in NICHE mode.

## Session instrumentation (v22 capability interface)

`AnimeFeedLoginInstrumentationSource` moves the service-specific WebView session scraping OUT of
the host: the source supplies its own idempotent `sessionInstrumentationJs()`, the extra
cookie origins it needs (`extraSessionCookieOrigins()`, e.g. `api.` siblings) and the origins to
purge on logout (`logoutCookieOrigins()`). The host evaluates the snippet before its generic
cookie/DOM-storage dump and hands the dump to `AnimeFeedWebLoginSource.importWebSession` exactly
as before. Sources without the capability keep the plain dump. Instanceof-detected, no default
members on existing interfaces; each answer is optional (null/empty = generic fallback).

## Video URL re-resolution (v22 capability interface)

`AnimeFeedVideoResolverSource.resolveVideoUrl(itemId, hd)` gives the host a fresh playable URL
for a stable item id, so saved favorites (CDN links captured at like-time) and the offline
playlist can recover when those links expire. The host calls it lazily per item, keeps the
stored URL on null/failure, and never surfaces resolver errors. Instanceof-detected; sources
without it keep storing and replaying the original URLs.

## Account identity for durable history (v26 capability interface)

`AnimeFeedAccountIdentitySource.accountScopeId(): String?` lets a source name the account it is
serving right now with a **stable, non-secret** identifier.

The host keeps the durable "already watched / deliberately skipped" summary and the candidate
inbox keyed by `(source, account scope, item id)`. It has no way to derive that scope on its own:
`loggedInAccount()` is a *display* label (it changes with the profile name and is reused by
different accounts), and a session token or cookie is a secret that must never be written into a
history table. So the host asks the source, and falls back to a source-scoped history when the
answer is `null`.

```kotlin
interface AnimeFeedAccountIdentitySource {
    fun accountScopeId(): String?
}
```

- Return the backend's **stable user id** (for example, a numeric account ID or the `id`
  field of the session). Anything that survives relogin, rename, app restart and reinstall of the
  plugin. Do not return an `@handle`, a phone number, an email, a token, a signed URL or a
  `createdAt` stamp.
- Return `null` when no identity is proven — signed out, client not ready, guest session, web
  session imported without an id. `null` is the correct answer, not `""`: an empty or fabricated
  value merges unrelated accounts into one history and makes "watched" items disappear for the
  next person who signs in.
- Must be cheap and synchronous (an in-memory field, not a network call), because the host calls
  it when the For You feed is opened and again on every committed interaction. Cache the id at
  login time and clear it on logout, together with the session.
- Instanceof-detected; sources without the capability keep a source-scoped history. Additive: no
  default members on existing interfaces, and pre-v26 hosts never ask.
- **`extensionLib` 26.0 for implementers.** A plugin that *implements* the interface links
  against it, so an older host would fail to load its class. Such a plugin must declare
  `tachiyomix.extensionLib = 26.0`, which is why the host's `LIB_VERSION_MAX` was raised to
  26.0 in that release. Raising the ceiling is non-breaking: every already-published plugin
  declares a version inside the supported range and keeps loading.

## Session continuity and replay (v27 capability interface)

`AnimeFeedReplaySource` is an optional capability that lets a source participate in the host's
persistent Reels queue. It extends `AnimeFeedAccountIdentitySource`, so the v26
`accountScopeId()` is still the account key, and adds three members:

```kotlin
interface AnimeFeedReplaySource : AnimeFeedAccountIdentitySource {
    val replayContextChanges: Flow<FeedReplayContext?>   // cold; null = signed out / invalidated
    suspend fun prepareReplay(): FeedReplayContext?
    suspend fun resolveReplayItem(
        itemId: String,
        expectedContext: FeedReplayContext,
        filters: AnimeFilterList,
    ): FeedReplayItemResult
}
```

`FeedReplayContext(accountId, continuityKey)` proves that a saved queue still belongs to the
backend session the user is on right now:

- `accountId` must equal the source's `accountScopeId()` answer.
- `continuityKey` is a stable, source-owned identifier for the backend session/configuration.
  It **must not** contain process ports, tokens, signed URLs, timestamps or epochs — the host
  only fingerprints a persisted queue with it. Change it when a source setting materially
  changes which items the backend can serve (for example, a hash of feed-shaping preferences),
  so a stale queue is not restored under a different configuration.

Host behavior (For You feed, unseen filter on, incognito off, source implements the capability):

1. `prepareReplay()` runs on IO when the feed opens. `null` means "no proven identity": the
   host keeps the ordinary network-first feed and persists nothing under a guessed key.
2. A non-null context restores the persisted queue without waiting for a fresh feed page: the
   host opens the saved session and eagerly rehydrates the active checkpoint plus a bounded
   window (at most six resolves); the remaining restored cards keep their stored metadata and
   resolve lazily when they become active. A `Deferred` answer never drops the resume target.
   The remote tail is fetched only after the restored window is shown.
3. While the session is live the host collects `replayContextChanges`. Any change, including
   `null`, invalidates the restored queue view; a new non-null context starts a fresh
   generation. The flow must be cold, must not perform native/network work on the collecting
   thread and may emit duplicates — the host compares by value.
4. `resolveReplayItem` rehydrates one saved candidate. It must echo the requested `itemId`,
   be safe to call repeatedly, and re-check the live context before answering (return
   `ContextChanged` when it no longer matches `expectedContext`). It runs on IO; bound each
   native/network step with a timeout and stay cancellation-cooperative.

`FeedReplayItemResult` tells the host what to do with the saved card:

| Result | Host action |
|---|---|
| `Available(item)` | Replace the stored card with the fresh URLs. `item.id` must equal the requested `itemId`; a mismatch is treated as `Deferred`. |
| `FilteredOut` | Skip the card while rebuilding the restored window; it is excluded by the source's current filters. |
| `Unavailable` | Mark the candidate unavailable and skip it while rebuilding the restored window. This is not a view and does not touch the watched summary. |
| `Deferred(retryAtEpochMillis)` | Keep the stored metadata card and retry when it becomes active; the candidate stays pending. Never conflate it with EOF or removal. |
| `ContextChanged` | Discard the answer; when the context flow reports a new context, the feed restarts under it. |

A thrown exception is logged and handled as `Deferred(null)`, so an item stays recoverable —
but an authoritative removal must be returned as `Unavailable`, not thrown.

Rules for the source:

- The replay path is **host-owned**: the source never persists its own seen/history state and
  never pre-filters saved items. It only rehydrates an item id (or gives one of the terminal
  verdicts above). Filtering by "watched" remains the host's job.
- Stored URLs are cache hints at most. The host treats `resolveReplayItem` as the authority
  for playable URLs and re-resolves before playback; never require a persisted secret or a
  process-local token to resolve an item.
- All members are abstract. Implementing the capability requires `extensionLib` 27.0;
  `LIB_VERSION_MAX` became 27.0 in that release, and older plugins inside `12.0..27.0` keep
  loading.

## Round-robin scanning (v28 capability interface)

`AnimeFeedRoundRobinSource` is an optional capability for feeds that rotate over many chats/sources
instead of one backend stream. It extends `AnimeFeedReplaySource`, so the v26 account scope and the
v27 replay-context checks stay in force; hosts detect it with
`rawSource is AnimeFeedRoundRobinSource` and keep the ordinary feed for every source without it.
All members are abstract, no default members are added to older interfaces, and the v28
request/result models are transport values — they are never stored as a whole in the database.

```kotlin
interface AnimeFeedRoundRobinSource : AnimeFeedReplaySource {
    fun isRoundRobinEnabled(filters: AnimeFilterList): Boolean
    suspend fun prepareRoundRobin(): FeedRoundRobinReadiness
    fun identifyRoundRobinItem(itemId: String): FeedRoundRobinIdentity?
    suspend fun getRoundRobinCatalog(
        expectedContext: FeedReplayContext,
        forceRefresh: Boolean,
    ): FeedRoundRobinCatalogResult
    suspend fun scanRoundRobinSource(request: FeedRoundRobinScanRequest): FeedRoundRobinScanResult
}
```

`FeedRoundRobinReadiness` has exactly three states:

- `SignedOut` — confirmed unauthorized: the source has no authorized session. This is not an
  empty feed, must not be reported as a chat `Unavailable`, and is not `Pending`. Only this
  state keeps the legacy unauthenticated web feed as the host fallback.
- `Pending(retryAtEpochMillis)` — identity or backend client is still resolving, not signed out.
  The host must not fall back to the legacy/web feed while pending; null lets the host use its
  default backoff.
- `Ready(context, storageKey)` — a scan may run. `context` is the ordinary v27
  `FeedReplayContext`; `storageKey` is a **separate** stable, non-secret identifier of the
  round-robin backend/format (for example, `rr-v1`) without the subscription list, ports, epochs
  or timestamps. It is independent from the mutable v27 context: it stays stable when the context
  changes, so two `Ready` values with different contexts can carry the same storage key.

Host keys: account scope is still `accountScopeId()`. The host derives its session context key with
the existing `ReelsSessionContext.computeContextKey` from the frozen filters/unseen set and uses
`storageKey + ':rr:1'` as the round-robin continuity key. The source checkpoint is bound to
`storageKey`, `accountId`, `sourceKey` and the filter fingerprint — never to the mutable v27
continuity key. When `replayContextChanges` emits, the host calls `prepareRoundRobin()` again on
IO: the same account/storage key refreshes the expected transport/replay context and the catalog
without resetting the round; a different account/storage key fences the old scan stream and opens
the new context safely.

`getRoundRobinCatalog` returns `Snapshot(catalog)`, `Deferred(retryAtEpochMillis)` or
`ContextChanged`. A 401 or any context loss is `ContextChanged` (readiness is redone), never a
provider-wide outage. `FeedRoundRobinCatalog` carries the context, a `revision`, `complete`, the
source list and an optional `retryAtEpochMillis`. Each `FeedRoundRobinSourceRef` has `key`, `title`,
`author`, `contentRevision`, `excluded` and `previousKeys` (former keys that still identify the same
chat).

Scans are bounded and per chat:

- `FeedRoundRobinScanRequest.maxCandidates` is always in `1..2`; with zero free slots the host does
  not call the scanner at all. A returned page contains at most that many candidates, every
  identity uses the requested `sourceKey`, item ids are non-empty and order keys are positive.
- `Page.checkpoint` is opaque and non-empty even when `historyExhausted` is true; later head checks
  pass it back. The same empty checkpoint without exhaustion or a retry window is a protocol stall,
  not a reason for a tight retry loop.
- `Deferred(reason, retryAtEpochMillis, providerWide)` uses `NETWORK`, `RATE_LIMIT`, `TIME_BUDGET`
  or `UPSTREAM_PENDING`. Backend-wide throttling (e.g. HTTP 420/429) should report `RATE_LIMIT`
  with `providerWide = true`; even a manual refresh must not cancel `retryAtEpochMillis`.
- `Unavailable` means this stream/channel cannot be scanned (deleted/left); it is not an outage of
  the whole provider. If an item disappears during the separate head recovery, drop that head from
  the cursor and continue scanning the stream.
- `ContextChanged` repeats the v27 rule: redo readiness instead of failing every stream.
  `InvalidCheckpoint` restarts that stream's scan from a fresh checkpoint.

Identity and content rules: `sourceKey` must be a stable backend stream/channel identifier (never a
mutable `@username`), `orderKey` must be a strictly comparable descending sequence key within that
stream, and `contentKey` should be a durable remote content/file identity when available (otherwise
null; never a process-local or ephemeral file ID). A null duration still follows the existing
`DurationRange` policy.

Implementing the capability requires `extensionLib` 28.0; `LIB_VERSION_MAX` became 28.0 in that
release, and older plugins inside `12.0..28.0` keep loading unchanged.

## Video quality (v29 capability interface)

`AnimeFeedVideoQualitySource` is an optional capability for feeds that can expose the real
renditions of one item. It extends `AnimeFeedReplaySource`, so the v26 account scope and the v27
readiness/replay context stay in force; hosts detect it with
`rawSource is AnimeFeedVideoQualitySource` and keep the legacy single-URL path for every source
without it. All members are abstract; existing model descriptors are unchanged.

```kotlin
interface AnimeFeedVideoQualitySource : AnimeFeedReplaySource {
    fun supportsVideoQuality(itemId: String): Boolean
    suspend fun getVideoQualities(itemId: String, expectedAccountId: String): FeedVideoQualitiesResult
    suspend fun resolveVideoQuality(
        itemId: String,
        variantId: String,
        expectedAccountId: String,
    ): FeedVideoQualityResult
}
```

`supportsVideoQuality` is a pure, non-suspending domain check (no IO/network/account lookup):
the host calls it before requiring a proven account. False keeps the legacy path and must not
wait for native readiness. `getVideoQualities` returns a catalog, not a playable binding:
`Available(itemId, accountId, variants)` echoes the request; `Retry`, `NeedsAuth`,
`ContextChanged`, `Unavailable` and `Unsupported` are distinct terminal states. `Available` never
means that a URL is already bound; the host resolves one variant separately.

`FeedVideoQualityVariant` has `id`, nullable `width`/`height`/`codec`/`sizeBytes`, and
`isSource`; exactly one catalog variant is the Source. `resolveVideoQuality` returns
`Available(itemId, accountId, variant, videoUrl, cacheIdentity)`; the variant id and cache
identity must match the requested selection so a stale response can be fenced.

Contract rules:

- Resolution is the shorter reported edge: 1080x1920 is 1080p. A missing requested exact
  resolution falls back to Source, never to a nearest resolution. Source is the message's main
  file, not a promise of a camera original or a fixed resolution.
- Unknown metadata is not absence: `sizeBytes = 0` is published as null; an empty remote
  `uniqueId` is an ephemeral byte identity, not a reason to hide a variant. A usable progressive
  file is required; HLS-only variants are not offered by this version.
- A quality URI must carry the exact confirmed size; approximate `expectedSize` is not an HTTP
  Content-Length. If the exact size cannot be proven, return `Retry`, not a fake successful body.
- `cacheIdentity` identifies bytes, never a requested label, token, port or signed URL. The host
  builds its q29 cache key from owner account/source + item id + this identity.
- The source must not read host preferences/history, must not decide what the user has watched,
  and must not change feed delivery/order. The capability is media-only.

Implementing the capability requires `extensionLib` 29.0; `LIB_VERSION_MAX` became 29.0 in that
release, and older plugins inside `12.0..29.0` keep loading unchanged.

## Feed lifecycle (v31 capability interface)

```kotlin
interface AnimeFeedLifecycleSource {
    fun onFeedActiveChanged(active: Boolean)
}
```

`AnimeFeedLifecycleSource` is an optional capability for stateful feed plugins (e.g. persistent
connection/session engines) so the host can notify them when the Reels surface becomes active
(`active = true`) or inactive/backgrounded (`active = false`). Implementations must be fast,
non-blocking, idempotent, and safe to call from any thread.

Implementing the capability requires `extensionLib` 31.0; `LIB_VERSION_MAX` became 31.0 in that
release, and older plugins inside `12.0..30.0` keep loading unchanged.

## Album search ordering (v32 capability interface)

```kotlin
interface AnimeAlbumSearchOrderSource {
    fun albumSearchOrders(): List<AlbumSearchOrder>
    suspend fun searchAlbumsWithOrder(
        query: String,
        page: Int,
        cursor: String?,
        orderId: String?,
    ): FeedCategoryPage
}
```

`AnimeAlbumSearchOrderSource` lets an album-search source expose source-defined sort modes
(`AlbumSearchOrder(id, label)`, first item = default). The host detects it via `instanceof`,
renders inline order chips below the search bar in Reels Albums Discover / search, and passes the
selected `orderId` into `searchAlbumsWithOrder`. Sources without it keep using
`AnimeAlbumSearchSource.searchAlbums` untouched.

Implementing the capability requires `extensionLib` 32.0; `LIB_VERSION_MAX` became 32.0 in that
release, and older plugins inside `12.0..31.0` keep loading unchanged.

## Viewport-driven item metadata resolution (v33 capability interface)

```kotlin
interface AnimeFeedItemMetadataResolverSource {
    suspend fun resolveItemMetadata(itemIds: List<String>): Map<String, FeedItemMetadataPatch>
}
```

`AnimeFeedItemMetadataResolverSource` is an optional capability for sources that emit bulk
placeholder items (for example, listing pages that only carry a shared cover and omit per-clip
posters or durations). The host calls `resolveItemMetadata` with small batches of currently visible
item IDs and applies non-null fields from `FeedItemMetadataPatch` (`posterUrl`,
`posterUrlVertical`, `durationSec`, `title`, `viewsCount`) without forcing full stream resolution.

- Implementations SHOULD group requested IDs by their backing container (e.g. album page) so one
  request enriches all sibling items at once, and MAY return patches for sibling IDs from the same
  fetched container.
- Throwing on rate limits (HTTP 429) is permitted so the host can back off cleanly.
- Implementing the capability requires `extensionLib` 33.0; `LIB_VERSION_MAX` is 33.0, and older
  plugins inside `12.0..32.0` keep loading unchanged.

## Delivery is not consumption (what a feed source must NOT infer)

The For You feed is "unseen items only": the host remembers what the user actually watched or
deliberately skipped and never serves it again, while keeping everything that was merely *loaded*
recoverable across restarts. That split only works if the source stays a content / continuation /
resolver source and does not build a second opinion about what the user did.

Hard rules for feed sources:

- **Never treat delivery as a view.** A `DownloadFile`, an HTTP `Range` request against your
  proxy, a prefetch/warm-up call, a poster fetch, a decode or a thumbnail read is *transport*, not
  a view. The host is the only authority on views (it has the player, the foreground state and the
  elapsed-time clock); a source that reports "viewed" from the proxy will mark items consumed
  during scrolling and make them vanish from For You forever.
- **Never persist a consumption history.** No "watched" table, no LRU of seen ids, no
  `SharedPreferences` "seen" set. The host already has one durable summary; a second one goes
  stale on the next reset, contradicts the first after an account switch, and cannot be filtered
  in the same batch query as the feed.
- **Replay caches are not history.** `FeedSessionStore`-style replay maps exist so a retried page
  returns the *same* items; they have a TTL and are allowed to die. When they do, **restart your
  own scan session and return a fresh continuation token** — the host dedupes by `id` and hides
  what the user already watched, so re-delivering the head is safe and keeps the feed alive. If
  you cannot rescan, return a terminal page, or `FeedError.ExpiredCursor` for v25 classifiers.
  What you must never do is restart the scan from the head **under the same page number**: that
  replays already-delivered items as if they were new and looks like a duplicate seam.
- **`hasNextPage = false` must mean "the backend is exhausted".** The host spends a *bounded*
  refill budget per generation (a handful of extra pages) to fill a For You page after filtering
  consumed items. If an empty in-memory cache or a cold client session reports EOF, the host
  believes it, stops, and shows "nothing new" — the user sees an empty feed while the account is
  full of unwatched videos. Return `hasNextPage = true` whenever a continuation token still
  exists, even if the next page will need a fresh scan.
- **Keep `id` stable and delivery-independent.** For You relies on `ShortVideoItem.id` to match a
  page against the durable summary. The same backend item must produce the same id when it arrives
  through a fresh scan, a replayed page, a creator feed or a resolver call. Do not fold a cursor,
  a timestamp or a quality variant into the id.
- **Do not pre-filter.** The source returns everything its backend considers a candidate. Filtering
  by "seen" belongs to the host, which knows the account scope, the current generation and the
  user's incognito/offline switches. A source that hides items itself cannot be overridden by
  "show watched" or by a history reset.

## Pagination: the sticky protocol (the important part)

Two modes. The mode is locked by the **host** for the whole feed *generation*
(a generation = everything up to the next search / filter change / source
switch / reset):

| Host sends | Source returns | Host action |
|---|---|---|
| `cursor = null` (page-int mode) | `nextCursor = null` | stays in page-int mode; `page` is authoritative |
| `cursor = null` | `nextCursor = "T"` | **locks cursor mode**; the next request is `page+1, cursor = "T"` |
| `cursor = "T"` (cursor mode) | `nextCursor = "T2"` | continues with `page+1, cursor = "T2"` |
| `cursor = "T"` | `nextCursor = null` and `hasNextPage = true` | **protocol violation**: WARN log, pagination stops, the feed stays usable |
| anything | `hasNextPage = false` | terminal, always authoritative |

Rules for sources:

- Page-int APIs (classic pagers): ignore `cursor`, always return
  `nextCursor = null`.
- Cursor APIs (token-based streams): ignore `page` (it arrives as a hint only and
  resets to 1 per generation); live on tokens. **Once you have entered cursor
  mode, do not return null until the token stream is truly finished.**
- `page` arrives 1-based and resets to 1 on every generation reset
  (search/filter/source switch) — `cursor` is `null` in that first request,
  even if the previous generation was cursor-based.
- **Opaque cursors expire.** A cursor the source can no longer resolve (TTL,
  LRU eviction, logout, account/source-set change) must **not** be silently
  restarted from the head under the same `page` number. Return a terminal page
  (`hasNextPage = false`, `nextCursor = null`); the next generation starts with
  `cursor = null`. `FeedPage` has no error channel: throwing a plain exception
  makes the host treat it as a transient failure and retry the same dead cursor
  on every scroll (there is no per-cursor backoff). Sources implementing the
  [typed error classifier](#typed-feed-errors-v25-capability-interface) may
  instead throw `FeedError.ExpiredCursor`: the host then stops the append
  silently and waits for a manual refresh.
- The host dedupes by `ShortVideoItem.id` across pages (first occurrence
  wins), so seam duplicates from cursor APIs are safe — but `id` values must
  be stable between requests.

## Video: `ShortVideoItem` (URL semantics changed in v17!)

- `videoUrl: String` — the **playable base URL** (lowest/only quality
  variant). Required; the only exception is a source opting into lazy signing
  through the v25 [media descriptor](#media-descriptor-v25-capability-interface)
  (`lazyResolution = true` + `AnimeFeedVideoResolverSource`), which may return a
  blank string and let the host sign the URL just in time.
- `videoUrlHd: String?` — an optional **upgrade**. Strictly better than the
  base, or null. Never invert the two.
- With HD on, the host plays `videoUrlHd ?: videoUrl`; with HD off it always
  plays `videoUrl`. Single-URL source: `videoUrl = url, videoUrlHd = null`.
  Lazy HD: a failed `resolveVideoUrl(id, hd = true)` may retry the base variant
  when the descriptor leaves `hdFallback = true`.
- `posterUrlVertical` — vertical poster if available (ideal for the feed).
- Temporary CDN links: always set `webUrl` (the watch page) — sharing uses it.

## Media descriptor (v25 capability interface)

`AnimeFeedMediaDescriptorSource.mediaDescriptor(item): FeedMediaDescriptor` is an optional
per-item contract for the media semantics `ShortVideoItem` cannot express:

| Field | Default | Host behavior |
|---|---|---|
| `kind` | `null` | `STILL` renders the URL as an image even without an image extension (signed/opaque photo URLs); `VIDEO` suppresses extension sniffing; `null` keeps the legacy URL-based guess. |
| `lazyResolution` | `true` | A blank `videoUrl` is signed through `AnimeFeedVideoResolverSource`. `false` makes a blank URL a terminal playback error instead of an endless poster/spinner (no resolver, no retry loop). |
| `hdFallback` | `true` | A failed HD resolution retries the base variant (`resolveVideoUrl(id, hd = false)`). A present base `videoUrl` is always preferred over HD already. |
| `offlineSupported` | `true` | `false` refuses downloads for the item; removing an existing copy still works. |

Instanceof-detected, no default members on existing interfaces; the host falls back to the
legacy rules when the capability is absent, and the `ShortVideoItem` constructor is unchanged.
`mediaDescriptor` must be cheap and side-effect free — it may run for preloaded pages.

## Typed feed errors (v25 capability interface)

`AnimeFeedErrorClassifierSource.classifyFeedError(error): FeedError?` lets a source classify
its own failures instead of relying on the host's error-text matching. Returning `null` means
"no verdict" and the host keeps its legacy 401/403 and 429/Retry-After heuristics; a throwing
classifier is logged and treated as `null`.

| Verdict | Host action |
|---|---|
| `ExpiredCursor` | Append: pagination stops silently, the dead cursor is never retried; refresh starts a fresh generation. Reset load: surfaced as a regular terminal error. |
| `AuthRequired` | The host starts its web-login session bootstrap (web-login-capable sources) even when the message has no status-like text. |
| `RateLimited(retryAtEpochMillis)` | The host hides the automatic retry until the given wall-clock time (null = its default backoff) and still caps consecutive automatic retries. |
| `Transient` | Surfaced to the user; no bootstrap and no automatic backoff. |
| `Terminal` | Surfaced to the user; **no** bootstrap and **no** automatic retry, even if the message contains `401`, `403` or `429`. |

Instanceof-detected, no default members on existing interfaces. A classifier verdict
overrides text heuristics; return `null` when unsure.

## Evolution rules (discipline)

1. Any change to signatures/constructors of the contract classes is **breaking**
   for already-built plugin APKs (Kotlin default parameters do not save you —
   the JVM descriptor changes). Such changes happen **only with an
   extensionLib bump** and a synchronized rebuild of every plugin.
2. After public sources exist, **any** new field on a contract data class is
   breaking (old constructor/copy descriptors disappear; defaults do not
   help). Extend via `Map`-valued fields inside existing data, or wait for a
   planned version bump.
3. Never repurpose a field's semantics while keeping its number/type (lesson:
   the v16→v17 hd/sd inversion shipped together with a version bump and a
   recreate-table DB migration).
4. Extend capabilities **only** via new marker-style interfaces checked with
   `instanceof` (like `AnimeCreatorFeedSource` in v18) — never by adding default
   members to existing interfaces. Kotlin interface default methods are not
   binary-safe for plugin classes compiled without `-Xjvm-default=all`: a missing
   bridge becomes `AbstractMethodError` on the old plugin at runtime (same class
   of incident as the v17 `ShortVideoItem` break). This is the established Mihon
   pattern (`is CatalogueSource`, `isStub`).
   The same binary logic applies to default members on a **new** interface (v22
   `AnimeFeedLoginInstrumentationSource` ships two): they are safe only while
   host and plugin repos compile in the same jvm-default mode (both currently
   emit `DefaultImpls`). A plugin built with `-Xjvm-default=all` that does not
   override such a member would hit `AbstractMethodError` against a
   `DefaultImpls`-mode API jar. Rule of thumb for plugin authors: **override
   every member of every capability interface you implement**,
   and for API authors: prefer abstract members; defaults on new interfaces are
   a conscious, documented exception.

## Rebuilding a plugin against a new API (the chain)

```powershell
# in the app repository:
./gradlew :source-api:bundleAndroidMainClassesToCompileJar --no-daemon
# copy source-api/build/intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar
# into your extension project's libs/source-api.jar
# in the plugin: update override signatures, extensionLib in AndroidManifest, versionCode++
# then assemble the plugin APK:
./gradlew :src:all:<plugin>:assembleDebug --no-daemon
```

## Source skeleton

```kotlin
class MyFeed : AnimeFeedSource {
    override val id = 123L
    override val name = "My Feed"
    override val lang = "all"

    override suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage {
        val token = cursor ?: bootstrapToken()          // cursor mode
        val resp = api.fetch(token)                     // page is a hint, ignored
        return FeedPage(
            videos = resp.items.map {
                ShortVideoItem(
                    id = it.stableId,
                    videoUrl = it.lowBitrateUrl,
                    videoUrlHd = it.topUrl.takeIf { t -> t != it.lowBitrateUrl },
                    posterUrl = it.thumb,
                    webUrl = it.pageUrl,
                    durationSec = it.seconds,
                    hasAudio = it.audio,
                    tags = it.tags,
                )
            },
            hasNextPage = resp.hasMore,
            nextCursor = resp.nextToken,                // null => host stops once in cursor mode
        )
    }
    // getSearchFeed is not overridden: the default delegates to getFeed
    // (supportsTags = false => the host hides the search UI)
}
```

## Version history

| Version | Change |
|---|---|
| 33 | Optional capability `AnimeFeedItemMetadataResolverSource.resolveItemMetadata(itemIds: List<String>): Map<String, FeedItemMetadataPatch>` plus model `FeedItemMetadataPatch` (`posterUrl`, `posterUrlVertical`, `durationSec`, `title`, `viewsCount`): viewport-driven lazy metadata enrichment for sources that emit bulk placeholder items with shared album covers and missing durations. Implementations SHOULD group IDs by backing container so one request enriches all sibling items. Implementing requires `extensionLib` 33.0; `LIB_VERSION_MAX` becomes 33.0, while older plugins inside `12.0..32.0` keep loading. |
| 32 | Optional capability `AnimeAlbumSearchOrderSource` (`albumSearchOrders`, `searchAlbumsWithOrder`) plus model `AlbumSearchOrder`: inline source-defined album search/browse ordering rendered directly in Reels feed search and Albums Discover. Implementing requires `extensionLib` 32.0; `LIB_VERSION_MAX` becomes 32.0, while older plugins inside `12.0..31.0` keep loading. |
| 31 | Optional capability `AnimeFeedLifecycleSource.onFeedActiveChanged(active: Boolean)`: allows stateful feed plugins (e.g. persistent connection/session engines) to suspend background networking and periodic maintenance while Reels is hidden or backgrounded, and resume cleanly when active again. Abstract member, no default methods on existing interfaces. Implementing requires `extensionLib` 31.0; `LIB_VERSION_MAX` becomes 31.0, while older plugins inside `12.0..30.0` keep loading. |
| 30 | Optional capabilities `AnimeCreatorDisplaySource.creatorDisplayName(creatorId: String): String?` (cheap local display-name lookup for opaque creator IDs) and `AnimeFeedPlaybackHeadersSource.playbackHeaders(): Map<String, String>` (fresh public `User-Agent`/`Origin`/`Referer` snapshot without credentials). All members abstract; implementing requires `extensionLib` 30.0; `LIB_VERSION_MAX` becomes 30.0, while older plugins inside `12.0..29.0` keep loading. |
| 29 | Optional capability `AnimeFeedVideoQualitySource` (`supportsVideoQuality`, `getVideoQualities`, `resolveVideoQuality`): real per-item rendition catalogs and one resolved playback binding, with Source/exact-resolution semantics and byte cache identity. Models `FeedVideoQualityVariant`, `FeedVideoQualitiesResult` (`Available`/`Retry`/`NeedsAuth`/`ContextChanged`/`Unavailable`/`Unsupported`) and `FeedVideoQualityResult`. All members abstract; the v27/v28 descriptors and old models are unchanged. Implementing requires `extensionLib` 29.0; `LIB_VERSION_MAX` becomes 29.0, while older plugins inside `12.0..28.0` keep loading. |
| 28 | Optional capability `AnimeFeedRoundRobinSource` (`isRoundRobinEnabled`, `prepareRoundRobin`, `identifyRoundRobinItem`, `getRoundRobinCatalog`, `scanRoundRobinSource`): per-chat round-robin scanning with a stable `storageKey` independent from the mutable v27 replay context and bounded 1..2 candidate scans. Models `FeedRoundRobinReadiness` (`SignedOut`/`Pending`/`Ready`), `FeedRoundRobinIdentity`, `FeedRoundRobinSourceRef`, `FeedRoundRobinCatalog`, `FeedRoundRobinCatalogResult`, `FeedRoundRobinCandidate`, `FeedRoundRobinScanRequest`, `FeedRoundRobinDeferral`, `FeedRoundRobinScanResult`. All members abstract, no default members added to existing interfaces; the v27 interfaces and model descriptors are unchanged. Implementing requires `extensionLib` 28.0; `LIB_VERSION_MAX` becomes 28.0, while older plugins inside `12.0..27.0` keep loading. |
| 27 | Optional capability `AnimeFeedReplaySource` (`replayContextChanges: Flow<FeedReplayContext?>`, `prepareReplay()`, `resolveReplayItem(itemId, expectedContext, filters)`): session continuity and safe item rehydration without process tokens. Models `FeedReplayContext` (accountId, continuityKey) and `FeedReplayItemResult` (`Available`, `FilteredOut`, `Unavailable`, `Deferred`, `ContextChanged`). All members abstract, no default methods on existing interfaces. `LIB_VERSION_MAX` becomes 27.0; older plugins stay inside `12.0..27.0` and keep loading. |
| 26 | Optional capability `AnimeFeedAccountIdentitySource.accountScopeId()`: a stable, non-secret account id so the host can key its durable watched/skipped summary per account instead of per source (display labels and session tokens are explicitly rejected). `null` = unproven identity → source-scoped history. Also documents the host-side For You rules a source must not violate: delivery (proxy `Range`, `DownloadFile`, prefetch, decode) is never a view, replay caches are not history, an empty cache is not EOF, `id` must be delivery-independent, and the source never pre-filters seen items. Instanceof-detected, no default members, existing constructors unchanged. A plugin that implements it declares `extensionLib` 26.0 and the host's `LIB_VERSION_MAX` becomes 26.0 (older plugins stay inside `12.0..26.0` and keep loading). |
| 25 | Optional capabilities `AnimeFeedMediaDescriptorSource` (per-item `FeedMediaDescriptor`: media kind, lazy-resolution permission, HD fallback, offline support) and `AnimeFeedErrorClassifierSource` (typed `FeedError` verdicts: `ExpiredCursor`, `AuthRequired`, `RateLimited(retryAtEpochMillis)`, `Transient`, `Terminal`). Both instanceof-detected, no default members, existing constructors unchanged; `null` verdicts and absent capabilities keep the legacy host behavior. Additive: `LIB_VERSION_MAX` stays at 23.0. |
| 24 | Optional capability `AnimeFeedOriginScopedSessionSource` (`importWebSessionScoped` / `importWebRedirectScoped`) plus model `WebLoginCookie`: origin-scoped session import that preserves same-named cookies from multiple origins and non-default ports. Instanceof-detected, no default members; the legacy `Map<String, String>` methods remain the fallback for pre-v24 hosts. Additive: `LIB_VERSION_MAX` stays at 23.0. |
| 23 | Optional capability `AnimeAlbumSearchSource.searchAlbums(query, page, cursor): FeedCategoryPage` — paginated album-oriented search; the host renders album cards (open / save to collection / long-press content preview) instead of the flat video feed when present. Instanceof-detected, no default members added to existing interfaces. Additive: existing feed plugins keep their pre-v23 search; `LIB_VERSION_MAX` → 23.0 as the discipline stamp. |
| 22 | Optional capability `AnimeFeedLoginInstrumentationSource` (source-supplied session instrumentation JS + extra dump origins + logout purge origins) and `AnimeFeedVideoResolverSource` (stable-id → playable URL re-resolution for favorites). Both instanceof-detected, no default members added to existing interfaces. Additive: existing feed plugins keep working; `LIB_VERSION_MAX` → 22.0 as the discipline stamp. |
| 21 | Optional capability `AnimeCategoryFeedOrderSource` (`categoryFilters()` + four-arg `getCategoryFeed`): source-defined category-feed orders rendered by the host in NICHE mode. Instanceof-detected, no default members added to existing interfaces. Additive: existing feed plugins keep working; `LIB_VERSION_MAX` → 21.0 as the discipline stamp. |
| 20 | Optional capabilities `AnimeFeedWebLoginSource` (hosted web login via WebView session import), `AnimeFeedBrowseSource` (category directory + per-category feeds) and `AnimeCategorizedSearchSource` (sectioned search hits with previews), plus models `FeedCategory`/`FeedCategoryPage`/`SearchSuggestion`/`SearchSuggestions`. All instanceof-detected, no default members added to existing interfaces. Additive: existing feed plugins keep working; `LIB_VERSION_MAX` → 20.0 as the discipline stamp. |
| 19+ | v19 addendum: optional search-hints capability `AnimeSearchHintsSource.getSearchHints()` (instanceof-detected, no default members added to existing interfaces); the host renders the returned tags as chips in the reels search bar. Additive: `LIB_VERSION` untouched, existing feed plugins keep working. |
| 19 | Optional feed-source login capability `AnimeFeedLoginSource` (`login`/`isLoggedIn`/`loggedInAccount`/`logout`) and custom-feed capability `AnimeCustomFeedSource` (`getCustomFeeds`/`getCustomFeed`/`getCustomFeedTags`/`getCustomFeedDetail`/`createCustomFeed`/`updateCustomFeed`/`deleteCustomFeed`, plus `CustomFeedRef`/`CustomFeedDetail`). Both instanceof-detected, no default members added to existing interfaces. Additive: existing feed plugins keep working; `LIB_VERSION_MAX` → 19.0 as the discipline stamp. |
| 18 | Optional creator-feed capability: `AnimeCreatorFeedSource.getCreatorFeed(creator, page, cursor)` and optional feedback capability `AnimeReelsFeedbackSource` (both instanceof-detected, no default members added to existing interfaces). Additive: existing feed plugins keep working; `LIB_VERSION_MAX` → 18.0 as the discipline stamp. |
| 17 | Sticky cursor pagination (`FeedPage.nextCursor`, `cursor` parameters), `getSearchFeed` default, URL semantics flip (`videoUrl` base + optional `videoUrlHd`). Breaking: all feed plugins rebuild. |
| ≤16 | Initial feed contract (page-int pagination, `videoUrlHd` required). |
