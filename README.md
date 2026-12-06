# RentNest

RentNest (Android, package `com.pgmanager.app`) is an app for finding and running PGs and hostels: admissions with documents and a signed agreement, rent collection by UPI with a ledger, complaints, room vacancies and bookings, and a checkout process with deposit settlement.

The admission form and checkout checklist follow the UrbanSpace forms (resident information, occupation & verification, emergency contact, accommodation details, rules & regulations, consent; and the four checkout sections, settlement summary and acknowledgement).

## Demo video

▶ **[Watch the 2-minute guided tour](docs/RentNest-demo.mp4)**: Arjun's journey, from finding a room and booking it, to admission with documents and signatures, paying rent by UPI, raising a complaint, giving notice, and checking out with a deposit refund. It's filmed straight from the app's built-in **guided tour** (Try the demo → Guided tour).

CI films it automatically on an Android emulator (`DemoVideo` test + `scripts/stitch.py`), so it always shows the current build. Each release also includes `RentNest-demo.mp4`.

## What it does

**Owner / manager** (PIN protected)
- Dashboard: beds occupied, money collected this month, pending dues, open complaints, booking requests, payments to confirm, residents leaving soon.
- **Admission** in 5 steps: personal details → occupation & ID (Aadhaar/PAN/passport validation) → photo and ID proof (camera or gallery) → room, rent, deposit → rules, consent, resident and owner signatures. Generates a signed admission form PDF (with ID images) to share.
- **Rooms**: add rooms with type, beds, rent, deposit, amenities; list free beds for booking.
- **Money**: rent is added automatically each month (first month pro-rated), with a late fine when rent isn't paid by the due day. Record cash/UPI/bank payments, add charges (electricity, laundry…), confirm payments residents reported, WhatsApp reminders.
- **Complaints**: see, reply, set status.
- **Bookings**: approve/decline requests; an approved booking reserves the bed and pre-fills the admission.
- **Checkout**: the full checklist, final charges, deductions, automatic deposit settlement (dues recovered, deductions, forfeiture if notice or lock-in rules weren't met — with a waive option), refund details, both signatures, and a checkout record PDF.

**Resident** (signs in with their mobile number)
- Amount due and **Pay via UPI** (opens GPay/PhonePe/Paytm/BHIM; a successful payment goes straight into the ledger; otherwise they can enter the UTR for the owner to confirm).
- Ledger, deposit status, admission form, house rules.
- Raise complaints with a photo and follow replies.
- Give notice to vacate.

**Looking for a room**
- Browse listed rooms with free beds, filter by type and budget, see amenities and rules, send a booking request and track its status.

## Settings
Rent due day, late fine, notice period, lock-in months, registration number prefix, owner PIN, UPI ID and the rules list are all editable (defaults come from the admission form).

## Data
Everything is stored on the phone (one JSON file plus document images). There is no server yet, so owner, residents and room seekers share one device's data. Moving to a cloud backend (e.g. Firebase) so each person uses their own phone is the next step; the data layer (`data/Store.kt`) is kept small to make that swap easy.

## Build & tests
GitHub Actions builds the APK, runs the unit tests (rent, late fees, settlement, UPI parsing, validation) and two end-to-end UI tests on an Android 14 emulator, then publishes screenshots and generated PDFs to the `ci-output` branch and the APK as a GitHub Release.
