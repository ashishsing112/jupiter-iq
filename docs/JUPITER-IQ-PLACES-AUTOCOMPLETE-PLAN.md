# Plan: destination suggestions on Navigate (Google Places autocomplete)

Status: **planned, not built** (agreed with the rider on 10 December 2026).  
Blocked on: the rider creating a Google Places API key (steps below). The history and Maps-search parts need no key and can be built first.

## Why

Navigate's search box has no suggestions. The rider wants suggestions that match Google Maps. Options considered:

- **Google Places autocomplete (chosen):** official, exact Google data, needs a key with billing; the free tier covers one rider.
- **Hand-off to Google Maps' own search:** free and exact. Kept as the always-available fallback row.
- **OpenStreetMap or Mappls search:** not Google's data.
- **Google web search suggestions or scraping Maps:** rejected. It is against Google's terms, breaks without warning, is blocked by bot checks, and would put publishing at risk.

## Key setup (done by the rider, never by the app or Claude)

1. Google Cloud Console → **Places API (New)** → **Enable**, and link billing when asked. Consider a separate "Jupiter IQ" project rather than an existing one.
2. **APIs & Services → Credentials → Create credentials → API key.**
3. Restrict the key:
   - **Android apps:** package `com.jupiteriq.app`, SHA-1 `2B:E2:79:59:4A:08:B3:89:5B:41:98:6B:5F:78:29:87:4C:96:0E:0E` (the app's signing certificate; public);
   - **API restrictions:** only Places API (New).
4. **Quotas:** cap autocomplete requests at about **300 a day**. Optionally add a billing budget alert (for example ₹100).
5. Add `places.apiKey=…` to `local.properties`. It is git-ignored: the key must never reach the public repository, and must not be pasted into chat.

## How it will be built

1. **Key plumbing:**
   - the build reads `places.apiKey` from `local.properties` into the app at build time; without a key the Google part is off;
   - requests send `X-Android-Package` and `X-Android-Cert` (the SHA-1 without colons), which the Android-app key restriction requires, so the key is useless outside Jupiter IQ.
2. **`PlaceSearchPolicy`** (pure, unit-tested) decides per typed text, in order:
   1. fewer than **4 characters** → no request;
   2. **matches history** → show history, no request;
   3. **same text already answered today** → cached result, no request;
   4. **50 requests already today** (counter stored, reset at midnight) → history and the Maps row only;
   5. **offline** → no request;
   6. otherwise → ask Google.
3. **`PlacesSearch`:**
   - one background `POST https://places.googleapis.com/v1/places:autocomplete` with the input, `includedRegionCodes: ["in"]`, and a location bias of a ~30 km circle around the phone's last known location;
   - keeps each suggestion's main text, secondary text and place ID;
   - unit-tested against a sample reply.
4. **Debounce:** each keystroke restarts a **0.5 s** timer; the request goes out only after typing pauses.
5. **Suggestion list under the box:** history matches first; then Google suggestions (name, with area beneath); always last, **"Search '…' in Google Maps"**.
6. **Taps:**
   - **a Google suggestion** opens Maps directly in two-wheeler navigation to that place ID (`maps/dir/?api=1&destination=…&destination_place_id=…&travelmode=two-wheeler&dir_action=navigate`), with no Place Details request;
   - **history** works as now;
   - **the Maps row** opens Maps' own search with the text;
   - picked places join history, so they cost nothing next time.
   Turn arrows and recording are unchanged: they follow Maps' navigation notification.
7. **Privacy:**
   - only text of 4 or more characters that is not in history goes to Google, and only while typing in that box;
   - the diagnostic log counts requests and never records the text;
   - More → About says so.

## Defaults

Minimum 4 characters, 0.5 s pause, 50 requests a day in the app (Google's console cap of about 300 above it), 30 km location bias. Each is one constant.

## Cost

Autocomplete requests without a closing Place Details call are billed per request under Google's autocomplete SKU, inside its monthly free tier. With history first, the debounce, the cache and the 50-a-day cap, one rider stays well inside it.
