const { strict: assert } = require('node:assert');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { test, before, after, beforeEach } = require('node:test');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const {
    Bytes, collection, deleteDoc, doc, getDocFromServer, getDocsFromServer, query, runTransaction, serverTimestamp,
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

function publish(db, id, data = listing(), address = { address: '82 Abay Avenue' }, instructions, photo) {
    const batch = writeBatch(db);
    batch.set(doc(db, 'listings', id), data);
    batch.set(doc(db, 'pickupAddresses', id), address);
    if (instructions !== undefined) {
        batch.set(doc(db, 'listingPickupInstructions', id), { text: instructions });
    }
    if (photo !== undefined) batch.set(doc(db, 'listingPhotos', id), photo);
    return batch.commit();
}

function reserve(db, claimedBy, id, reservationId, timestamps = { createdAt: serverTimestamp() }) {
    return runTransaction(db, async (tx) => {
        const listingRef = doc(db, 'listings', id);
        const data = (await tx.get(listingRef)).data();
        if (data.status !== 'Available') throw new Error('Unavailable');
        tx.update(listingRef, { status: 'Reserved', activeReservationId: reservationId });
        tx.set(doc(db, 'reservations', reservationId), {
            listingId: id, claimantId: claimedBy, ownerId: data.ownerId, title: data.title,
            giverName: data.giverName, pickupStart: data.pickupStart, pickupEnd: data.pickupEnd,
            status: 'Reserved', updatedAt: serverTimestamp(), ...timestamps,
        });
    });
}

function finish(db, id, reservationId, cancelled) {
    const batch = writeBatch(db);
    finishInBatch(batch, db, id, reservationId, cancelled);
    return batch.commit();
}

function finishInBatch(batch, db, id, reservationId, cancelled) {
    batch.update(doc(db, 'listings', id), {
        status: cancelled ? 'Available' : 'PickedUp', activeReservationId: '',
    });
    batch.update(doc(db, 'reservations', reservationId), {
        status: cancelled ? 'Cancelled' : 'PickedUp', updatedAt: serverTimestamp(),
    });
}

function getOrCreateCode(db, reservationId, code) {
    const ref = doc(db, 'pickupCodes', reservationId);
    return runTransaction(db, async (tx) => {
        const previous = await tx.get(ref);
        if (previous.exists()) return previous.get('code');
        tx.set(ref, { code });
        return code;
    });
}

function submitCode(db, reservationId, code) {
    const ref = doc(db, 'pickupAttempts', reservationId);
    return runTransaction(db, async (tx) => {
        const previous = await tx.get(ref);
        if (previous.exists()) {
            const slot = String((Number(previous.get('slot')) + 1) % 5);
            tx.update(ref, { code, slot, [`submittedAt.${slot}`]: serverTimestamp() });
        } else {
            tx.set(ref, { code, slot: '0', submittedAt: { '0': serverTimestamp() } });
        }
    });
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

test('seekers can read pickup instructions before reserving and guests only see public listing data', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    const guest = env.unauthenticatedContext().firestore();
    const text = 'Ask at the counter.\nUse the front entrance.';
    const data = listing({ publicPickupAddress: '82 Abay Avenue' });
    await assertSucceeds(publish(donor, 'with-note', data, undefined, text));
    await assertSucceeds(publish(donor, 'without-note', data));

    const guestListing = await assertSucceeds(getDocFromServer(doc(guest, 'listings/with-note')));
    assert.equal(guestListing.get('publicPickupAddress'), '82 Abay Avenue');
    assert.equal(guestListing.get('pickupInstructions'), undefined);
    const collectionPath = 'listingPickupInstructions';
    for (const db of [guest, donor, client('unapproved-donor'), client('approved-with-user-profile'), client('outsider')]) {
        await assertFails(getDocFromServer(doc(db, collectionPath, 'with-note')));
    }
    const instructions = await assertSucceeds(getDocFromServer(doc(buyer, collectionPath, 'with-note')));
    assert.equal(instructions.get('text'), text);
    const omitted = await assertSucceeds(getDocFromServer(doc(buyer, collectionPath, 'without-note')));
    assert.equal(omitted.exists(), false);
    await assertFails(getDocsFromServer(collection(buyer, collectionPath)));
});

test('pickup instructions are validated and can only be written with a new listing', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    const instructionsRef = (db, id) => doc(db, 'listingPickupInstructions', id);
    await assertSucceeds(publish(donor, 'with-note', listing(), undefined, 'А'.repeat(300)));
    for (const [id, text] of [['too-long', 'А'.repeat(301)], ['blank', ' \n '], ['number', 12], ['null', null]]) {
        await assertFails(publish(donor, id, listing(), undefined, text));
    }
    await assertFails(publish(donor, 'public-note', listing({ pickupInstructions: 'Ask at the counter.' })));
    await assertFails(publish(buyer, 'unapproved-note', listing({ ownerId: 'buyer' }), undefined, 'Ask at the counter.'));
    await assertFails(setDoc(instructionsRef(donor, 'no-listing'), { text: 'Ask at the counter.' }));
    await assertSucceeds(publish(donor, 'existing-listing'));
    await assertFails(setDoc(instructionsRef(donor, 'existing-listing'), { text: 'Late note.' }));
    await assertFails(updateDoc(instructionsRef(donor, 'with-note'), { text: 'Changed note.' }));
    await assertFails(deleteDoc(instructionsRef(donor, 'with-note')));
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
    await getOrCreateCode(winner, reservationId, '012345');
    await submitCode(donor, reservationId, '012345');
    await assertFails(finish(winner, 'food', reservationId, false));
    await assertFails(finish(loser, 'food', reservationId, true));
    await assertSucceeds(finish(donor, 'food', reservationId, false));
    assert.equal((await getDocFromServer(doc(winner, 'reservations', reservationId))).get('status'), 'PickedUp');
    await assertFails(getDocFromServer(doc(winner, 'pickupAddresses/food')));
    await assertFails(getDocFromServer(doc(winner, 'pickupCodes', reservationId)));
});

