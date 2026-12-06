# RentNest — Privacy Policy

_Effective 6 December 2026_

RentNest (Android package `com.pgmanager.app`) helps PG and hostel owners manage admissions, rent, complaints and checkouts, and helps people find and book rooms. This policy explains what the app collects, why, and the choices you have.

**Questions or requests:** open an issue at <https://github.com/nathsagar24/pg-manager/issues>. Please don't post personal details (such as your email or ID numbers) in an issue.

## Who is responsible for which data

- **RentNest** (the developer) runs the app and the cloud service it uses.
- **PG / hostel owners** use RentNest to keep records about their residents. An owner decides what to record about their residents and is responsible for that information, much as they would be for a paper register. Residents should contact their PG owner about those records.

## What the app collects

| Data | From whom | Why |
|---|---|---|
| Name, email address and profile picture from your Google account | Everyone who signs in | To sign you in and show you your PGs, stays and bookings |
| PG details: name, address, phone, UPI ID, rules, rent settings, photos | Owners | To run the PG and show it to people looking for rooms |
| Room details and photos | Owners | Vacancy listings and admissions |
| Resident admission details: name, phone, email, father/guardian name, date of birth, permanent address, occupation, institute/company, emergency contact, ID proof type and number, photo, ID proof images, signatures | Entered by the PG owner with the resident during admission | Admission record and signed rental agreement, as kept in a PG register |
| Rent and payment records: amounts, dates, payment method, UPI transaction reference (UTR) | Owners and residents | Rent ledger and receipts |
| Complaints, comments and photos | Residents and owners | Fixing problems at the PG |
| Booking requests: name, phone, move-in date, message | People looking for rooms | Sending a booking request to the owner |
| Checkout records: checklist, deductions, refund details, signatures | Owners and residents | Settling the security deposit |

RentNest does **not** collect your location, contacts, call logs, or banking credentials. UPI payments happen inside your own UPI app (Google Pay, PhonePe, Paytm and so on). RentNest only sees the reference number your UPI app returns, or the one you type in.

## How it's stored and who can see it

- Data is stored in Google Firebase (Cloud Firestore and Cloud Storage) in the Mumbai region (asia-south1). It is encrypted in transit and at rest.
- Access is enforced by security rules:
  - **Owners** see only their own PGs.
  - **Residents** see only their own records at their PG.
  - **People looking for rooms** see only public PG and room listings (name, address, rent, amenities, photos, free beds).
- ID documents, resident photos and signatures can be seen only by the PG's owner and that resident.
- PG and room photos that an owner adds are public, so people can look before booking.
- RentNest does **not** sell your data, show ads, or share data with third parties, except Google Firebase as the service provider that stores it.
- Demo mode keeps sample data only on your phone.

## How long it's kept

Data is kept while the account or PG exists. When it is deleted (see below), it is removed from the live database right away, and from backups within 30 days.

## Deleting your account and data

- **In the app:** sign in, then go to **Home → Delete my account**. This permanently deletes:
  - your account and booking requests;
  - for owners, every PG you own, with all its rooms, residents, payments, complaints, documents and photos.
- **Without the app:** see [Delete your RentNest account](DELETE-ACCOUNT.md).
- **Residents:** your PG owner keeps their own record of your stay and payments. Ask your owner to delete it, or request it through the page above.

## Children

RentNest is not meant for children under 18 and does not knowingly collect their data.

## Changes

If this policy changes, the updated version will be posted here with a new effective date.
