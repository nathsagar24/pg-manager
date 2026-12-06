# Publishing RentNest on Google Play

Everything needed to publish is in this folder or produced by CI:

| What | Where |
|---|---|
| App bundle to upload | `RentNest.aab` on the [latest release](https://github.com/nathsagar24/pg-manager/releases/latest) (signed with your upload key) |
| App icon 512×512 | `icon-512.png` |
| Feature graphic 1024×500 | `feature-graphic-1024x500.png` |
| Phone screenshots (9:16) | `screenshots/01.png` … `08.png` |
| Privacy policy URL | https://github.com/nathsagar24/pg-manager/blob/main/PRIVACY.md |
| Account deletion URL | https://github.com/nathsagar24/pg-manager/blob/main/DELETE-ACCOUNT.md |

The app already meets the technical rules: it targets Android 16 (API 36), ships as an App Bundle, and has in-app account deletion plus a web page for deletion requests.

---

## 1. Create your developer account (one time, ~₹2,200 / US$25)

1. Go to <https://play.google.com/console/signup> and sign in with the Google account that should own the app.
2. Choose **Yourself** (a personal account).
3. Pay the US$25 registration fee, then verify your identity (government ID) and your phone number. Verification can take a few days.
4. **Personal accounts created after 13 Nov 2023** must run a **closed test with at least 12 testers for 14 days in a row** before going public (step 6). Line up about 15 to 20 friends now. They need Android phones and Gmail accounts.

## 2. Create the app

**Play Console → Create app**
- App name: **RentNest: PG & Hostel Manager**
- Default language: English (India) – en-IN
- App or game: **App**. Free or paid: **Free**
- Tick the declarations, then **Create app**.

## 3. Set up the app (Dashboard → "Set up your app")

### Privacy policy
`https://github.com/nathsagar24/pg-manager/blob/main/PRIVACY.md`

### App access
Choose **All or some functionality is restricted** and add instructions:
> Most features need a Google sign-in. To review without an account, open the app and tap **Try the demo**: a sample PG with owner, resident and room-seeker views. Owner PIN: **1234**. Resident sign-in: **9876500033**.

### Ads
**No, my app does not contain ads.**

### Content rating
Start the questionnaire, enter your email, and choose category **All other app types**. Then answer:
- Violence, sexuality, language, controlled substances, gambling: **No** to all.
- **Users can interact or exchange content: Yes**. Owners and residents exchange complaints and messages within a PG.
- **Shares user's current location: No**.
- **Allows digital purchases: No**. Rent is paid through the user's own UPI app.

The expected rating is **Everyone / 3+**.

### Target audience
**18 and over** only. The app isn't designed for children.

### News app: **No**

### Data safety
- Does your app collect or share user data? **Yes**
- Is all data encrypted in transit? **Yes**
- Account creation method: **OAuth (Sign in with Google)**
- Do you provide a way to request data deletion? **Yes**. Deletion URL: `https://github.com/nathsagar24/pg-manager/blob/main/DELETE-ACCOUNT.md`

Data collected (for each type: **Collected = Yes, Shared = No, Processed ephemerally = No**):

| Data type | Required? | Purposes |
|---|---|---|
| Personal info → **Name** | Required | App functionality, Account management |
| Personal info → **Email address** | Required | App functionality, Account management |
| Personal info → **User IDs** | Required | Account management |
| Personal info → **Address** | Optional | App functionality (resident's permanent address) |
| Personal info → **Phone number** | Optional | App functionality |
| Personal info → **Other info** (date of birth, guardian, ID proof type and number) | Optional | App functionality |
| Financial info → **Other financial info** (rent amounts, payment references) | Optional | App functionality |
| Messages → **Other in-app messages** (complaints and replies) | Optional | App functionality |
| Photos and videos → **Photos** (resident photo, ID proof, signatures, PG/room photos, complaint photos) | Optional | App functionality |

Everything else (location, contacts, app activity, device IDs, health, audio, files): **not collected**.

### Government apps: **No**.  Financial features: **None**.  Health: **None**.

## 4. Store listing (Grow users → Store presence → Main store listing)

- **App name:** RentNest: PG & Hostel Manager
- **Short description (80 max):**
  > Run your PG or hostel: admissions, UPI rent, complaints, rooms and checkouts.
- **Full description:**
```
RentNest is the simple way to run a PG, hostel or co-living space from your phone, and to find a room in one.

FOR PG & HOSTEL OWNERS
• One calm dashboard: beds occupied, rent collected, dues, complaints and booking requests.
• Paperless admissions: resident details, ID proof photos, house rules, and signatures from both the resident and the owner. A signed admission form PDF is created automatically.
• Rent and ledger: monthly rent is added on its own, with a late fine after your due date. Record cash or UPI payments, add electricity or other charges, and send WhatsApp reminders.
• Rooms and vacancies: add rooms with photos, rent and deposit. List free beds so people can find you.
• Complaints: see every issue, reply, and mark it resolved.
• Checkouts: a full checklist, final charges, and automatic deposit settlement following your notice period and lock-in rules. You get a checkout record PDF.

FOR RESIDENTS
• See exactly what you owe and pay rent by UPI. Scan & pay works with every UPI app.
• Keep a clear history of rent, charges and deposit.
• Raise complaints with photos and follow the replies.
• Give notice to vacate from the app.

FOR ROOM SEEKERS
• Browse PGs and hostels with free beds, by area and budget.
• See photos, amenities, rent, deposit and house rules.
• Send a booking request and track it.

PRIVATE BY DESIGN
Residents only see their own records. ID documents are visible only to the PG owner and that resident. There are no ads.

Try it instantly: tap "Try the demo" to explore a sample PG without signing in.
```
- **App icon:** `icon-512.png`. **Feature graphic:** `feature-graphic-1024x500.png`
- **Phone screenshots:** `screenshots/01.png` – `08.png`
- **Category:** House & Home. **Tags:** Property management, Rental
- **Contact details:** your developer email (required by Play, shown on the listing). Website: `https://github.com/nathsagar24/pg-manager`

## 5. Upload the app bundle

1. **Test and release → Testing → Closed testing → Create track** (or use the default "Alpha"), then **Create new release**.
2. When asked about **Play App Signing**, keep the default: **Use Google-generated key**. Your `RentNest.aab` is signed with your upload key (`pgmanager.jks`). Keep that file and password safe, because every future update must use it.
3. Upload **RentNest.aab** from the latest GitHub release. Release name: e.g. `1.0.30`. Notes: "First release."
4. **Important, for Google sign-in:** after the first upload, open **Test and release → App integrity → App signing**. Copy the **App signing key certificate SHA-1 and SHA-256**. Add both in Firebase → Project settings → your Android app → **Add fingerprint**. Apps installed from Play are signed with Google's key, so without this step Google sign-in fails for Play installs.
5. Save the release, then **Review release → Start rollout to Closed testing**.

## 6. Closed test: 12+ testers for 14 days

1. In the closed track → **Testers**, create an email list (or use a Google Group) and add **15–20** testers' Gmail addresses.
2. After Google approves the release (usually within a day or two), copy the **opt-in link** and send it to testers. Each tester opens it, taps **Become a tester**, then installs RentNest from Play.
3. Testers must **stay opted in for 14 days in a row**, and should actually open and use the app. Ask a few to try the owner, resident and booking flows.
4. Fix anything they report. Upload new builds to the same closed track; the 14 days keep counting.

## 7. Apply for production

When the dashboard shows that 12+ testers have been opted in for 14 days, click **Apply for production**. Answer the questions about the test (who tested, what feedback you got, what you changed). After approval, create a **Production** release with the same `.aab` (or a newer one) and roll it out.

## Every later update

Push to `main`. CI builds, tests, and attaches a new signed `RentNest.aab` (with a higher version code) to the GitHub release. Upload it as a new release in Play Console.
