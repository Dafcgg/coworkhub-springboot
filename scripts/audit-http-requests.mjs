#!/usr/bin/env node
import assert from "node:assert/strict";

const baseUrl = (process.env.BASE_URL || "http://localhost:8080").replace(/\/$/, "");
const adminUsername = process.env.ADMIN_USERNAME || "admin";
const adminPassword = process.env.ADMIN_PASSWORD || "CoWorkHub123!";
const requestCount = Number(process.env.REQUESTS || 1_000);
const concurrency = 10;

async function request(path, { token, method = "GET", body } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  const contentType = response.headers.get("content-type") || "";
  let data = text;
  if (contentType.includes("json")) data = text ? JSON.parse(text) : null;
  return { status: response.status, contentType, data };
}

function assertErrorEnvelope(data, expectedCode) {
  assert.deepEqual(Object.keys(data).sort(), ["codigo", "error", "timestamp"]);
  assert.equal(typeof data.error, "string");
  assert.ok(Number.isFinite(Date.parse(data.timestamp)));
  if (expectedCode) assert.equal(data.codigo, expectedCode);
}

async function login(username, password) {
  const response = await request("/auth/login", {
    method: "POST",
    body: { username, password },
  });
  assert.equal(response.status, 200, `Login failed for ${username}`);
  assert.ok(response.data.token);
  return response.data.token;
}

async function main() {
  assert.ok(Number.isInteger(requestCount) && requestCount >= 1, "REQUESTS debe ser un entero positivo.");
  const adminToken = await login(adminUsername, adminPassword);
  const profiles = [
    ["admin", "ADMIN"],
    ["recepcion", "RECEPTIONIST"],
    ["ana", "MEMBER"],
    ["carlos", "MEMBER"],
  ];
  let memberToken;
  for (const [username, role] of profiles) {
    const token = username === "admin" ? adminToken : await login(username, adminPassword);
    if (username === "ana") memberToken = token;
    const profile = await request("/auth/perfil", { token });
    assert.equal(profile.status, 200);
    assert.equal(profile.data.username, username);
    assert.equal(profile.data.role, role);
  }

  const day = new Date(Date.now() + 5 * 86_400_000).toISOString().slice(0, 10);
  const invalidBooking = await request("/api/reservas", {
    token: adminToken,
    method: "POST",
    body: {
      memberId: 3,
      roomId: 1,
      startTime: `${day}T10:00:00`,
      endTime: `${day}T10:45:00`,
      attendees: 2,
      services: [],
    },
  });
  assert.equal(invalidBooking.status, 409);
  assertErrorEnvelope(invalidBooking.data, "RN-02");

  const forbiddenConsumption = await request("/api/miembros/2/consumo?mes=2026-12", {
    token: memberToken,
  });
  assert.equal(forbiddenConsumption.status, 403);
  assertErrorEnvelope(forbiddenConsumption.data, "FORBIDDEN");

  const checks = [
    async () => {
      const result = await request("/actuator/health");
      assert.equal(result.status, 200);
      assert.equal(result.data.status, "UP");
    },
    async () => {
      const result = await request("/");
      assert.equal(result.status, 200);
      assert.match(result.contentType, /text\/html/);
      assert.match(result.data, /<title>CoWorkHub<\/title>/);
    },
    async () => {
      const result = await request("/doc/swagger-ui.html");
      assert.equal(result.status, 200);
      assert.match(result.data, /swagger-ui/);
    },
    async () => {
      const result = await request("/v3/api-docs");
      assert.equal(result.status, 200);
      assert.ok(Object.keys(result.data.paths).length >= 20);
    },
    async () => {
      const result = await request("/api/sedes", { token: adminToken });
      assert.equal(result.status, 200);
      assert.ok(Array.isArray(result.data) && result.data.length >= 2);
    },
    async () => {
      const result = await request("/api/salas", { token: adminToken });
      assert.equal(result.status, 200);
      assert.ok(Array.isArray(result.data) && result.data.length >= 6);
    },
    async () => {
      const result = await request("/api/miembros?estado=SUSPENDED", { token: adminToken });
      assert.equal(result.status, 200);
      assert.ok(result.data.length >= 1);
      assert.ok(result.data.every((member) => member.status === "SUSPENDED"));
    },
    async () => {
      const result = await request("/api/reservas?estado=PENDING", { token: adminToken });
      assert.equal(result.status, 200);
      assert.ok(Array.isArray(result.data));
      assert.ok(result.data.every((booking) => booking.status === "PENDING"));
    },
    async () => {
      const result = await request("/api/miembros/1/consumo?mes=2026-12", { token: adminToken });
      assert.equal(result.status, 200);
      assert.equal(result.data.month, "2026-12");
      assert.ok(Number.isFinite(result.data.usedHours));
    },
    async () => {
      const result = await request("/api/sedes");
      assert.equal(result.status, 401);
      assertErrorEnvelope(result.data, "UNAUTHORIZED");
    },
  ];

  const counts = Array(checks.length).fill(0);
  let next = 0;
  const failures = [];
  await Promise.all(Array.from({ length: Math.min(concurrency, requestCount) }, async () => {
    while (true) {
      const index = next++;
      if (index >= requestCount) return;
      const checkIndex = index % checks.length;
      try {
        await checks[checkIndex]();
        counts[checkIndex]++;
      } catch (error) {
        failures.push({ request: index + 1, check: checkIndex + 1, message: error.message });
      }
    }
  }));

  if (failures.length) {
    for (const failure of failures.slice(0, 20)) {
      console.error(`FAIL request ${failure.request}, check ${failure.check}: ${failure.message}`);
    }
    throw new Error(`${failures.length}/${requestCount} HTTP request checks failed.`);
  }
  console.log(`Validaciones funcionales previas: 4 roles autenticados, RN-02 y control de propietario.`);
  console.log(`Peticiones HTTP verificadas: ${counts.reduce((sum, count) => sum + count, 0)}/${requestCount}.`);
  console.log(`Distribución por endpoint: ${counts.join(", ")}.`);
}

main().catch((error) => {
  console.error(`Falló la auditoría HTTP: ${error.message}`);
  process.exitCode = 1;
});