test('only the active seeker can create and read a stable private code', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    const guest = env.unauthenticatedContext().firestore();
    const codeRef = (db) => doc(db, 'pickupCodes', first);
    await publish(donor, 'food');
    await assertFails(setDoc(codeRef(buyer), { code: '012345' }));
    await reserve(buyer, 'buyer', 'food', first);
    await assertFails(setDoc(codeRef(buyer), { code: 123456 }));
    await assertFails(setDoc(codeRef(buyer), { code: '12345' }));
    await assertFails(setDoc(codeRef(donor), { code: '012345' }));
    const codes = await Promise.all([
        getOrCreateCode(buyer, first, '012345'),
        getOrCreateCode(client('buyer'), first, '067890'),
    ]);
    assert.equal(codes[0], codes[1]);
    assert.equal((await getDocFromServer(codeRef(buyer))).get('code'), codes[0]);
    for (const db of [guest, donor, client('buyer-b')]) {
        await assertFails(getDocFromServer(codeRef(db)));
    }
    await assertFails(getDocsFromServer(collection(buyer, 'pickupCodes')));
    await assertFails(updateDoc(codeRef(buyer), { code: '000000' }));
    await assertFails(deleteDoc(codeRef(buyer)));
    await assertFails(submitCode(client('other-donor'), first, codes[0]));
    await assertFails(submitCode(buyer, first, codes[0]));
});

test('handoff requires a correct committed submission and keeps both records reserved on failure', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    await publish(donor, 'food');
    await reserve(buyer, 'buyer', 'food', first);
    await getOrCreateCode(buyer, first, '012345');
    await assertFails(finish(donor, 'food', first, false));

    const attempt = doc(donor, 'pickupAttempts', first);
    const combined = writeBatch(donor);
    combined.set(attempt, { code: '012345', slot: '0', submittedAt: { '0': serverTimestamp() } });
    finishInBatch(combined, donor, 'food', first, false);
    await assertFails(combined.commit());
    assert.equal((await getDocFromServer(attempt)).exists(), false);

    await assertSucceeds(submitCode(donor, first, '111111'));
    await assertFails(finish(donor, 'food', first, false));
    assert.equal((await getDocFromServer(doc(donor, 'listings/food'))).get('status'), 'Reserved');
    assert.equal((await getDocFromServer(doc(buyer, 'reservations', first))).get('status'), 'Reserved');

    await assertSucceeds(submitCode(donor, first, '012345'));
    await assertFails(updateDoc(doc(donor, 'reservations', first), { status: 'PickedUp', updatedAt: serverTimestamp() }));
    await assertSucceeds(finish(donor, 'food', first, false));
    assert.equal((await getDocFromServer(doc(donor, 'listings/food'))).get('activeReservationId'), '');
    assert.equal((await getDocFromServer(doc(buyer, 'reservations', first))).get('status'), 'PickedUp');
    await assertFails(submitCode(donor, first, '012345'));
});

