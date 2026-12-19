# Food Rescue

FoodRescue is an Android course project that connects businesses with surplus food to people who can pick it up nearby.

| Account | Bottom tabs | What you can do |
|---|---|---|
| Guest | Feed · Activity | Browse listings. Activity opens sign-in. |
| Regular user | Feed · Activity | Reserve a free pickup, view the pickup details, and cancel while the reservation is active. |
| Business | Feed · My Listings | Browse the feed and manage donations. Publishing requires business approval. |

## Current functionality

- Browse active listings, see what is ending soon, and filter by category. Search by food title or business name to narrow the live Feed. The × clears the search and keeps the selected category.
- Open a listing to see its description, pickup window, and storefront address. Guests and signed-in users can tap **Open in Maps** to look up the public address before reserving. Older listings show the pickup area, with the exact address available in **Activity** after reservation.
- Givers can add optional pickup instructions when publishing. Signed-in seekers can read them on Listing Detail before reserving.
- Reserve a listing with a regular account. After **Pickup reserved** appears, tap **View pickup** to open that reservation’s details sheet. **Activity → Upcoming** shows your active reservations. Tap a card to see the six-digit pickup code and use **Open in Maps** for the saved pin or street address. **History** lists completed, cancelled and expired pickups.
- As an approved business, publish free, single-portion listings and manage handoffs in **My Listings**.
- Sign up, log in, reset a password, or log out through Firebase Authentication. Firestore stores account profiles.
- Sort available listings by approximate distance when location is available and by pickup deadline otherwise.
- View loading, empty, and retry states in the feed.
- Receive Firebase Cloud Messaging notifications. Firebase Analytics records screen views and successful reservations.

### Appearance and navigation

The orange bag and leaf mark appears on the launcher and splash screen. The splash follows the device theme. After startup, the app uses the preference in **Profile → Settings → Appearance**, including when you sign out.

Account choices, appearance, addresses, photo sources, pickup scheduling and pickup details open in bottom sheets. Swipe down or use the close button to dismiss a sheet. Confirmation dialogs still require an explicit action. Empty screens use illustrations and offer relevant actions such as **Refresh**, **Clear filters** or **Browse food**.

### My Listings

- Tap the floating **New listing** button on either tab. Fill in **Food details**, **Pickup location** and **Pickup time**, then tap **Publish free listing** to return to **Active**.
- **Active** shows available and reserved listings until the pickup deadline. Check the status badge, pickup window and address on each card. You can withdraw an available listing or confirm a reserved pickup during its window.
- Approved owners can choose **Edit listing** on an available, unreserved listing. Change the food name, description, category or pickup window and tap **Save changes**. The photo, pickup address and instructions stay fixed. If the listing changes, expires or gets reserved before saving, return to **My Listings** to review its current status.
- **Withdraw listing** removes the listing from the public feed and preserves it in the owner's history. **Past** shows picked up, withdrawn and expired listings. Inbox entries open the matching listing in the appropriate tab.

Publish the updated `firestore.rules` before trying edits against a live Firebase project. Older rules reject changes to listing details.

### Food photos

In **My Listings → New listing**, tap **Add photo** to take a picture or choose one from the gallery. Preview, replace or remove it before publishing. Photos are public and stay accessible by listing ID after pickup or expiry. Keep people and private details out of the frame.

Feed uses wide photo cards and a compact **Ending soon** strip. Listing Detail shows a taller crop. My Listings uses square thumbnails. A category illustration fills the same space while the image loads or when no image is available.

