#!/usr/bin/env node
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";

const baseUrl = (process.env.BASE_URL || "http://localhost:8080").replace(/\/$/, "");
const adminUsername = process.env.ADMIN_USERNAME || "admin";
const adminPassword = process.env.ADMIN_PASSWORD || "CoWorkHub123!";
const timezone = "America/Bogota";
const iterationCount = Number(process.env.ITERATIONS || 3);
const checks = [];

function localParts(date) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: timezone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(date);
  return Object.fromEntries(parts.filter((part) => part.type !== "literal").map(({ type, value }) => [type, value]));
}

function localDateTime(date) {
  const parts = localParts(date);
  return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}:00`;
}

function dateAfter(days) {
  return new Date(Date.now() + days * 86_400_000).toISOString().slice(0, 10);
}

function legalSlot(minimumMinutes, maximumMinutes) {
  const now = Date.now();
  const from = Math.ceil((now + minimumMinutes * 60_000) / 30_000) * 30_000;
  for (let timestamp = from; timestamp <= now + maximumMinutes * 60_000; timestamp += 5 * 60_000) {
    const parts = localParts(new Date(timestamp));
    const hour = Number(parts.hour);
    if (hour >= 7 && (hour < 20 || (hour === 20 && parts.minute === "00"))) {
      return localDateTime(new Date(timestamp));
    }
  }
  throw new Error(`No hay un horario de una hora disponible dentro de ${minimumMinutes}-${maximumMinutes} minutos.`);
}

async function request(path, { token, method = "GET", body } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = response.status === 204 ? "" : await response.text();
  return { status: response.status, data: text ? JSON.parse(text) : null };
}

function assertErrorEnvelope(data) {
  assert.deepEqual(Object.keys(data).sort(), ["codigo", "error", "timestamp"]);
  assert.equal(typeof data.error, "string");
  assert.ok(Number.isFinite(Date.parse(data.timestamp)));
}

async function expectStatus(path, options, expectedStatus, expectedCode) {
  const result = await request(path, options);
  assert.equal(result.status, expectedStatus, `${options?.method || "GET"} ${path}: ${JSON.stringify(result.data)}`);
  if (expectedCode) {
    assertErrorEnvelope(result.data);
    assert.equal(result.data.codigo, expectedCode);
  }
  return result.data;
}

async function scenario(iteration, number, label, action) {
  try {
    await action();
    checks.push({ iteration, number, label, passed: true });
  } catch (error) {
    checks.push({ iteration, number, label, passed: false, error: error.message });
  }
}

async function prepareFixture(adminToken, iteration) {
  const suffix = randomUUID().replaceAll("-", "");
  const plan = await expectStatus("/api/planes", {
    token: adminToken,
    method: "POST",
    body: {
      name: `Acceptance ${suffix}`,
      includedHoursPerMonth: 0,
      overageDiscount: 0,
      maxActiveBookings: 10_000,
    },
  }, 201);
  const member = await expectStatus("/api/miembros", {
    token: adminToken,
    method: "POST",
    body: {
      documentNumber: `ACC${suffix}`,
      fullName: `Acceptance member ${iteration + 1}`,
      email: `acceptance-${suffix}@example.test`,
      planId: plan.id,
      username: `accept-${suffix}`,
      password: "AcceptanceOnly123!",
    },
  }, 201);
  const room = await expectStatus("/api/salas", {
    token: adminToken,
    method: "POST",
    body: {
      name: `Acceptance room ${suffix}`,
      type: "MEETING_ROOM",
      capacity: 10,
      hourlyRate: 50_000,
      active: true,
      locationId: 1,
      equipmentIds: [],
    },
  }, 201);
  return { memberId: member.id, roomId: room.id };
}

async function runSuite(iteration, adminToken, anaToken) {
  const fixture = await prepareFixture(adminToken, iteration);
  const day = dateAfter(12 + iteration * 14);
  const startTime = `${day}T10:00:00`;
  const bookingBody = {
    memberId: fixture.memberId,
    roomId: fixture.roomId,
    startTime,
    endTime: `${day}T11:00:00`,
    attendees: 4,
    services: [{ serviceId: 1, quantity: 2 }, { serviceId: 2, quantity: 1 }],
  };
  let firstBookingId;

  await scenario(iteration, 1, "Crear reserva con dos servicios y costo calculado", async () => {
    const result = await expectStatus("/api/reservas", {
      token: adminToken, method: "POST", body: bookingBody,
    }, 201);
    firstBookingId = result.id;
    assert.equal(result.services.length, 2);
    assert.equal(result.roomCost, 50_000);
    assert.equal(result.servicesCost, 51_000);
    assert.equal(result.totalCost, 101_000);
  });

  await scenario(iteration, 2, "Rechazar cruce de horario con RN-01", async () => {
    await expectStatus("/api/reservas", {
      token: adminToken, method: "POST", body: bookingBody,
    }, 409, "RN-01");
  });

  await scenario(iteration, 3, "Aceptar reserva adyacente", async () => {
    const result = await expectStatus("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, startTime: `${day}T11:00:00`, endTime: `${day}T12:00:00`, services: [] },
    }, 201);
    assert.ok(result.id);
  });

  await scenario(iteration, 4, "Rechazar duración inválida y horario fuera de sede", async () => {
    const invalidDuration = await request("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, attendees: 1, startTime: `${day}T10:00:00`, endTime: `${day}T10:45:00`, services: [] },
    });
    assert.equal(invalidDuration.status, 409);
    assertErrorEnvelope(invalidDuration.data);
    assert.equal(invalidDuration.data.codigo, "RN-02");
    const outsideHours = await request("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, attendees: 1, startTime: `${day}T21:00:00`, endTime: `${day}T22:00:00`, services: [] },
    });
    assert.equal(outsideHours.status, 409);
    assertErrorEnvelope(outsideHours.data);
    assert.equal(outsideHours.data.codigo, "RN-03");
  });

  await scenario(iteration, 5, "Cancelar con más de 24 horas sin cargo", async () => {
    const futureDay = dateAfter(3 + iteration * 14);
    const created = await expectStatus("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, startTime: `${futureDay}T10:00:00`, endTime: `${futureDay}T11:00:00`, services: [] },
    }, 201);
    const cancelled = await expectStatus(`/api/reservas/${created.id}/cancelar`, {
      token: adminToken, method: "POST",
    }, 200);
    assert.equal(cancelled.cancellationFee, 0);
  });

  await scenario(iteration, 6, "Cancelar dentro del intervalo de cargo parcial", async () => {
    const start = legalSlot(150, 1439);
    const end = localDateTime(new Date(Date.parse(`${start}-05:00`) + 60 * 60_000));
    const created = await expectStatus("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, startTime: start, endTime: end, services: [] },
    }, 201);
    const cancelled = await expectStatus(`/api/reservas/${created.id}/cancelar`, {
      token: adminToken, method: "POST",
    }, 200);
    assert.ok(cancelled.cancellationFee > 0);
  });

  await scenario(iteration, 7, "Rechazar cancelación con menos de dos horas", async () => {
    const start = legalSlot(90, 119);
    const end = localDateTime(new Date(Date.parse(`${start}-05:00`) + 60 * 60_000));
    const created = await expectStatus("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, startTime: start, endTime: end, services: [] },
    }, 201);
    await expectStatus(`/api/reservas/${created.id}/cancelar`, {
      token: adminToken, method: "POST",
    }, 409, "RN-08");
  });

  await scenario(iteration, 8, "No confirmar una reserva cancelada", async () => {
    const futureDay = dateAfter(4 + iteration * 14);
    const created = await expectStatus("/api/reservas", {
      token: adminToken,
      method: "POST",
      body: { ...bookingBody, startTime: `${futureDay}T10:00:00`, endTime: `${futureDay}T11:00:00`, services: [] },
    }, 201);
    await expectStatus(`/api/reservas/${created.id}/cancelar`, {
      token: adminToken, method: "POST",
    }, 200);
    await expectStatus(`/api/reservas/${created.id}/confirmar`, {
      token: adminToken, method: "POST",
    }, 409, "RN-09");
  });

  await scenario(iteration, 9, "Impedir que un miembro consulte la reserva de otro", async () => {
    const otherMemberBooking = await request(`/api/reservas/${firstBookingId}`, { token: anaToken });
    assert.equal(otherMemberBooking.status, 403);
    assertErrorEnvelope(otherMemberBooking.data);
    assert.equal(otherMemberBooking.data.codigo, "FORBIDDEN");
  });

  await scenario(iteration, 10, "Rechazar petición protegida sin token o con token alterado", async () => {
    await expectStatus("/api/sedes", {}, 401, "UNAUTHORIZED");
    const altered = `${adminToken.slice(0, -1)}${adminToken.endsWith("a") ? "b" : "a"}`;
    await expectStatus("/api/sedes", { token: altered }, 401, "UNAUTHORIZED");
  });

  await scenario(iteration, 11, "No eliminar sala con reservas", async () => {
    await expectStatus(`/api/salas/${fixture.roomId}`, { token: adminToken, method: "DELETE" }, 409, "RN-12");
  });

  await scenario(iteration, 12, "Validar sede sin nombre con HTTP 400", async () => {
    const result = await request("/api/sedes", {
      token: adminToken,
      method: "POST",
      body: { name: "", city: "Bogotá", address: "Calle 1", openingTime: "08:00:00", closingTime: "18:00:00" },
    });
    assert.equal(result.status, 400);
    assertErrorEnvelope(result.data);
  });

  await scenario(iteration, 13, "Resolver solicitudes simultáneas con una sola reserva", async () => {
    const concurrentDay = dateAfter(40 + iteration * 14);
    const body = {
      ...bookingBody,
      startTime: `${concurrentDay}T10:00:00`,
      endTime: `${concurrentDay}T11:00:00`,
      services: [],
    };
    const results = await Promise.all(Array.from({ length: 8 }, () => request("/api/reservas", {
      token: adminToken, method: "POST", body,
    })));
    assert.equal(results.filter((result) => result.status === 201).length, 1);
    const conflicts = results.filter((result) => result.status === 409);
    assert.equal(conflicts.length, 7);
    for (const conflict of conflicts) assertErrorEnvelope(conflict.data);
    assert.ok(conflicts.every((result) => result.data.codigo === "RN-01"));
  });

  await scenario(iteration, 14, "Filtrar únicamente miembros suspendidos", async () => {
    const members = await expectStatus("/api/miembros?estado=SUSPENDED", { token: adminToken }, 200);
    assert.ok(members.length > 0);
    assert.ok(members.every((member) => member.status === "SUSPENDED"));
  });
}

async function main() {
  if (!Number.isInteger(iterationCount) || iterationCount < 1 || iterationCount > 20) {
    throw new Error("ITERATIONS debe ser un entero entre 1 y 20.");
  }
  const health = await request("/actuator/health");
  assert.equal(health.status, 200, "Backend is not healthy");
  const login = await expectStatus("/auth/login", {
    method: "POST",
    body: { username: adminUsername, password: adminPassword },
  }, 200);
  const adminToken = login.token;
  assert.ok(adminToken, "Login did not return a JWT");
  const anaLogin = await expectStatus("/auth/login", {
    method: "POST",
    body: { username: "ana", password: adminPassword },
  }, 200);

  for (let iteration = 0; iteration < iterationCount; iteration++) {
    const startingCount = checks.length;
    await runSuite(iteration, adminToken, anaLogin.token);
    const roundChecks = checks.slice(startingCount);
    const passed = roundChecks.filter((check) => check.passed).length;
    console.log(`Iteración ${iteration + 1}/${iterationCount}: ${passed}/${roundChecks.length} escenarios aprobados.`);
  }
  const failures = checks.filter((check) => !check.passed);
  for (const check of checks.filter((item) => !item.passed)) {
    console.error(`FAIL ${check.iteration + 1}/${iterationCount}, escenario ${check.number}: ${check.label} — ${check.error}`);
  }
  console.log(`Resultado total: ${checks.length - failures.length}/${checks.length} ejecuciones de escenarios aprobadas.`);
  if (failures.length) process.exitCode = 1;
}

main().catch((error) => {
  console.error(`No se pudo ejecutar la batería: ${error.message}`);
  process.exitCode = 1;
});
