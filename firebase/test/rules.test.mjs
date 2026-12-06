// Security-rule tests, run against the Firestore + Storage emulators (see the CI workflow).
import { test, before, after, beforeEach } from 'node:test';
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, updateDoc, deleteDoc, getDocs, collection, query, where } from 'firebase/firestore';
import { ref, uploadString, getBytes } from 'firebase/storage';

let env;
const PID = 'pg1';
const owner = () => env.authenticatedContext('owner1', { email: 'owner@gmail.com' }).firestore();
const resident = () => env.authenticatedContext('res1', { email: 'karan@gmail.com' }).firestore();
const other = () => env.authenticatedContext('x1', { email: 'someone@gmail.com' }).firestore();
const anon = () => env.unauthenticatedContext().firestore();

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-pgmanager',
    firestore: { rules: readFileSync('../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 },
    storage: { rules: readFileSync('../storage.rules', 'utf8'), host: '127.0.0.1', port: 9199 },
  });
});
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `properties/${PID}`), { id: PID, ownerUid: 'owner1', name: 'UrbanSpace', listed: true, freeBeds: 2 });
    await setDoc(doc(db, `properties/${PID}/rooms/r201`), { id: 'r201', number: '201', beds: 2, rent: 7000 });
    await setDoc(doc(db, `properties/${PID}/residents/k1`), { id: 'k1', fullName: 'Karan', email: 'karan@gmail.com', monthlyRent: 7000, status: 'ACTIVE' });
    await setDoc(doc(db, `properties/${PID}/residents/a1`), { id: 'a1', fullName: 'Ananya', email: 'ananya@gmail.com', monthlyRent: 9000, status: 'ACTIVE' });
    await setDoc(doc(db, `properties/${PID}/ledger/rent-k1-2026-11`), { id: 'rent-k1-2026-11', residentId: 'k1', residentEmail: 'karan@gmail.com', kind: 'RENT', amount: 7000, status: 'CONFIRMED' });
  });
});

test('anyone can browse PGs and rooms, but not residents', async () => {
  await assertSucceeds(getDoc(doc(anon(), `properties/${PID}`)));
  await assertSucceeds(getDocs(query(collection(anon(), 'properties'), where('listed', '==', true))));
  await assertSucceeds(getDocs(collection(anon(), `properties/${PID}/rooms`)));
  await assertFails(getDocs(collection(anon(), `properties/${PID}/residents`)));
  await assertFails(getDocs(collection(other(), `properties/${PID}/residents`)));
});

test('only the owner can change a PG; nobody can take it over', async () => {
  await assertSucceeds(updateDoc(doc(owner(), `properties/${PID}`), { name: 'UrbanSpace Living' }));
  await assertFails(updateDoc(doc(other(), `properties/${PID}`), { name: 'Hacked' }));
  await assertFails(updateDoc(doc(owner(), `properties/${PID}`), { ownerUid: 'x1' }));
  await assertSucceeds(setDoc(doc(other(), 'properties/pg2'), { ownerUid: 'x1', name: 'New PG' }));
  await assertFails(setDoc(doc(other(), 'properties/pg3'), { ownerUid: 'owner1', name: 'Spoof' }));
});

test('a resident sees only their own records', async () => {
  await assertSucceeds(getDocs(query(collection(resident(), `properties/${PID}/residents`), where('email', '==', 'karan@gmail.com'))));
  await assertFails(getDoc(doc(resident(), `properties/${PID}/residents/a1`)));
  await assertSucceeds(getDocs(query(collection(resident(), `properties/${PID}/ledger`), where('residentEmail', '==', 'karan@gmail.com'))));
  await assertFails(getDocs(collection(resident(), `properties/${PID}/ledger`)));
});

test('a resident can report a payment but not add rent or pay for someone else', async () => {
  const pay = { residentId: 'k1', residentEmail: 'karan@gmail.com', kind: 'PAYMENT', amount: 7000, status: 'CONFIRMED', method: 'UPI' };
  await assertSucceeds(setDoc(doc(resident(), `properties/${PID}/ledger/p1`), pay));
  await assertFails(setDoc(doc(resident(), `properties/${PID}/ledger/p2`), { ...pay, kind: 'DEPOSIT_REFUND' }));
  await assertFails(setDoc(doc(resident(), `properties/${PID}/ledger/p3`), { ...pay, residentId: 'a1' }));
  await assertFails(setDoc(doc(resident(), `properties/${PID}/ledger/p4`), { ...pay, amount: -5 }));
  await assertFails(updateDoc(doc(resident(), `properties/${PID}/ledger/rent-k1-2026-11`), { amount: 1 }));
  await assertFails(setDoc(doc(other(), `properties/${PID}/ledger/p5`), { ...pay, residentEmail: 'someone@gmail.com' }));
});

test('a resident can give notice but not change their rent', async () => {
  const r = doc(resident(), `properties/${PID}/residents/k1`);
  await assertSucceeds(updateDoc(r, { status: 'NOTICE', noticeDate: '2026-11-30', plannedExit: '2026-12-30' }));
  await assertFails(updateDoc(r, { monthlyRent: 1 }));
  await assertFails(updateDoc(r, { status: 'CHECKED_OUT' }));
});