test('the rolling attempt limit uses server time and survives concurrent submissions', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    await publish(donor, 'food');
    await reserve(buyer, 'buyer', 'food', first);
    await getOrCreateCode(buyer, first, '012345');
    const attempt = doc(donor, 'pickupAttempts', first);
    for (let i = 0; i < 4; i++) {
        await assertSucceeds(submitCode(donor, first, '111111'));
    }
    const concurrent = await Promise.allSettled([
        submitCode(donor, first, '111111'),
        submitCode(client('donor'), first, '111111'),
    ]);
    assert.equal(concurrent.filter((result) => result.status === 'fulfilled').length, 1);
    await assertFails(updateDoc(attempt, { code: '012345' }));
    await assertFails(updateDoc(attempt, {
        code: '012345', slot: '0', 'submittedAt.0': Timestamp.fromMillis(Date.now() - 180_000),
    }));
    await assertFails(deleteDoc(attempt));
    await assertFails(submitCode(donor, first, '012345'));
    await assertFails(finish(donor, 'food', first, false));
    await env.withSecurityRulesDisabled(async (context) => {
        await updateDoc(doc(context.firestore(), 'pickupAttempts', first), {
            'submittedAt.0': Timestamp.fromMillis(Date.now() - 121_000),
        });
    });
    await assertSucceeds(submitCode(donor, first, '012345'));
    await assertSucceeds(finish(donor, 'food', first, false));
});

test('cancellation preserves the attempt and reopens the listing for another person', async () => {
    const donor = client('donor');
    const buyerA = client('buyer-a');
    const buyerB = client('buyer-b');
    await publish(donor, 'food');
    await reserve(buyerA, 'buyer-a', 'food', first);
    await getOrCreateCode(buyerA, first, '012345');
    await submitCode(donor, first, '012345');
    await assertFails(updateDoc(doc(donor, 'listings/food'), { status: 'Withdrawn', activeReservationId: '' }));
    await assertFails(updateDoc(doc(buyerA, 'reservations', first), { status: 'Cancelled', updatedAt: serverTimestamp() }));
    await assertSucceeds(finish(buyerA, 'food', first, true));
    await assertFails(getDocFromServer(doc(buyerA, 'pickupAddresses/food')));
    await assertFails(getDocFromServer(doc(buyerA, 'pickupCodes', first)));
    await assertSucceeds(reserve(buyerB, 'buyer-b', 'food', second));
    assert.equal((await getDocFromServer(doc(buyerA, 'reservations', first))).get('status'), 'Cancelled');
    await assertFails(finish(buyerA, 'food', first, true));
    await assertFails(finish(donor, 'food', first, false));
    await getOrCreateCode(buyerB, second, '067890');
    await submitCode(donor, second, '012345');
    await assertFails(finish(donor, 'food', second, false));
    await submitCode(donor, second, '067890');
    await assertSucceeds(finish(donor, 'food', second, false));
});

