const {randomUUID} = require("node:crypto");
const {initializeApp} = require("firebase-admin/app");
const {FieldValue, getFirestore} = require("firebase-admin/firestore");
const {HttpsError, onCall} = require("firebase-functions/v2/https");
const {onDocumentCreated} = require("firebase-functions/v2/firestore");
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {defineSecret, defineString} = require("firebase-functions/params");
const {
  ORDER_STAGES, RESTOCK_STAGES, orderPaymentDelta, supplierPaymentDelta, aggregateStockMovements,
} = require("./business");
const {sendWhatsApp, sendEmail} = require("./providers");

initializeApp();
const db = getFirestore();
const fonnteToken = defineSecret("FONNTE_TOKEN");
const brevoKey = defineSecret("BREVO_API_KEY");
const brevoSender = defineString("BREVO_SENDER_EMAIL", {default: ""});
const demoWhatsApp = defineString("DEMO_WHATSAPP_NUMBER", {default: ""});
const demoEmail = defineString("DEMO_EMAIL_ADDRESS", {default: ""});
const stamp = () => FieldValue.serverTimestamp();

function recordId(value) {
  if (typeof value !== "string" || !/^[A-Za-z0-9_-]{1,100}$/.test(value)) {
    throw new HttpsError("invalid-argument", "ID data tidak valid.");
  }
  return value;
}

function inputText(value, required = true, limit = 180) {
  const text = typeof value === "string" ? value.trim() : "";
  if ((required && !text) || text.length > limit) {
    throw new HttpsError("invalid-argument", "Periksa isian formulir.");
  }
  return text;
}

function amount(value, minimum = 0) {
  if (!Number.isSafeInteger(value) || value < minimum) {
    throw new HttpsError("invalid-argument", "Periksa jumlah atau nominal.");
  }
  return value;
}

function calculation(callback) {
  try {
    return callback();
  } catch (error) {
    throw new HttpsError("failed-precondition", error.message);
  }
}

function date(value, required = true) {
  const day = inputText(value, required, 10);
  if (!day) return "";
  const ms = Date.parse(day + "T00:00:00Z");
  if (!/^\d{4}-\d{2}-\d{2}$/.test(day) || !Number.isFinite(ms) ||
      new Date(ms).toISOString().slice(0, 10) !== day) {
    throw new HttpsError("invalid-argument", "Tanggal tidak valid.");
  }
  return day;
}

function channels(value) {
  if (!Array.isArray(value)) return [];
  return [...new Set(value.filter(channel => channel === "whatsapp" || channel === "email"))];
}

function phone(value) {
  const input = typeof value === "string" ? value.trim().replace(/[\s()-]/g, "") : "";
  const digits = input.replace(/^\+/, "").replace(/^0/, "62");
  return /^\d{8,15}$/.test(digits) ? digits : "";
}

function email(value) {
  return typeof value === "string" && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)
    ? value : "";
}

function requireContacts(selected, whatsapp, address) {
  if ((selected.includes("whatsapp") && !whatsapp) ||
      (selected.includes("email") && !address)) {
    throw new HttpsError("invalid-argument", "Isi kontak sesuai kanal notifikasi yang dipilih.");
  }
}

function ledger(tx, owner, id, direction, category, value, sourceId, note) {
  if (value === 0) return;
  tx.create(owner.collection("ledger").doc(id), {
    direction, category, amount: value, sourceId, note, createdAt: stamp(),
  });
}

function notify(tx, owner, id, {type, title, message, sourceId, recipients, inbox = true}) {
  if (inbox) tx.create(owner.collection("alerts").doc(id), {
    type, title, message, sourceId, createdAt: stamp(),
  });
  for (const [channel, target] of Object.entries(recipients)) {
    if (target) tx.create(db.collection("notificationDeliveries").doc(owner.id + "_" + id + "_" + channel), {
      ownerId: owner.id,
      channel, target, title, message, state: "queued", attempts: 0, createdAt: stamp(),
    });
  }
}

function route(selected, whatsapp, address) {
  return {
    whatsapp: selected.includes("whatsapp") ? whatsapp : "",
    email: selected.includes("email") ? address : "",
  };
}

