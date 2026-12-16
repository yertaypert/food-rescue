const { strict: assert } = require('node:assert');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { test, before, after, beforeEach } = require('node:test');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const {
    collection, deleteDoc, doc, getDocFromServer, getDocsFromServer, query, runTransaction, serverTimestamp,
    setDoc, Timestamp, updateDoc, where, writeBatch,
} = require('firebase/firestore');

let env;

before(async () => {
    if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error('Start the Firestore Emulator first.');
    env = await initializeTestEnvironment({
        projectId: process.env.GCLOUD_PROJECT || 'demo-foodrescue',
        firestore: { rules: readFileSync(resolve(__dirname, '../firestore.rules'), 'utf8') },
    });
});

after(() => env?.cleanup());

beforeEach(async () => {
    await env.clearFirestore();
    await env.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'pilotBusinesses/donor'), { businessName: 'Golden Crumb' });
        await setDoc(doc(context.firestore(), 'pilotBusinesses/other-donor'), { businessName: 'Other Bakery' });
        for (const [uid, accountType] of [
            ['donor', 'business'], ['other-donor', 'business'],
            ['buyer-a', 'user'], ['buyer-b', 'user'], ['buyer', 'user'], ['unapproved-donor', 'business'],
            ['approved-with-user-profile', 'user'],
        ]) {
            await setDoc(doc(context.firestore(), 'users', uid), { accountType });
        }
        await setDoc(doc(context.firestore(), 'pilotBusinesses/approved-with-user-profile'), { businessName: 'Approved Bakery' });
    });
});

const client = (uid) => env.authenticatedContext(uid).firestore();

function listing(overrides = {}) {
    return {
        ownerId: 'donor', giverName: 'Golden Crumb', title: 'Pastries', description: 'One bag of pastries',
        category: 'Bakery', area: 'Almaty', latitudeCell: 4324, longitudeCell: 7694,
        pickupStart: Timestamp.fromMillis(Date.now() - 60_000),
        pickupEnd: Timestamp.fromMillis(Date.now() + 600_000),
        status: 'Available', activeReservationId: '',
        ...overrides,
    };
}

function publish(db, id, data = listing(), address = { address: '82 Abay Avenue' }) {
    const batch = writeBatch(db);
    batch.set(doc(db, 'listings', id), data);
    batch.set(doc(db, 'pickupAddresses', id), address);
    return batch.commit();
}

function reserve(db, claimedBy, id, reservationId) {
    return runTransaction(db, async (tx) => {
        const listingRef = doc(db, 'listings', id);
        const data = (await tx.get(listingRef)).data();
        if (data.status !== 'Available') throw new Error('Unavailable');
        tx.update(listingRef, { status: 'Reserved', activeReservationId: reservationId });
        tx.set(doc(db, 'reservations', reservationId), {
            listingId: id, claimantId: claimedBy, ownerId: data.ownerId, title: data.title,
            giverName: data.giverName, pickupStart: data.pickupStart, pickupEnd: data.pickupEnd,
            status: 'Reserved', updatedAt: serverTimestamp(),
        });
    });
}

function finish(db, id, reservationId, cancelled) {
    const batch = writeBatch(db);
    batch.update(doc(db, 'listings', id), {
        status: cancelled ? 'Available' : 'PickedUp', activeReservationId: '',
    });
    batch.update(doc(db, 'reservations', reservationId), {
        status: cancelled ? 'Cancelled' : 'PickedUp', updatedAt: serverTimestamp(),
    });
    return batch.commit();
}

const first = 'AAAAAAAAAAAAAAAAAAAA';
const second = 'BBBBBBBBBBBBBBBBBBBB';