The app rotates and re-encodes the image on the device as a JPEG up to 1,024 pixels on the long edge and 150 KiB. It writes the photo and listing together. A photo adds one Firestore write and one document read per uncached fetch. Monitor the [Spark quotas](https://firebase.google.com/docs/firestore/quotas) and remove obsolete demo photos manually from `listingPhotos` as needed. No Cloud Storage bucket or billing upgrade is required.

For a new project, deploy `firestore.rules` and `firestore.indexes.json` before publishing photos. Run `firebase deploy --only firestore:rules,firestore:indexes` to include the single-field exemption for `listingPhotos.jpeg`.

### Profile and settings

Tap the person icon on Feed to open **Profile**. Guests see sign-in. The profile menu links to your pickups or listings, your inbox with its unread count, and Settings. Log out asks for confirmation.

- Tap the name or pencil to edit. Regular users can change their display name. Businesses can update their type and registration address. The listing name and approval remain administrator-managed.
- **My addresses** manages the same device-wide saved locations as Feed. Approved businesses get **Pickup addresses** to manage storefronts. Changing the registration address leaves these locations unchanged.
- **Settings → Appearance** offers System default, Light and Dark. The choice stays on the device across restarts and sign-outs.
- **Settings → Notifications** shows whether Android allows alerts and opens Android settings. **Reset password** asks for confirmation before emailing the signed-in account.

### Location (proximity feature)

The feed opens to **All Almaty** on first launch. Use the location selector to request approximate device location or save multiple Almaty addresses. Feed addresses stay on the phone and are available to guests and signed-in users.

- Open the location selector and choose **Add new address**. Search for an address, move the map under the pin, or tap the location button to center on an approximate device fix. Only the location button needs permission. Check the pin and use the pencil to correct the address without moving it.
- Choose **Home**, **Work** or **Other** with an optional custom label, then tap **Confirm address**. The Feed header shows the label or street address. The menu beside a saved address lets you edit or remove it. Business pickup addresses use an optional location name and require a street and building number.
- The no-key pilot uses the public Photon service at up to one request per second per phone, with Android geocoding as a fallback and OpenFreeMap for tiles. To use Geoapify search and maps, set `foodRescueGeoapifyKey` in your user Gradle properties (`~/.gradle/gradle.properties`) or set `FOOD_RESCUE_GEOAPIFY_KEY` before building. **Enter address manually** uses Android’s exact-address lookup. [Photon usage](https://github.com/komoot/photon#readme) · [OpenFreeMap](https://openfreemap.org/) · [Geoapify pricing](https://www.geoapify.com/pricing/)
- Address suggestions try the network first. If the request fails, Room supplies previously fetched results for the same provider and query, including recognized street aliases. The app keeps up to 100 searches on this device across sessions and excludes the cache from backup and device transfer. It does not cache device fixes, reverse lookups or manual searches.
- With a device fix or saved address, the feed sorts available Almaty listings by approximate distance from rounded pickup coordinates. **Ending soon** always uses pickup deadlines.
- If current location is unavailable, the feed uses the saved address when available and otherwise sorts by pickup deadline. Choose **All Almaty** to use deadline order at any time.
- Approved businesses can tap the location pin at the top of **My Listings** to manage **Pickup addresses**. New listings display the selected storefront’s full address publicly. The address book stays private, and only the donor and active claimant can read the saved pickup pin. Deploy the updated `firestore.rules` before releasing an app build that publishes storefront addresses.

Try **Абая 44**, **проспект Абая 44** or **Абай даңғылы 44** in either address picker. Known spellings share one street identity. For numbered queries, intersections and different buildings trigger Android lookup and appear as **Approximate** if retained. A pin keeps its selected coordinates. Russian aliases appear below known local addresses and do not change existing saved addresses.

#### Verify offline address suggestions

Search for **Абая 44** online and wait for an exact match. Close the app, enable airplane mode with Wi-Fi off, then reopen it and repeat the search. Select the result and check that **Confirm address** is enabled. New searches and map tiles may still need connectivity.

`AddressCacheTest` covers database reopening, refresh, eviction and offline matching. To repeat the live picker check, run `AddressPickerTest#cachedPickerAcrossProcesses` twice with `-e liveAddresses true`. Pass `-e cachePhase online` first and `-e cachePhase offline` after disabling connectivity. The test uses its own database and disables the Android geocoder fallback.

#### Rebuilding the street dictionary

The bundled dictionary and Photon test data use © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) data under [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). The dictionary was generated from the [Geofabrik Kazakhstan extract](https://download.geofabrik.de/asia/kazakhstan.html) dated 2026-12-16, using Almaty boundary relation 2465058. The app needs no runtime dictionary download.

With Python 3.11, install `osmium==4.4.0` and `shapely==2.2.0` in a virtual environment. From the repository root run:

```bash
python scripts/almaty-streets.py /path/to/kazakhstan-261216.osm.pbf --report
python scripts/almaty-streets.py /path/to/kazakhstan-261216.osm.pbf
./gradlew testDebugUnitTest
```

The report groups road segments by normalized local name. The generator skips conflicting translations. Review `scripts/almaty-variants.json` when updating the extract. Only add explicit spelling variants. Ambiguous aliases are excluded at lookup time. Coverage varies across neighborhoods.

The address feature uses the existing Firestore setup.

### Verify a pickup handoff

1. As an approved business, publish a test listing with a pickup window that includes the current time.
2. As a regular user, reserve it and tap **View pickup**. Check that the correct reservation opens in **Activity → Upcoming**. Note the six-digit code shown in two groups of three. Close and reopen the sheet to check that the code stays the same.
3. As the business, open **My Listings → Active → Confirm pickup**. Enter an incorrect six-digit code and tap **Confirm**. Check that the six boxes clear and the listing stays reserved.
4. Enter the correct code and tap **Confirm**. Verify that the business sees **Picked up** in **My Listings → Past** and the seeker sees it in **Activity → History**.

This uses the existing Firestore database on Firebase Spark. Publish the updated Firestore rules when updating both accounts to the new build. Older builds will need the update to confirm a pickup.

For a local demo, start `firebase emulators:start --project demo-foodrescue --only auth,firestore` in one terminal. For an Android emulator, install with `./gradlew installDebug -PfoodRescueFirebaseEmulator=true`. To connect over ADB instead, forward ports 9099 and 8080 with `adb reverse` and add `-PfoodRescueFirebaseEmulatorHost=127.0.0.1` to the install command.

### Notification inbox

Sign in and tap the Feed bell to review pickup updates grouped by date. The badge counts unread updates up to **99+**. Tap an entry to mark it read and jump to its listing in **My Listings** or its reservation in **Activity**. **Mark all as read** covers the current inbox. Read status syncs across devices.

The inbox shows bookings, cancellations, completed handoffs and missed pickups. Businesses also see listings that expired while available. Seekers see reminders for pickups booked by reminder time and still active then. The history works even if Android alerts are disabled or dismissed. Use **Enable notifications** in the inbox to open Android settings.

Before installing the updated app on a new Firebase project, publish `firestore.rules`. The inbox reads the account’s reservation history, business listings and private read markers. This adds Firestore reads as history grows and one write per newly read event. Old completed or cancelled reservations can lack a booking time, so only their known outcome appears.

### Pickup reminders

Each signed-in device that syncs a reservation before the reminder time schedules one local notification. It targets 15 minutes before pickup ends, or the opening time for shorter windows. Late bookings skip the alert. Tap the reminder to open **Activity**.

Allow notifications after sign-in or from Android settings. Android may delay background work. The app waits for a fresh online reservation check and skips expired, cancelled, completed or signed-out pickups. No scheduled Firebase sender is required.

### Giver reservation alerts

Signed-in businesses receive **New reservation** when a seeker books a listing and **Reservation cancelled** when it becomes available again. Tap either alert to open **My Listings**. Alerts show the listing title and omit the seeker’s identity and pickup code.

The first online sync records existing reservations silently. While the app is open, a Firestore listener watches the business’s reserved listings. In the background, WorkManager checks about every 15 minutes when connected. Android can delay checks. Only the latest observed change for each listing is reported, so a booking cancelled between checks can be missed. Sign-out clears the device’s giver alerts.

This uses the existing Firestore database and notification permission. Background checks consume Firestore reads on the Spark plan. No Cloud Functions or new indexes are needed.

### Push notifications (FCM)

The app registers with Firebase Cloud Messaging after sign-in. The registration token is stored as `fcmToken` on `users/{uid}` and is refreshed by `PushService` whenever FCM rotates it. On Android 13+ the notification permission is requested right after sign-in, never at app launch.

- Foreground messages are received by `PushService.onMessageReceived` and posted through `NotificationHelper` on the `food_rescue_updates` channel.
- Background notification-payload messages are shown by the system using the same channel and the default notification icon declared in the manifest.

To test: sign in, allow notifications, copy the token from `adb logcat -s PushService PushTokenRepository`, then use **Firebase console → Messaging → New campaign → Notifications → Send test message**. Send once with the app backgrounded and once while it is open.

### Analytics

Firebase Analytics logs:

- `screen_view` with a `screen_name` parameter for every screen (`feed`, `listing_detail`, `login`, `sign_up`, `business_sign_up`, `profile`, `claims`, `my_listings`, `new_listing`, `edit_listing`). Routes call `TrackScreenView(...)`.
- `claim_created` after a reservation is successfully saved, with `length` (`long` / `short`), `listing_id`, and `category`.

To see events immediately, enable debug mode, force-stop and reopen the app, then open **Analytics → DebugView**:

```bash
adb shell setprop debug.firebase.analytics.app com.yertaypert.foodrescue
# when finished:
adb shell setprop debug.firebase.analytics.app .none.
```

Normal reports can take up to 24 hours.

## Permissions

| Permission | Why | Behaviour |
|---|---|---|
| `INTERNET` | Connects to Firebase services | Granted automatically at install |
| `ACCESS_COARSE_LOCATION` | Estimates pickup distances from the device | Requested when the user chooses **Use current location**. See [Location](#location-proximity-feature) |
| `POST_NOTIFICATIONS` | Shows pickup reminders, giver alerts and push notifications | Runtime permission on Android 13+, requested after sign-in |

## Tech stack

- Kotlin, Jetpack Compose + Material 3
- MVVM with unidirectional state (`StateFlow` UI state per screen)
- Hilt for dependency injection
- Firebase Authentication (email/password) + Cloud Firestore (user profiles, listings, private addresses, and reservations) + Firebase Cloud Messaging, plus the Analytics SDK
- Navigation Compose
- Play Services Location (fused provider) + framework Geocoder
- Kotlin coroutines + Flow
- Retrofit and Gson for address search, Room for offline suggestions

## Project structure

```
app/src/main/java/com/yertaypert/foodrescue/
├── MainActivity.kt                 # Entry point (single Activity)
├── FoodRescueApplication.kt        # Hilt application
├── data/
│   ├── analytics/                  # Firebase Analytics implementation
│   ├── local/                      # Room address cache and Compose preview data
│   ├── location/                   # Device location, address lookup, and local preferences
│   ├── notifications/              # FCM service + notification helper
│   ├── remote/                     # Legacy recipe API and mapper
│   └── repository/                 # Repository implementations
├── di/                             # Firebase providers and repository bindings
├── domain/
│   ├── location/                   # Device location, address lookup, and preference contracts
│   ├── model/                      # Listings, reservations, profiles, and location
│   └── repository/                 # Repository interfaces
└── presentation/
    ├── AppNavHost.kt               # Navigation graph and bottom tabs
    ├── components/                 # Reusable composables (cards, chips, banners, ...)
    ├── screens/                    # Feed, detail, account, Activity, and My Listings
    ├── util/                       # Shared validation + auth error messages
    └── theme/                      # Colors, typography, shapes, dimensions and motion
```

## Architecture (MVVM)

Diagram: `design/MVVM architecture.png`

Compose renders ViewModel state collected from `StateFlow`. ViewModels call domain repository interfaces. Hilt binds the data implementations for Firebase Auth, Firestore, and the Android location provider. ViewModels retain screen state across configuration changes such as rotation.

`AppNavHost` starts on Feed and selects the bottom tabs for the current account. Firestore supplies the live feed and reservation history. Public storefront listings include an address snapshot. A separate pickup document holds the full pickup details for the donor and active claimant.

The normal debug build uses the Firebase project configured in `app/google-services.json`. The local `AGENTS.md` guide covers Firestore setup, business approvals, and testing the pickup flow.

## Build & run

**Requirements:** Android Studio (recent stable version), JDK 17+, an emulator or physical device running Android 8.0 (API 26) or higher.

1. Clone the repo:

```
git clone https://github.com/yertaypert/food-rescue.git
```

2. Open the project folder in Android Studio and let Gradle sync automatically.
3. Select a device/emulator from the device dropdown.
4. Click **Run** (▶) or use:

```
./gradlew installDebug
```
