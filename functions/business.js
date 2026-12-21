'use strict';

const ORDER_STAGES = Object.freeze(['pending', 'preparation', 'production', 'ready', 'completed']);
const RESTOCK_STAGES = Object.freeze(['created', 'processing', 'shipping', 'received']);

function rupiah(value, name = 'amount') {
  if (!Number.isSafeInteger(value) || value < 0) throw new RangeError(`${name} must be a non-negative safe integer rupiah amount`);
  return value;
}

function orderPaymentDelta(total, paid, payment) {
  rupiah(total, 'total'); rupiah(paid, 'paid'); rupiah(payment, 'payment');
  if (total === 0 || paid > total) throw new RangeError('total must be positive and paid cannot exceed total');
  if (payment === 0 || payment > total - paid) throw new RangeError('payment must be positive and cannot overpay the order');
  return Object.freeze({ payment, paidAfter: paid + payment, remaining: total - paid - payment, complete: paid + payment === total });
}

function supplierPaymentDelta(total, deposit, paid) {
  rupiah(total, 'total'); rupiah(deposit, 'deposit'); rupiah(paid, 'paid');
  if (total === 0 || deposit > total || paid > total - deposit) throw new RangeError('invalid supplier deposit or payment');
  const remaining = total - deposit - paid;
  return Object.freeze({ deposit, paid, remaining, expenseAtCreation: deposit, expenseAtReceipt: remaining, complete: remaining === 0 });
}

function aggregateStockMovements(movements, stockById) {
  if (!Array.isArray(movements) || !stockById || typeof stockById !== 'object') throw new TypeError('movements and stockById are required');
  const deltas = new Map();
  for (const movement of movements) {
    if (!movement || typeof movement.productId !== 'string' || !movement.productId) throw new TypeError('each movement needs a productId');
    if (!Number.isSafeInteger(movement.quantity) || movement.quantity === 0) throw new RangeError('movement quantity must be a non-zero safe integer');
    const current = deltas.get(movement.productId) || 0;
    const next = current + movement.quantity;
    if (!Number.isSafeInteger(next)) throw new RangeError('aggregated movement exceeds safe integer range');
    deltas.set(movement.productId, next);
  }
  const result = Object.create(null);
  for (const [id, delta] of deltas) {
    if (!Object.hasOwn(stockById, id)) throw new RangeError(`stock not found for ${id}`);
    const current = stockById[id];
    if (!Number.isSafeInteger(current) || current < 0) throw new RangeError(`invalid stock for ${id}`);
    const next = current + delta;
    if (!Number.isSafeInteger(next) || next < 0) throw new RangeError(`insufficient or invalid stock for ${id}`);
    result[id] = next;
  }
  return Object.freeze(result);
}

function isValidOrderStage(stage) { return ORDER_STAGES.includes(stage); }
function isValidRestockStage(stage) { return RESTOCK_STAGES.includes(stage); }

module.exports = { ORDER_STAGES, RESTOCK_STAGES, orderPaymentDelta, supplierPaymentDelta, aggregateStockMovements, isValidOrderStage, isValidRestockStage };