test('business address books are private and published pickup pins are snapshots', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    const guest = env.unauthenticatedContext().firestore();
    const path = 'businessAddressBooks/donor/addresses';
    const pin = { address: '82 Abay Avenue', latitude: 43.2412, longitude: 76.9412 };
    const saved = { ...pin, label: 'Bakery' };
    const addressRef = doc(donor, path, 'bakery');
    await assertFails(setDoc(doc(buyer, path, 'bakery'), saved));
    await assertFails(setDoc(doc(client('unapproved-donor'), 'businessAddressBooks/unapproved-donor/addresses/bakery'), saved));
    await assertFails(setDoc(addressRef, { ...saved, latitude: 91 }));
    await assertSucceeds(setDoc(addressRef, saved));
    await assertSucceeds(getDocsFromServer(collection(donor, path)));
    await assertFails(getDocFromServer(doc(guest, path, 'bakery')));
    await assertFails(getDocsFromServer(collection(client('other-donor'), path)));
    await assertFails(publish(donor, 'incomplete-pin', listing(), { address: pin.address, latitude: pin.latitude }));
    await assertSucceeds(publish(donor, 'food-with-pin', listing({ publicPickupAddress: pin.address }), pin));
    await assertSucceeds(updateDoc(addressRef, { address: 'New location' }));
    await assertSucceeds(deleteDoc(addressRef));
    const publicListing = await assertSucceeds(getDocFromServer(doc(guest, 'listings/food-with-pin')));
    assert.equal(publicListing.get('publicPickupAddress'), pin.address);
    assert.equal(publicListing.get('label'), undefined);
    assert.equal(publicListing.get('latitude'), undefined);
    assert.equal(publicListing.get('longitude'), undefined);
    await assertFails(getDocFromServer(doc(guest, 'pickupAddresses/food-with-pin')));
    await assertFails(getDocFromServer(doc(buyer, 'pickupAddresses/food-with-pin')));
    await assertSucceeds(reserve(buyer, 'buyer', 'food-with-pin', first));
    const pickup = await assertSucceeds(getDocFromServer(doc(buyer, 'pickupAddresses/food-with-pin')));
    assert.deepEqual(pickup.data(), pin);
    await assertSucceeds(finish(buyer, 'food-with-pin', first, true));
    await assertFails(getDocFromServer(doc(buyer, 'pickupAddresses/food-with-pin')));
});

test('a public pickup address must match the private snapshot and cannot change', async () => {
    const donor = client('donor');
    for (const [id, address] of [['number', 82], ['null', null], ['blank', '  '], ['mismatched', '10 Abay Avenue']]) {
        await assertFails(publish(donor, id, listing({ publicPickupAddress: address })));
    }
    const longAddress = 'A'.repeat(301);
    await assertFails(publish(donor, 'too-long', listing({ publicPickupAddress: longAddress }), { address: longAddress }));
    await assertSucceeds(publish(donor, 'storefront', listing({ publicPickupAddress: '82 Abay Avenue' })));
    const storefront = doc(donor, 'listings/storefront');
    await assertFails(updateDoc(storefront, { status: 'Withdrawn', publicPickupAddress: '10 Abay Avenue' }));
    await assertSucceeds(updateDoc(storefront, { status: 'Withdrawn' }));
});

test('publishing requires an approved owner and an atomic private address', async () => {
    const donor = client('donor');
    const outsider = client('outsider');
    const guest = env.unauthenticatedContext().firestore();
    await assertFails(setDoc(doc(outsider, 'pilotBusinesses/outsider'), { businessName: 'Fake' }));
    await assertFails(publish(outsider, 'fake', listing({ ownerId: 'outsider' })));
    await assertFails(setDoc(doc(donor, 'listings/incomplete'), listing()));
    await assertFails(publish(donor, 'leak', listing({ address: '82 Abay Avenue' })));
    await assertFails(publish(donor, 'relabel', listing({ giverName: 'Other Bakery' })));
    await assertSucceeds(publish(donor, 'food'));
    const feed = await assertSucceeds(getDocsFromServer(query(
        collection(guest, 'listings'),
        where('status', '==', 'Available'),
        where('pickupEnd', '>', Timestamp.now()),
    )));
    assert.equal(feed.size, 1);
    assert.equal(feed.docs[0].get('address'), undefined);
    assert.equal(feed.docs[0].get('publicPickupAddress'), undefined);
    await assertFails(getDocFromServer(doc(guest, 'pickupAddresses/food')));
    await assertFails(getDocFromServer(doc(outsider, 'pickupAddresses/food')));
    await assertSucceeds(getDocFromServer(doc(donor, 'pickupAddresses/food')));
    await assertFails(updateDoc(doc(client('other-donor'), 'listings/food'), { status: 'Withdrawn' }));
    await assertSucceeds(updateDoc(doc(donor, 'listings/food'), { status: 'Withdrawn' }));
});