async function getData(tx, ref) {
  const snapshot = await tx.get(ref);
  if (!snapshot.exists) throw new HttpsError("not-found", "Data tidak ditemukan.");
  return snapshot.data();
}

function updateStock(tx, owner, movementId, ref, item, nextStock, profile, note, details = {}) {
  tx.update(ref, {...details, stock: nextStock, updatedAt: stamp()});
  tx.create(owner.collection("movements").doc(movementId), {
    itemId: ref.id, name: item.name, change: nextStock - item.stock, balance: nextStock,
    unit: item.unit, note, createdAt: stamp(),
  });
  if (nextStock <= item.minimum && nextStock < item.stock) {
    notify(tx, owner, movementId + "_low", {
      type: "stock", title: item.name + " menipis", sourceId: ref.id,
      message: "Stok " + item.name + " tersisa " + nextStock + " " + item.unit + ".",
      recipients: route(channels(profile.channels), phone(profile.phone), email(profile.email)),
    });
  }
}

const orderLabels = {
  pending: "Menunggu Diproses", preparation: "Bahan Disiapkan",
  production: "Sedang Diproduksi", ready: "Siap Diambil / Dikirim", completed: "Selesai",
};

exports.operate = onCall(async request => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Masuk kembali.");
  const data = request.data || {};
  const op = recordId(data.id);
  const owner = db.collection("owners").doc(request.auth.uid);
  const operation = owner.collection("operations").doc(op);
  return db.runTransaction(async tx => {
    const existing = await tx.get(operation);
    if (existing.exists) {
      if (existing.get("action") !== data.action) {
        throw new HttpsError("already-exists", "ID tindakan sudah dipakai.");
      }
      return existing.get("result");
    }
    const profile = await getData(tx, owner);
    const result = await operate(tx, owner, profile, op, data);
    tx.create(operation, {action: data.action, result, createdAt: stamp()});
    return result;
  });
});

