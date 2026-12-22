const assert = require("node:assert/strict");
const {randomUUID} = require("node:crypto");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");

const projectId = "demo-stokdigi";
process.env.FIRESTORE_EMULATOR_HOST = "127.0.0.1:8080";
initializeApp({projectId});
const database = getFirestore();
const authUrl = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo-key";
const callUrl = "http://127.0.0.1:5001/demo-stokdigi/us-central1/operate";

async function post(url, body, token) {
  const headers = {"Content-Type": "application/json"};
  if (token) headers.Authorization = "Bearer " + token;
  const response = await fetch(url, {
    method: "POST", headers, body: JSON.stringify(body), signal: AbortSignal.timeout(30_000),
  });
  return {status: response.status, body: await response.json()};
}

async function register() {
  const result = await post(authUrl, {
    email: randomUUID() + "@example.com", password: randomUUID(), returnSecureToken: true,
  });
  assert.equal(result.status, 200, JSON.stringify(result.body));
  return result.body;
}

async function main() {
  const owner = await register();
  const profile = database.collection("owners").doc(owner.localId);
  const profileUrl = "http://127.0.0.1:8080/v1/projects/" + projectId +
    "/databases/(default)/documents/owners/" + owner.localId;
  const response = await fetch(profileUrl, {
    method: "PATCH",
    headers: {"Content-Type": "application/json", Authorization: "Bearer " + owner.idToken},
    body: JSON.stringify({fields: {
      name: {stringValue: "Pemilik Demo"}, business: {stringValue: "StokDigi Demo"},
      email: {stringValue: owner.email}, phone: {stringValue: "628123456789"},
    }}),
  });
  assert.equal(response.status, 200, await response.text());

  const other = await register();
  const forbidden = await fetch(profileUrl, {headers: {Authorization: "Bearer " + other.idToken}});
  assert.equal(forbidden.status, 403);

  async function call(action, fields = {}, id = randomUUID(), expected = 200) {
    const {status, body} = await post(callUrl, {data: {id, action, ...fields}}, owner.idToken);
    assert.equal(status, expected, JSON.stringify(body));
    return body.result;
  }

  const {id: materialId} = await call("saveItem", {
    name: "Katun", unit: "meter", stock: 10, minimum: 5, buyPrice: 10000,
  });
  const directWrite = await fetch(profileUrl + "/items/" + materialId, {
    method: "PATCH",
    headers: {"Content-Type": "application/json", Authorization: "Bearer " + owner.idToken},
    body: JSON.stringify({fields: {stock: {integerValue: "999"}}}),
  });
  assert.equal(directWrite.status, 403);

  const {id: editedItemId} = await call("saveItem", {
    name: "Bahan uji edit", unit: "meter", stock: 10, minimum: 0,
  });
  const editId = randomUUID();
  const edit = {
    itemId: editedItemId, name: "Bahan setelah edit", unit: "meter",
    stock: 7, expectedStock: 10, minimum: 0,
  };
  await call("saveItem", edit, editId);
  await call("saveItem", edit, editId);
  await call("saveItem", {...edit, name: "Edit kedaluwarsa", stock: 8}, randomUUID(), 400);
  const editedItem = await profile.collection("items").doc(editedItemId).get();
  assert.equal(editedItem.get("stock"), 7);
  assert.equal(editedItem.get("name"), edit.name);
  const movements = profile.collection("movements");
  const correction = await movements.doc(editId).get();
  assert.equal(correction.get("itemId"), editedItemId);
  assert.equal(correction.get("change"), -3);
  assert.equal(correction.get("balance"), 7);
  assert.equal((await movements.where("itemId", "==", editedItemId).get()).size, 2);

  const {id: orderId} = await call("createOrder", {
    name: "Seragam", customer: "Pelanggan", quantity: 2, unitPrice: 100000,
    materialId, materialQuantity: 6, deadline: "2027-01-02", paymentMode: "deposit",
    paid: 50000, channels: ["email", "whatsapp"], email: owner.email, phone: "628123456789",
  });
  const material = profile.collection("items").doc(materialId);
  for (const stage of ["preparation", "production", "ready"]) {
    await call("advanceOrder", {orderId, stage});
    assert.equal((await material.get()).get("stock"), 10);
  }
  const completeId = randomUUID();
  await call("advanceOrder", {orderId, stage: "completed"}, completeId);
  await call("advanceOrder", {orderId, stage: "completed"}, completeId);
  assert.equal((await material.get()).get("stock"), 4);
  const orderRef = profile.collection("orders").doc(orderId);
  assert.equal((await orderRef.get()).get("paid"), 50000);
  await call("orderPayment", {orderId, amount: 150000});
  assert.equal((await orderRef.get()).get("paid"), 200000);

  const {id: shortOrder} = await call("createOrder", {
    name: "Pesanan berikutnya", customer: "Pelanggan", quantity: 2, unitPrice: 100000,
    materialId, materialQuantity: 6, deadline: "2027-01-02", paymentMode: "full", paid: 0, channels: [],
  });
  for (const stage of ["preparation", "production", "ready"]) {
    await call("advanceOrder", {orderId: shortOrder, stage});
  }
  await call("advanceOrder", {orderId: shortOrder, stage: "completed"}, randomUUID(), 400);
  assert.equal((await profile.collection("orders").doc(shortOrder).get()).get("stage"), "ready");
  assert.equal((await material.get()).get("stock"), 4);

  const restockFields = {supplier: "Supplier Demo", itemId: materialId, quantity: 5, unitPrice: 20000};
  await call("createRestock", {...restockFields, mode: "invalid", deposit: 0}, randomUUID(), 400);
  await call("createRestock", {
    ...restockFields, mode: "ekspedisi", courier: "Kurir Demo", tracking: "DEMO-1", deposit: 100001,
  }, randomUUID(), 400);
  for (const {label, ...restock} of [
    {mode: "ekspedisi", label: "Ekspedisi", courier: "Kurir Demo", tracking: "DEMO-1", deposit: 30000},
    {mode: "kurir_toko", label: "Kurir Toko", eta: "2027-01-01", deposit: 0},
    {mode: "instan", label: "Instan", eta: "2027-01-01", deposit: 0},
    {mode: "ambil_sendiri", label: "Ambil Sendiri", eta: "2027-01-01", deposit: 0},
  ]) {
    const {id: restockId} = await call("createRestock", {...restockFields, ...restock});
    const saved = await profile.collection("restocks").doc(restockId).get();
    assert.equal(saved.get("mode"), label);
    assert.equal(saved.get("tracking"), restock.tracking ?? "");
    const before = (await material.get()).get("stock");
    const deposited = (await profile.collection("ledger").where("sourceId", "==", restockId).get()).docs;
    assert.equal(deposited.reduce((sum, entry) => sum + entry.get("amount"), 0), restock.deposit);
    for (const stage of ["processing", "shipping"]) await call("advanceRestock", {restockId, stage});
    assert.equal((await material.get()).get("stock"), before);
    const receipt = randomUUID();
    await call("advanceRestock", {restockId, stage: "received"}, receipt);
    await call("advanceRestock", {restockId, stage: "received"}, receipt);
    assert.equal((await material.get()).get("stock"), before + 5);
    const posted = (await profile.collection("ledger").where("sourceId", "==", restockId).get()).docs;
    assert.equal(posted.reduce((sum, entry) => sum + entry.get("amount"), 0), 100000);
  }

  await call("manualTransaction", {direction: "out", category: "Operasional", amount: 20000, note: "Demo"});
  await call("archiveItem", {itemId: materialId}, randomUUID(), 400);
  const {id: emptyItemId} = await call("saveItem", {
    name: "Bahan kosong", unit: "pcs", stock: 0, minimum: 0,
  });
  await call("archiveItem", {itemId: emptyItemId});
  assert.equal((await profile.collection("items").doc(emptyItemId).get()).get("archived"), true);
  const entries = (await profile.collection("ledger").get()).docs;
  const signed = entries.reduce((sum, entry) => sum + entry.get("amount") *
    (entry.get("direction") === "in" ? 1 : -1), 0);
  assert.equal(signed, -220000);

  const alerts = (await profile.collection("alerts").get()).docs;
  assert.equal(alerts.filter(entry => entry.get("type") === "stock").length, 1);
  const deliveryQuery = database.collection("notificationDeliveries").where("ownerId", "==", owner.localId);
  let deliveries = [];
  for (let attempt = 0; attempt < 30; attempt++) {
    deliveries = (await deliveryQuery.get()).docs;
    if (deliveries.length === 8 && deliveries.every(entry => entry.get("state") === "simulated")) break;
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  assert.equal(deliveries.length, 8);
  assert.deepEqual(new Set(deliveries.map(entry => entry.get("channel"))), new Set(["whatsapp", "email"]));
  assert.deepEqual(new Set(deliveries.map(entry => entry.get("state"))), new Set(["simulated"]));
  console.log("Verified owner isolation, ledger, fulfillment, supplier modes, repeated requests, archive and simulated notification delivery.");
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
}).finally(() => database.terminate());