test('one of two concurrent reservations wins and only the winner gets pickup details', async () => {
    const donor = client('donor');
    const buyerA = client('buyer-a');
    const buyerB = client('buyer-b');
    await publish(donor, 'food');
    await assertFails(updateDoc(doc(buyerA, 'listings/food'), { status: 'Reserved', activeReservationId: first }));
    const results = await Promise.allSettled([
        reserve(buyerA, 'buyer-a', 'food', first),
        reserve(buyerB, 'buyer-b', 'food', second),
    ]);
    assert.equal(results.filter((result) => result.status === 'fulfilled').length, 1);
    const aWon = results[0].status === 'fulfilled';
    const winner = aWon ? buyerA : buyerB;
    const winnerUid = aWon ? 'buyer-a' : 'buyer-b';
    const loser = aWon ? buyerB : buyerA;
    const reservationId = aWon ? first : second;
    await assertSucceeds(getDocFromServer(doc(winner, 'pickupAddresses/food')));
    await assertFails(getDocFromServer(doc(loser, 'pickupAddresses/food')));
    await assertFails(getDocFromServer(doc(loser, 'reservations', reservationId)));
    const activity = await assertSucceeds(getDocsFromServer(query(
        collection(winner, 'reservations'), where('claimantId', '==', winnerUid),
    )));
    assert.equal(activity.size, 1);
    await assertFails(finish(winner, 'food', reservationId, false));
    await assertFails(finish(loser, 'food', reservationId, true));
    await assertSucceeds(finish(donor, 'food', reservationId, false));
    assert.equal((await getDocFromServer(doc(winner, 'reservations', reservationId))).get('status'), 'PickedUp');
    await assertFails(getDocFromServer(doc(winner, 'pickupAddresses/food')));
});

test('cancellation preserves the attempt and reopens the listing for another person', async () => {
    const donor = client('donor');
    const buyerA = client('buyer-a');
    const buyerB = client('buyer-b');
    await publish(donor, 'food');
    await reserve(buyerA, 'buyer-a', 'food', first);
    await assertFails(updateDoc(doc(donor, 'listings/food'), { status: 'Withdrawn', activeReservationId: '' }));
    await assertFails(updateDoc(doc(buyerA, 'reservations', first), { status: 'Cancelled', updatedAt: serverTimestamp() }));
    await assertSucceeds(finish(buyerA, 'food', first, true));
    await assertFails(getDocFromServer(doc(buyerA, 'pickupAddresses/food')));
    await assertSucceeds(reserve(buyerB, 'buyer-b', 'food', second));
    assert.equal((await getDocFromServer(doc(buyerA, 'reservations', first))).get('status'), 'Cancelled');
    await assertFails(finish(buyerA, 'food', first, true));
});

test('pickup actions respect server time', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    await publish(donor, 'future', listing({ pickupStart: Timestamp.fromMillis(Date.now() + 120_000) }));
    await reserve(buyer, 'buyer', 'future', first);
    await assertFails(finish(donor, 'future', first, false));

    const expired = listing({
        pickupStart: Timestamp.fromMillis(Date.now() - 120_000),
        pickupEnd: Timestamp.fromMillis(Date.now() - 60_000),
    });
    await assertFails(publish(donor, 'expired', expired));
    await env.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'listings/expired'), expired);
        await setDoc(doc(context.firestore(), 'listings/late'), {
            ...expired, status: 'Reserved', activeReservationId: second,
        });
        await setDoc(doc(context.firestore(), 'pickupAddresses/late'), { address: '82 Abay Avenue' });
        await setDoc(doc(context.firestore(), 'reservations', second), {
            listingId: 'late', ownerId: 'donor', claimantId: 'buyer', status: 'Reserved',
        });
    });
    await assertFails(reserve(buyer, 'buyer', 'expired', second));
    await assertFails(finish(buyer, 'late', second, true));
    await assertFails(finish(donor, 'late', second, false));
    await assertFails(getDocFromServer(doc(buyer, 'pickupAddresses/late')));
});

test('only regular accounts can reserve, and a client cannot change or remove its role', async () => {
    const donor = client('donor');
    const otherDonor = client('other-donor');
    const buyer = client('buyer');
    await publish(donor, 'food');

    await assertFails(reserve(otherDonor, 'other-donor', 'food', first));
    await assertFails(reserve(client('unapproved-donor'), 'unapproved-donor', 'food', first));
    await assertFails(reserve(client('approved-with-user-profile'), 'approved-with-user-profile', 'food', first));
    await assertFails(reserve(client('missing-profile'), 'missing-profile', 'food', first));
    await assertFails(updateDoc(doc(otherDonor, 'users/other-donor'), { accountType: 'user' }));
    await assertFails(setDoc(doc(otherDonor, 'users/other-donor'), { displayName: 'Missing role' }));
    await assertFails(deleteDoc(doc(otherDonor, 'users/other-donor')));
    await assertSucceeds(updateDoc(doc(otherDonor, 'users/other-donor'), { displayName: 'Bakery' }));
    await assertSucceeds(reserve(buyer, 'buyer', 'food', first));
});
