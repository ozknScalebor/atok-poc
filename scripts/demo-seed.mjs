#!/usr/bin/env node
// Signs in N simulated field users and sends positions around the main incident so the
// operations map has live data. Usage: node scripts/demo-seed.mjs [users=200] [baseUrl=http://localhost:8080]
const users = Number(process.argv[2] ?? 200);
const base = process.argv[3] ?? 'http://localhost:8080';
const password = process.env.ATOK_DEMO_PASSWORD ?? 'Atok.2026!';
const center = { lat: 39.9334, lon: 32.8597 }; // TR-2026-EQ-000123 (Ankara exercise in the simulator)

async function call(path, body, token) {
  const res = await fetch(base + path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`${path} ${res.status} ${await res.text()}`);
  return res.status === 204 ? null : res.json();
}

async function seed(i) {
  const username = `user${String(i).padStart(5, '0')}`;
  const deviceId = `demo-${username}`;
  const ch = await call('/api/auth/login', { username, password, deviceId, platform: 'ANDROID', deviceModel: 'Demo' });
  const { accessToken } = await call('/api/auth/otp', { challengeId: ch.challengeId, code: ch.devOtp });
  const r = 0.25 * Math.sqrt(Math.random());
  const a = Math.random() * 2 * Math.PI;
  await call(
    '/api/tracking/locations',
    {
      points: [
        {
          lat: center.lat + r * Math.sin(a),
          lon: center.lon + r * Math.cos(a) * 1.25,
          accuracyM: 5 + Math.round(Math.random() * 20),
          batteryPct: 20 + Math.round(Math.random() * 80),
          source: 'GNSS',
        },
      ],
    },
    accessToken,
  );
}

let ok = 0;
for (let i = 1; i <= users; i += 20) {
  const batch = [];
  for (let j = i; j < Math.min(i + 20, users + 1); j++) batch.push(seed(j).then(() => ok++, (e) => console.error(e.message)));
  await Promise.all(batch);
}
console.log(`seeded ${ok}/${users} field users`);
