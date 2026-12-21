'use strict';

const FONNTE_URL = 'https://api.fonnte.com/send';
const BREVO_URL = 'https://api.brevo.com/v3/smtp/email';
const TIMEOUT_MS = 10000;

function classify(message, retryable = false, ambiguous = false) {
  const error = new Error(message);
  error.status = retryable ? 'retryable' : ambiguous ? 'ambiguous' : 'failed';
  return error;
}

function validateText(value, name) {
  if (typeof value !== 'string' || !value.trim()) throw classify(`${name} is required`);
}

async function request(url, options) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  try {
    const response = await fetch(url, { ...options, signal: controller.signal });
    return { response, controller, timer };
  } catch (error) {
    clearTimeout(timer);
    if (error && error.name === 'AbortError') throw classify('Provider request timed out; delivery is uncertain', false, true);
    throw classify(`Provider request failed; delivery is uncertain: ${error.message}`, false, true);
  }
}

async function responseData(response, controller, timer) {
  try { return await response.json(); }
  catch (error) {
    if (controller.signal.aborted || (error && error.name === 'AbortError')) throw classify('Provider response timed out; delivery is uncertain', false, true);
    return null;
  } finally {
    clearTimeout(timer);
  }
}

function checkHttp(response, provider) {
  if (response.status === 429) throw classify(`${provider} rate limit reached`, true);
  if (response.status >= 500) throw classify(`${provider} server error; delivery is uncertain`, false, true);
  if (!response.ok) throw classify(`${provider} rejected the request (HTTP ${response.status})`);
}

async function sendWhatsApp({ target, message, token }) {
  validateText(target, 'target'); validateText(message, 'message'); validateText(token, 'token');
  const body = new FormData();
  body.set('target', target);
  body.set('message', message);
  body.set('connectOnly', 'true');
  body.set('countryCode', '0');
  const { response, controller, timer } = await request(FONNTE_URL, { method: 'POST', headers: { Authorization: token }, body });
  try { checkHttp(response, 'Fonnte'); } catch (error) { clearTimeout(timer); throw error; }
  const data = await responseData(response, controller, timer);
  const result = Array.isArray(data) ? data[0] : data;
  if (!result || result.status === false || result.Status === false) throw classify('Fonnte reported that the message was not sent');
  if (result.status !== true && result.Status !== true) throw classify('Fonnte returned an unconfirmed result; delivery is uncertain', false, true);
  const id = (Array.isArray(result.id) ? result.id[0] : result.id) ?? result.message_id ?? result.detail?.id ?? result.process?.[0]?.id;
  if (id == null || String(id).trim() === '') throw classify('Fonnte accepted without a message identifier; delivery is uncertain', false, true);
  return { status: 'accepted', id: String(id) };
}

async function sendEmail({ target, message, subject, apiKey, sender }) {
  validateText(target, 'target'); validateText(message, 'message'); validateText(subject, 'subject'); validateText(apiKey, 'apiKey');
  if (!sender || typeof sender !== 'object') throw classify('sender is required');
  validateText(sender.email, 'sender.email');
  const { response, controller, timer } = await request(BREVO_URL, {
    method: 'POST',
    headers: { 'api-key': apiKey, 'content-type': 'application/json', accept: 'application/json' },
    body: JSON.stringify({ sender, to: [{ email: target }], subject, textContent: message })
  });
  try { checkHttp(response, 'Brevo'); } catch (error) { clearTimeout(timer); throw error; }
  const data = await responseData(response, controller, timer);
  if (!data || typeof data.messageId !== 'string' || !data.messageId.trim()) {
    throw classify('Brevo returned no messageId; delivery is uncertain', false, true);
  }
  return { status: 'accepted', id: data.messageId };
}

module.exports = { sendWhatsApp, sendEmail };
