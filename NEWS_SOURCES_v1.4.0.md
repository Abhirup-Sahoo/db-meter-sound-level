# Global Sound News – Sources & Attribution (`v1.4.0`)

Global Sound News fetches publicly accessible, API-key-free RSS 2.0 and Atom 1.0 feeds over HTTPS (`SoundNewsRepository.kt`, `RssFeedParser.kt`). The feature stores only headlines, timestamps, canonical URLs, source/region attribution, and brief sanitized abstracts (`<= 240` characters) while linking users directly to original publisher websites.

---

## Verified Public Feed Registry (`SoundNewsSourceRegistry.kt`)

All endpoints below were tested directly over HTTPS (`HTTP 200 OK`, valid XML RSS/Atom responses):

| Source ID | Source Name | Organization | Feed URL | Region | Default Category | Topic Filter |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `sciencedaily_acoustics` | ScienceDaily Acoustics | ScienceDaily | `https://www.sciencedaily.com/rss/matter_energy/acoustics.xml` | Global | Acoustic Research | Off (dedicated acoustics) |
| `sciencedaily_hearing` | ScienceDaily Hearing & Exposure | ScienceDaily | `https://www.sciencedaily.com/rss/health_medicine/hearing_loss.xml` | Global | Public Health & Noise Exposure | Off (dedicated hearing) |
| `physorg_acoustics` | Phys.org Acoustics | Science X / Phys.org | `https://phys.org/rss-feed/physics-news/acoustics/` | Global | Acoustic Research | **On** (filters out general physics) |
| `acoustics_today` | Acoustics Today | Acoustical Society of America | `https://acousticstoday.org/feed/` | Global | Environmental Sound | Off (dedicated acoustics) |
| `asa_news` | Acoustical Society of America | Acoustical Society of America | `https://acousticalsociety.org/feed/` | United States / Global | Sound Technology | Off (dedicated acoustics) |
| `nature_acoustics` | Nature Acoustics | Nature Portfolio | `https://www.nature.com/subjects/acoustics.rss` | Global | Acoustic Research | Off (dedicated acoustics) |
| `mix_online` | Mix Audio Technology | Mix | `https://www.mixonline.com/feed` | Global | Audio Innovation | Off (audio tech/production) |
| `eea_news` | European Environment Agency | EEA | `https://www.eea.europa.eu/en/newsroom/news/rss.xml` | Europe | Government Environmental Reports | **On** (noise/sound/acoustic filter) |
| `who_news` | World Health Organization | WHO | `https://www.who.int/rss-feeds/news-english.xml` | Global | Public Health & Noise Exposure | **On** (noise/sound/hearing filter) |
| `cdc_public_health` | CDC Public Health Releases | CDC | `https://tools.cdc.gov/api/v2/resources/media/132608.rss` | United States | Government Environmental Reports | **On** (noise/sound/hearing filter) |

---

## Rejected Candidate Endpoints During Verification

The following candidate URLs failed live verification (`404`, `405`, or non-XML HTML) and were **excluded** from the registry:
- `https://www.unep.org/news-and-stories/rss.xml` (`HTTP 404`)
- `https://www.unep.org/rss.xml` (`HTTP 404`)
- `https://blogs.cdc.gov/niosh-science-blog/feed/` (`text/html`, not RSS)
- `https://www.soundonsound.com/news/feed` (`text/html`, not RSS)
- `https://www.epa.gov/newsreleases/search/rss` (`HTTP 405`)
- `https://www.sciencedaily.com/rss/computers_math/sound_technology.xml` (`HTTP 404`)
- `https://audioxpress.com/rss/all` (`HTTP 404`)

---

## Caching, Privacy & Copyright Hygiene

- **Offline Caching:** Cached in app-private `sound_news_cache.json` (`NewsCacheManager.kt`, 6-hour TTL, atomic write, max 120 articles). Stale cache remains readable offline with an explicit `"Offline / cached stories"` banner. If offline with empty cache, zero placeholder/fake news is shown.
- **Background Refresh:** WorkManager `NewsRefreshWorker` runs at most every **12 hours** (`ExistingPeriodicWorkPolicy.KEEP`, `NetworkType.CONNECTED`, battery-not-low constraint).
- **Privacy:** Zero location permissions, zero microphone usage, zero account logins, zero analytics SDKs, and URL tracking params (`utm_*`, `fbclid`, `gclid`) are stripped on canonicalization.