async function operate(tx, owner, profile, op, data) {
  switch (data.action) {
    case "preferences": {
      const selected = channels(data.channels);
      const whatsapp = phone(data.phone);
      const address = email(data.email);
      requireContacts(selected, whatsapp, address);
      tx.update(owner, {phone: whatsapp, email: address, channels: selected, updatedAt: stamp()});
      return {id: owner.id};
    }
    case "saveItem": {
      const ref = owner.collection("items").doc(data.itemId ? recordId(data.itemId) : op);
      const item = {
        name: inputText(data.name), sku: inputText(data.sku, false), unit: inputText(data.unit),
        location: inputText(data.location, false), minimum: amount(data.minimum),
        buyPrice: amount(data.buyPrice ?? 0), sellPrice: amount(data.sellPrice ?? 0),
        updatedAt: stamp(),
      };
      if (data.itemId) {
        const current = await getData(tx, ref);
        if (current.archived) throw new HttpsError("failed-precondition", "Item telah diarsipkan.");
        const nextStock = data.stock == null ? current.stock : amount(data.stock);
        const expectedStock = data.expectedStock == null ? null : amount(data.expectedStock);
        if (nextStock !== current.stock && nextStock !== expectedStock) {
          if (expectedStock !== current.stock) {
            throw new HttpsError("failed-precondition", "Stok sudah berubah. Buka kembali bahan untuk memperbarui stok.");
          }
          updateStock(tx, owner, op, ref, {...item, stock: current.stock}, nextStock, profile,
            "Penyesuaian stok", item);
        } else {
          tx.update(ref, item);
        }
      } else {
        item.stock = amount(data.stock);
        tx.create(ref, item);
        if (item.stock > 0) tx.create(owner.collection("movements").doc(op), {
          itemId: ref.id, name: item.name, change: item.stock, balance: item.stock,
          unit: item.unit, note: "Stok awal", createdAt: stamp(),
        });
      }
      return {id: ref.id};
    }
    case "archiveItem": {
      const ref = owner.collection("items").doc(recordId(data.itemId));
      const item = await getData(tx, ref);
      const orders = await tx.get(owner.collection("orders").where("materialId", "==", ref.id));
      const restocks = await tx.get(owner.collection("restocks").where("itemId", "==", ref.id));
      if (item.stock !== 0 || orders.docs.some(order => order.get("stage") !== "completed") ||
          restocks.docs.some(restock => restock.get("stage") !== "received")) {
        throw new HttpsError("failed-precondition", "Stok harus kosong dan tidak terpakai pada pesanan aktif.");
      }
      tx.update(ref, {archived: true, updatedAt: stamp()});
      return {id: ref.id};
    }
    case "adjustStock": {
      const ref = owner.collection("items").doc(recordId(data.itemId));
      const item = await getData(tx, ref);
      if (item.archived) throw new HttpsError("failed-precondition", "Item telah diarsipkan.");
      if (!["in", "out"].includes(data.direction)) {
        throw new HttpsError("invalid-argument", "Jenis perubahan tidak valid.");
      }
      const delta = amount(data.quantity, 1) * (data.direction === "out" ? -1 : 1);
      const next = calculation(() => aggregateStockMovements(
        [{productId: ref.id, quantity: delta}], {[ref.id]: item.stock},
      ));
      updateStock(tx, owner, op, ref, item, next[ref.id], profile, inputText(data.note, false));
      return {id: ref.id};
    }
    case "manualTransaction": {
      const direction = data.direction;
      const category = inputText(data.category);
      const choices = {
        in: ["Penjualan Produk", "DP Pesanan", "Pelunasan", "Lainnya"],
        out: ["Pembelian Bahan", "Operasional", "Gaji", "Lainnya"],
      };
      if (!Object.hasOwn(choices, direction) || !choices[direction].includes(category)) {
        throw new HttpsError("invalid-argument", "Kategori tidak valid.");
      }
      ledger(tx, owner, op, direction, category, amount(data.amount, 1), "", inputText(data.note, false));
      return {id: op};
    }
    case "createOrder": {
      const materialId = recordId(data.materialId);
      const material = await getData(tx, owner.collection("items").doc(materialId));
      if (material.archived) throw new HttpsError("failed-precondition", "Item telah diarsipkan.");
      const materialQuantity = amount(data.materialQuantity, 1);
      const quantity = amount(data.quantity, 1);
      const unitPrice = amount(data.unitPrice, 1);
      const total = amount(quantity * unitPrice, 1);
      const paid = amount(data.paid ?? 0);
      const paymentMode = data.paymentMode;
      if (!["deposit", "full"].includes(paymentMode) ||
          (paymentMode === "full" && paid !== 0 && paid !== total) ||
          (paymentMode === "deposit" && (paid <= 0 || paid >= total))) {
        throw new HttpsError("invalid-argument", "Nominal sesuai jenis pembayaran diperlukan.");
      }
      const selected = data.channels == null ? channels(profile.channels) : channels(data.channels);
      const whatsapp = phone(data.phone);
      const address = email(data.email);
      requireContacts(selected, whatsapp, address);
      const order = {
        code: "PO-" + op.slice(0, 8).toUpperCase(), name: inputText(data.name),
        customer: inputText(data.customer), phone: whatsapp, email: address,
        quantity, unitPrice, total, paid, paymentMode, materialId, materialQuantity,
        materialName: material.name, materialUnit: material.unit, deadline: date(data.deadline),
        note: inputText(data.note, false, 500), channels: selected, stage: "pending",
        history: [{stage: "pending", note: "", at: Date.now()}], createdAt: stamp(),
      };
      tx.create(owner.collection("orders").doc(op), order);
      ledger(tx, owner, op, "in", paymentMode === "deposit" ? "DP Pesanan" : "Penjualan Produk",
        paid, op, order.code);
      return {id: op};
    }
    case "orderPayment": {
      const ref = owner.collection("orders").doc(recordId(data.orderId));
      const order = await getData(tx, ref);
      const payment = amount(data.amount, 1);
      if (payment !== order.total - order.paid) {
        throw new HttpsError("failed-precondition", "Nominal pelunasan sudah berubah.");
      }
      const result = calculation(() => orderPaymentDelta(order.total, order.paid, payment));
      tx.update(ref, {paid: result.paidAfter, updatedAt: stamp()});
      ledger(tx, owner, op, "in", order.paid > 0 ? "Pelunasan" : "Penjualan Produk",
        payment, ref.id, order.code);
      notify(tx, owner, op + "_payment", {
        type: "finance", title: "Pembayaran diterima · " + order.code, sourceId: ref.id,
        message: "Pembayaran pesanan " + order.name + " telah dicatat.", recipients: {},
      });
      return {id: ref.id};
    }
    case "advanceOrder": {
      const ref = owner.collection("orders").doc(recordId(data.orderId));
      const order = await getData(tx, ref);
      const current = ORDER_STAGES.indexOf(order.stage);
      const stage = current < 0 ? null : ORDER_STAGES[current + 1];
      if (!stage || stage !== data.stage) {
        throw new HttpsError("failed-precondition", "Tahap pesanan sudah berubah.");
      }
      if (stage === "completed") {
        const itemRef = owner.collection("items").doc(order.materialId);
        const item = await getData(tx, itemRef);
        const next = calculation(() => aggregateStockMovements(
          [{productId: itemRef.id, quantity: -order.materialQuantity}], {[itemRef.id]: item.stock},
        ));
        updateStock(tx, owner, op, itemRef, item, next[itemRef.id], profile, order.code);
      }
      const note = inputText(data.note, false, 500);
      tx.update(ref, {
        stage, history: [...order.history, {stage, note, at: Date.now()}], updatedAt: stamp(),
      });
      notify(tx, owner, op + "_progress", {
        type: "order", title: order.code + " · " + orderLabels[stage], sourceId: ref.id,
        message: "Halo " + order.customer + ", pesanan " + order.name + " di " +
          profile.business + " kini " + orderLabels[stage] + ".",
        recipients: route(order.channels, order.phone, order.email),
      });
      return {id: ref.id};
    }
    case "createRestock": {
      const itemId = recordId(data.itemId);
      const item = await getData(tx, owner.collection("items").doc(itemId));
      if (item.archived) throw new HttpsError("failed-precondition", "Item telah diarsipkan.");
      const modeKey = inputText(data.mode).toLowerCase().replaceAll("_", " ");
      const mode = new Map([
        ["ekspedisi", "Ekspedisi"], ["kurir toko", "Kurir Toko"],
        ["instan", "Instan"], ["ambil sendiri", "Ambil Sendiri"],
      ]).get(modeKey);
      if (!mode) {
        throw new HttpsError("invalid-argument", "Metode pengiriman tidak valid.");
      }
      const quantity = amount(data.quantity, 1);
      const total = amount(quantity * amount(data.unitPrice, 1), 1);
      const deposit = amount(data.deposit);
      if (deposit > total) {
        throw new HttpsError("invalid-argument", "DP tidak boleh melebihi total pembelian.");
      }
      const tracked = mode === "Ekspedisi";
      const restock = {
        supplier: inputText(data.supplier), itemId, itemName: item.name, unit: item.unit,
        quantity, total, deposit, paid: deposit, mode, stage: "created",
        courier: tracked ? inputText(data.courier) : "",
        tracking: tracked ? inputText(data.tracking) : "",
        eta: date(data.eta, !tracked), createdAt: stamp(),
      };
      tx.create(owner.collection("restocks").doc(op), restock);
      ledger(tx, owner, op, "out", "Pembelian Bahan", deposit, op, "DP · " + restock.supplier);
      return {id: op};
    }
    case "advanceRestock": {
      const ref = owner.collection("restocks").doc(recordId(data.restockId));
      const restock = await getData(tx, ref);
      const current = RESTOCK_STAGES.indexOf(restock.stage);
      const stage = current < 0 ? null : RESTOCK_STAGES[current + 1];
      if (!stage || stage !== data.stage) {
        throw new HttpsError("failed-precondition", "Tahap restock sudah berubah.");
      }
      if (stage === "received") {
        const itemRef = owner.collection("items").doc(restock.itemId);
        const item = await getData(tx, itemRef);
        const next = calculation(() => aggregateStockMovements(
          [{productId: itemRef.id, quantity: restock.quantity}], {[itemRef.id]: item.stock},
        ));
        const due = calculation(() => supplierPaymentDelta(restock.total, restock.deposit,
          restock.paid - restock.deposit));
        updateStock(tx, owner, op, itemRef, item, next[itemRef.id], profile, restock.supplier);
        ledger(tx, owner, op, "out", "Pembelian Bahan", due.expenseAtReceipt,
          ref.id, "Barang diterima · " + restock.supplier);
        tx.update(ref, {stage, paid: restock.total, updatedAt: stamp()});
      } else {
        tx.update(ref, {stage, updatedAt: stamp()});
      }
      return {id: ref.id};
    }
    default:
      throw new HttpsError("invalid-argument", "Tindakan tidak dikenal.");
  }
}