test('complaints: resident raises and comments, owner resolves, others locked out', async () => {
  const g = { residentId: 'k1', residentEmail: 'karan@gmail.com', title: 'AC', status: 'OPEN', updates: [] };
  await assertSucceeds(setDoc(doc(resident(), `properties/${PID}/grievances/g1`), g));
  await assertFails(setDoc(doc(resident(), `properties/${PID}/grievances/g2`), { ...g, status: 'RESOLVED' }));
  await assertFails(getDoc(doc(other(), `properties/${PID}/grievances/g1`)));
  await assertSucceeds(updateDoc(doc(owner(), `properties/${PID}/grievances/g1`), { status: 'RESOLVED' }));
  await assertSucceeds(updateDoc(doc(resident(), `properties/${PID}/grievances/g1`), { status: 'OPEN', updates: [{ by: 'Karan', text: 'still broken' }] }));
  await assertFails(updateDoc(doc(resident(), `properties/${PID}/grievances/g1`), { title: 'changed' }));
});

test('bookings: seeker requests and cancels; only the owner approves', async () => {
  const b = { roomId: 'r201', seekerUid: 'x1', name: 'Arjun', status: 'PENDING' };
  await assertSucceeds(setDoc(doc(other(), `properties/${PID}/bookings/b1`), b));
  await assertFails(setDoc(doc(other(), `properties/${PID}/bookings/b2`), { ...b, status: 'APPROVED' }));
  await assertFails(setDoc(doc(other(), `properties/${PID}/bookings/b3`), { ...b, seekerUid: 'res1' }));
  await assertFails(updateDoc(doc(other(), `properties/${PID}/bookings/b1`), { status: 'APPROVED' }));
  await assertFails(getDoc(doc(resident(), `properties/${PID}/bookings/b1`)));
  await assertSucceeds(updateDoc(doc(owner(), `properties/${PID}/bookings/b1`), { status: 'APPROVED' }));
  await assertSucceeds(updateDoc(doc(other(), `properties/${PID}/bookings/b1`), { status: 'CANCELLED' }));
});

test('account deletion: people can remove their own requests and links, not others\'', async () => {
  const b = { roomId: 'r201', seekerUid: 'x1', name: 'Arjun', status: 'PENDING' };
  await assertSucceeds(setDoc(doc(other(), `properties/${PID}/bookings/b9`), b));
  await assertFails(deleteDoc(doc(resident(), `properties/${PID}/bookings/b9`)));
  await assertSucceeds(deleteDoc(doc(other(), `properties/${PID}/bookings/b9`)));
  await assertSucceeds(setDoc(doc(owner(), 'memberships/karan@gmail.com/links/k1'), { pid: PID, rid: 'k1' }));
  await assertFails(deleteDoc(doc(other(), 'memberships/karan@gmail.com/links/k1')));
  await assertSucceeds(deleteDoc(doc(resident(), 'memberships/karan@gmail.com/links/k1')));
  await assertSucceeds(setDoc(doc(other(), 'users/x1'), { email: 'someone@gmail.com' }));
  await assertSucceeds(deleteDoc(doc(other(), 'users/x1')));
  await assertFails(deleteDoc(doc(other(), `properties/${PID}`)));
  await assertSucceeds(deleteDoc(doc(owner(), `properties/${PID}`)));
});

test('memberships: written by the PG owner, read only by that email', async () => {
  const link = { pid: PID, rid: 'k1', propertyName: 'UrbanSpace' };
  await assertSucceeds(setDoc(doc(owner(), 'memberships/karan@gmail.com/links/k1'), link));
  await assertFails(setDoc(doc(other(), 'memberships/karan@gmail.com/links/k9'), { ...link, rid: 'k9' }));
  await assertSucceeds(getDocs(collection(resident(), 'memberships/karan@gmail.com/links')));
  await assertFails(getDocs(collection(other(), 'memberships/karan@gmail.com/links')));
});

test('PG and room photos: anyone can view, only the owner uploads', async () => {
  const ownerS = env.authenticatedContext('owner1', { email: 'owner@gmail.com' }).storage();
  const otherS = env.authenticatedContext('x1', { email: 'someone@gmail.com' }).storage();
  await assertSucceeds(uploadString(ref(ownerS, `properties/${PID}/photos/front.jpg`), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
  await assertSucceeds(uploadString(ref(ownerS, `properties/${PID}/rooms/r201/bed.jpg`), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(ref(env.unauthenticatedContext().storage(), `properties/${PID}/photos/front.jpg`)));
  await assertSucceeds(getBytes(ref(env.unauthenticatedContext().storage(), `properties/${PID}/rooms/r201/bed.jpg`)));
  await assertFails(uploadString(ref(otherS, `properties/${PID}/photos/fake.jpg`), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
  await assertFails(uploadString(ref(env.unauthenticatedContext().storage(), `properties/${PID}/rooms/r201/x.jpg`), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
});

test('resident documents in Storage: owner uploads, resident reads, others cannot', async () => {
  const path = `properties/${PID}/residents/k1/photo.jpg`;
  const ownerS = env.authenticatedContext('owner1', { email: 'owner@gmail.com' }).storage();
  await assertSucceeds(uploadString(ref(ownerS, path), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
  await assertFails(uploadString(ref(ownerS, `properties/${PID}/residents/k1/x.exe`), 'aGVsbG8=', 'base64', { contentType: 'application/octet-stream' }));
  await assertSucceeds(getBytes(ref(env.authenticatedContext('res1', { email: 'karan@gmail.com' }).storage(), path)));
  await assertFails(getBytes(ref(env.authenticatedContext('x1', { email: 'someone@gmail.com' }).storage(), path)));
  await assertFails(uploadString(ref(env.authenticatedContext('x1', { email: 'someone@gmail.com' }).storage(), path), 'aGVsbG8=', 'base64', { contentType: 'image/jpeg' }));
});