test('pickup actions respect server time', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    await publish(donor, 'future', listing({ pickupStart: Timestamp.fromMillis(Date.now() + 120_000) }));
    await reserve(buyer, 'buyer', 'future', first);
    await assertSucceeds(getOrCreateCode(buyer, first, '012345'));
    await assertFails(submitCode(donor, first, '012345'));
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
    await assertFails(getOrCreateCode(buyer, second, '012345'));
    await assertFails(submitCode(donor, second, '012345'));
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

test('inbox retains booking time through cancellation and supports older clients', async () => {
    const owner = client('donor');
    const buyer = client('buyer');
    await publish(owner, 'bread');
    await assertFails(reserve(buyer, 'buyer', 'bread', first, { createdAt: Timestamp.fromMillis(1) }));
    await assertSucceeds(reserve(buyer, 'buyer', 'bread', first));
    const ref = doc(buyer, 'reservations', first);
    const booked = (await getDocFromServer(ref)).get('createdAt');
    const forged = writeBatch(buyer);
    finishInBatch(forged, buyer, 'bread', first, true);
    forged.update(ref, { createdAt: Timestamp.fromMillis(1) });
    await assertFails(forged.commit());
    await finish(buyer, 'bread', first, true);
    assert.ok(booked.isEqual((await getDocFromServer(ref)).get('createdAt')));
    await assertSucceeds(reserve(buyer, 'buyer', 'bread', second, {}));
    const history = query(collection(owner, 'reservations'), where('ownerId', '==', 'donor'));
    assert.equal((await getDocsFromServer(history)).size, 2);
    await assertSucceeds(finish(buyer, 'bread', second, true));
});

test('only the account owner can see and mark inbox entries read', async () => {
    const path = 'users/buyer/notificationReads/reservation-confirmed';
    const owner = client('buyer');
    const marker = doc(owner, path);
    const mark = { readAt: serverTimestamp() };
    await assertSucceeds(setDoc(marker, mark));
    await assertSucceeds(setDoc(marker, mark));
    await assertSucceeds(getDocsFromServer(collection(owner, 'users/buyer/notificationReads')));
    await assertFails(setDoc(marker, { extra: true, ...mark }));
    for (const db of [client('donor'), client('buyer-a'), env.unauthenticatedContext().firestore()]) {
        await assertFails(getDocFromServer(doc(db, path)));
        await assertFails(setDoc(doc(db, path), mark));
    }
});

test('profile edits preserve account type, private fields and public storefront identity', async () => {
    const buyer = client('buyer');
    const donor = client('donor');
    const profile = doc(buyer, 'users/buyer');
    await updateDoc(profile, { email: 'buyer@example.com', fcmToken: 'test', createdAt: serverTimestamp() });
    const original = (await getDocFromServer(profile)).data();
    await assertSucceeds(updateDoc(profile, { displayName: 'New name' }));
    assert.deepEqual((await getDocFromServer(profile)).data(), { ...original, displayName: 'New name' });
    await assertFails(updateDoc(profile, { accountType: 'business' }));
    await assertFails(updateDoc(doc(donor, 'users/buyer'), { displayName: 'Wrong account' }));
    await assertFails(getDocFromServer(doc(buyer, 'users/donor')));
    await assertSucceeds(updateDoc(doc(donor, 'users/donor'), {
        businessType: 'Bakery', address: '82 Abay Avenue',
    }));
    const approval = doc(donor, 'pilotBusinesses/donor');
    await assertFails(updateDoc(approval, { businessName: 'Renamed' }));
    await assertFails(deleteDoc(approval));
    assert.equal((await getDocFromServer(approval)).get('businessName'), 'Golden Crumb');
    await assertFails(setDoc(doc(buyer, 'pilotBusinesses/buyer'), { businessName: 'New shop' }));
});

test('photo is public by ID, immutable and survives reservation changes', async () => {
    const donor = client('donor');
    const guest = env.unauthenticatedContext().firestore();
    const data = { jpeg: Bytes.fromUint8Array(new Uint8Array(153600)) };
    await assertSucceeds(publish(donor, 'food', listing({hasPhoto: true}), undefined, 'Counter', data));
    const photo = doc(donor, 'listingPhotos/food');
    const snap = await assertSucceeds(getDocFromServer(doc(guest, 'listingPhotos/food')));
    assert.equal(snap.get('jpeg').toUint8Array().length, 153600);
    await assertFails(getDocsFromServer(collection(guest, 'listingPhotos')));
    await assertFails(updateDoc(photo, {jpeg: Bytes.fromBase64String('YQ==')}));
    await assertFails(deleteDoc(photo));
    await assertFails(updateDoc(doc(donor, 'listings/food'), {hasPhoto: false}));
    const buyer = client('buyer');
    await assertSucceeds(reserve(buyer, 'buyer', 'food', first));
    await assertSucceeds(finish(buyer, 'food', first, true));
});

test('only an approved publisher can attach bounded bytes during creation', async () => {
    const donor = client('donor');
    const data = listing({hasPhoto: true});
    const photo = {jpeg: Bytes.fromBase64String('YQ==')};
    await assertFails(setDoc(doc(donor, 'listingPhotos/orphan'), photo));
    await assertFails(publish(client('buyer'), 'food', data, undefined, undefined, photo));
    await assertFails(publish(donor, 'food', listing(), undefined, undefined, photo));
    for (const invalid of [undefined, {jpeg: 'text'}, {...photo, extra: true},
        {jpeg: Bytes.fromUint8Array(new Uint8Array(0))},
        {jpeg: Bytes.fromUint8Array(new Uint8Array(153601))}]) {
        await assertFails(publish(donor, 'food', data, undefined, undefined, invalid));
    }
    await assertSucceeds(publish(donor, 'food'));
    await assertFails(setDoc(doc(donor, 'listingPhotos/food'), photo));
});

test('approved owner edits available food, preserves reservation history and can still withdraw', async () => {
    const donor = client('donor');
    const buyer = client('buyer');
    const ref = doc(donor, 'listings/food');
    await publish(donor, 'food');
    const changes = {
        title: 'Soup', description: 'One bowl', category: 'Meals',
        pickupStart: Timestamp.fromMillis(Date.now() + 60_000),
        pickupEnd: Timestamp.fromMillis(Date.now() + 900_000),
    };
    await assertSucceeds(updateDoc(ref, changes));
    const updated = await getDocFromServer(doc(buyer, 'listings/food'));
    for (const [key, value] of Object.entries(changes)) assert.deepEqual(updated.get(key), value);
    await assertSucceeds(reserve(buyer, 'buyer', 'food', first));
    await assertFails(updateDoc(ref, { title: 'Reserved food' }));
    await assertSucceeds(finish(buyer, 'food', first, true));
    await assertSucceeds(updateDoc(ref, { title: 'Tomato soup' }));
    assert.equal((await getDocFromServer(doc(buyer, 'reservations', first))).get('title'), 'Soup');
    await assertSucceeds(updateDoc(ref, { status: 'Withdrawn' }));
    await assertFails(updateDoc(ref, { title: 'Withdrawn food' }));
});

test('edits reject non-owners, revoked approval, invalid details and changes to protected fields', async () => {
    const donor = client('donor');
    const ref = doc(donor, 'listings/food');
    await publish(donor, 'food');
    for (const db of [client('other-donor'), client('buyer'), env.unauthenticatedContext().firestore()]) {
        await assertFails(updateDoc(doc(db, 'listings/food'), { title: 'Changed' }));
    }
    for (const patch of [
        { title: ' ' }, { title: 'a'.repeat(101) }, { description: 'b'.repeat(1001) },
        { category: 'Unknown' }, { pickupStart: Timestamp.fromMillis(Date.now() + 999_000) },
        { pickupEnd: Timestamp.fromMillis(Date.now() - 1000) }, { pickupEnd: 'tomorrow' },
        { publicPickupAddress: 'Changed' }, { latitudeCell: 0 }, { hasPhoto: true },
        { ownerId: 'other-donor' }, { giverName: 'Fake' }, { activeReservationId: first },
        { status: 'Withdrawn', title: 'Mixed update' },
    ]) await assertFails(updateDoc(ref, patch));
    await env.withSecurityRulesDisabled(ctx => deleteDoc(doc(ctx.firestore(), 'pilotBusinesses/donor')));
    await assertFails(updateDoc(ref, { title: 'No approval' }));
});

test('an edit cannot reopen expired, picked-up or inconsistently reserved listings', async () => {
    const donor = client('donor');
    for (const [id, fields] of [
        ['expired', { pickupEnd: Timestamp.fromMillis(Date.now() - 1000) }],
        ['completed', { status: 'PickedUp' }],
        ['linked', { activeReservationId: first }],
    ]) {
        await env.withSecurityRulesDisabled(ctx => setDoc(doc(ctx.firestore(), 'listings', id), listing(fields)));
        await assertFails(updateDoc(doc(donor, 'listings', id), {
            title: 'Reopened', pickupEnd: Timestamp.fromMillis(Date.now() + 900_000),
        }));
    }
});