exports.deliverNotification = onDocumentCreated({
  document: "notificationDeliveries/{deliveryId}",
  secrets: [fonnteToken, brevoKey],
}, async event => {
  if (event.data) await deliver(event.data.ref);
});

exports.retryNotifications = onSchedule({
  schedule: "every 5 minutes",
  secrets: [fonnteToken, brevoKey],
}, async () => {
  const queue = db.collection("notificationDeliveries");
  const snapshot = await queue.where("state", "in", ["queued", "retry"]).limit(25).get();
  await Promise.all(snapshot.docs.map(document => deliver(document.ref)));
  const pending = await queue.where("state", "==", "sending").limit(25).get();
  const cutoff = Date.now() - 10 * 60_000;
  await Promise.all(pending.docs.map(document => db.runTransaction(async tx => {
    const current = await tx.get(document.ref);
    if (current.get("state") === "sending" && current.get("updatedAt")?.toMillis() < cutoff) {
      tx.update(document.ref, {state: "uncertain", updatedAt: stamp()});
    }
  })));
});

async function deliver(ref) {
  const attemptId = randomUUID();
  const delivery = await db.runTransaction(async tx => {
    const snapshot = await tx.get(ref);
    const info = snapshot.data();
    if (!info || !["queued", "retry"].includes(info.state)) return null;
    tx.update(ref, {state: "sending", attemptId, attempts: info.attempts + 1, updatedAt: stamp()});
    return info;
  });
  if (!delivery) return;
  const emulated = process.env.FUNCTIONS_EMULATOR === "true";
  const localLiveSend = emulated
    && process.env.GCLOUD_PROJECT === "demo-stokdigi"
    && process.env.STOKDIGI_LOCAL_LIVE_SEND === "true";
  if (emulated && !localLiveSend) {
    await ref.update({state: "simulated", updatedAt: stamp()});
    return;
  }
  const isWhatsApp = delivery.channel === "whatsapp";
  const normalizeContact = isWhatsApp ? phone : email;
  const target = normalizeContact(delivery.target);
  const approvedContact = isWhatsApp ? demoWhatsApp : demoEmail;
  const allowed = localLiveSend || target.toLowerCase() === normalizeContact(approvedContact.value()).toLowerCase();
  if (!target || !allowed) {
    await ref.update({state: "blocked", updatedAt: stamp()});
    return;
  }
  const secret = (isWhatsApp ? fonnteToken.value() : brevoKey.value())?.trim();
  const sender = isWhatsApp ? "" : email(brevoSender.value());
  if (localLiveSend && (!secret || secret === "emulator-only" || (!isWhatsApp && !sender))) {
    await ref.update({state: "blocked", updatedAt: stamp()});
    return;
  }
  try {
    const result = isWhatsApp
      ? await sendWhatsApp({target, message: delivery.message, token: secret})
      : await sendEmail({
        target, message: delivery.message, subject: delivery.title,
        apiKey: secret, sender: {email: sender, name: "StokDigi"},
      });
    await ref.update({state: "accepted", providerId: result.id, updatedAt: stamp()});
  } catch (error) {
    const state = error.status === "retryable" && delivery.attempts < 2 ? "retry"
      : error.status === "failed" || error.status === "retryable" ? "failed" : "uncertain";
    await ref.update({state, updatedAt: stamp()});
  }
}
