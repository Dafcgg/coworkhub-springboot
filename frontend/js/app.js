import { api, clearToken, getToken, setToken } from "./api.js";

const byId = (id) => document.getElementById(id);
const loginPanel = byId("login-panel");
const appShell = byId("app-shell");
const sessionBar = byId("session-bar");
const notice = byId("notice");
let profile = null;
let editingMemberId = null;
let editingCatalogId = null;

const catalogs = {
  sedes: {
    path: "/api/sedes",
    fields: [
      { name: "name", label: "Nombre" },
      { name: "city", label: "Ciudad" },
      { name: "address", label: "Dirección" },
      { name: "openingTime", label: "Apertura", type: "time" },
      { name: "closingTime", label: "Cierre", type: "time" },
    ],
  },
  salas: {
    path: "/api/salas",
    fields: [
      { name: "name", label: "Nombre" },
      { name: "type", label: "Tipo", type: "select", options: ["MEETING_ROOM", "PRIVATE_OFFICE", "DESK"] },
      { name: "capacity", label: "Capacidad", type: "number" },
      { name: "hourlyRate", label: "Tarifa por hora", type: "number", step: "0.01" },
      { name: "active", label: "Activa", type: "select", options: ["true", "false"] },
      { name: "locationId", label: "Sede ID", type: "number" },
      { name: "equipmentIds", label: "Equipamiento IDs (separados por coma)" },
    ],
  },
  equipamientos: {
    path: "/api/equipamientos",
    fields: [{ name: "name", label: "Nombre" }],
  },
  "servicios-adicionales": {
    path: "/api/servicios-adicionales",
    fields: [
      { name: "name", label: "Nombre" },
      { name: "unitPrice", label: "Precio unitario", type: "number", step: "0.01" },
    ],
  },
  planes: {
    path: "/api/planes",
    fields: [
      { name: "name", label: "Nombre" },
      { name: "includedHoursPerMonth", label: "Horas incluidas al mes", type: "number" },
      { name: "overageDiscount", label: "Descuento excedente (%)", type: "number", step: "0.01" },
      { name: "maxActiveBookings", label: "Máximo de reservas activas", type: "number" },
    ],
  },
};

function showNotice(message, error = false) {
  notice.textContent = message || "";
  notice.classList.toggle("error", error);
}

function addText(parent, tag, text, className = "") {
  const node = document.createElement(tag);
  node.textContent = text;
  if (className) node.className = className;
  parent.append(node);
  return node;
}

function field(form, name) {
  return form.elements.namedItem(name);
}

function formObject(form) {
  return Object.fromEntries(new FormData(form).entries());
}

function buildCatalogFields() {
  const form = byId("catalog-form");
  form.replaceChildren();
  const spec = catalogs[byId("catalog-resource").value];
  for (const definition of spec.fields) {
    const label = document.createElement("label");
    label.append(document.createTextNode(definition.label));
    let input;
    if (definition.type === "select") {
      input = document.createElement("select");
      for (const option of definition.options) {
        const element = document.createElement("option");
        element.value = option;
        element.textContent = option === "true" ? "Sí" : option === "false" ? "No" : option;
        input.append(element);
      }
    } else {
      input = document.createElement("input");
      input.type = definition.type || "text";
      if (definition.step) input.step = definition.step;
      if (input.type === "number") input.min = "0";
    }
    input.name = definition.name;
    input.required = definition.name !== "equipmentIds";
    label.append(input);
    form.append(label);
  }
}

function readCatalogRequest(resource, form) {
  const data = formObject(form);
  for (const definition of catalogs[resource].fields) {
    if (definition.type === "number") data[definition.name] = Number(data[definition.name]);
  }
  if (resource === "salas") {
    data.active = data.active === "true";
    data.equipmentIds = data.equipmentIds
      ? data.equipmentIds.split(",").map((id) => Number(id.trim())).filter(Number.isFinite)
      : [];
  }
  return data;
}

async function loadCatalog() {
  const resource = byId("catalog-resource").value;
  const spec = catalogs[resource];
  const values = await api(spec.path);
  const list = byId("catalog-list");
  list.replaceChildren();
  for (const value of values) {
    const card = document.createElement("article");
    card.className = "record-card";
    const details = document.createElement("pre");
    details.textContent = JSON.stringify(value, null, 2);
    card.append(details);
    if (profile.role === "ADMIN") {
      const actions = document.createElement("div");
      actions.className = "record-actions";
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button button-secondary";
      edit.textContent = "Editar";
      edit.addEventListener("click", () => editCatalog(resource, value));
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button button-danger";
      remove.textContent = "Eliminar";
      remove.addEventListener("click", () => deleteCatalog(resource, value.id));
      actions.append(edit, remove);
      card.append(actions);
    }
    list.append(card);
  }
  if (!values.length) addText(list, "p", "No hay registros para mostrar.");
}

function editCatalog(resource, value) {
  editingCatalogId = value.id;
  const form = byId("catalog-form");
  for (const definition of catalogs[resource].fields) {
    const input = field(form, definition.name);
    let current = value[definition.name];
    if (definition.name === "equipmentIds") current = (value.equipments || []).map((item) => item.id).join(", ");
    input.value = current ?? "";
  }
  byId("catalog-save").textContent = "Actualizar";
  showNotice(`Editando el registro ${value.id}.`);
}

async function deleteCatalog(resource, id) {
  if (!window.confirm(`¿Eliminar el registro ${id}?`)) return;
  try {
    await api(`${catalogs[resource].path}/${id}`, { method: "DELETE" });
    showNotice("Registro eliminado.");
    await loadCatalog();
  } catch (error) {
    showError(error);
  }
}

function resetCatalogForm() {
  editingCatalogId = null;
  byId("catalog-form").reset();
  byId("catalog-save").textContent = "Guardar";
}

async function loadMembers(filters = {}) {
  const params = new URLSearchParams();
  if (filters.nombre) params.set("nombre", filters.nombre);
  if (filters.estado) params.set("estado", filters.estado);
  const members = await api(`/api/miembros${params.size ? `?${params}` : ""}`);
  const list = byId("member-list");
  list.replaceChildren();
  for (const member of members) {
    const card = document.createElement("article");
    card.className = "record-card";
    const details = document.createElement("pre");
    details.textContent = JSON.stringify(member, null, 2);
    const actions = document.createElement("div");
    actions.className = "record-actions";
    const edit = document.createElement("button");
    edit.type = "button";
    edit.className = "button button-secondary";
    edit.textContent = "Editar";
    edit.addEventListener("click", () => editMember(member));
    const statusButton = document.createElement("button");
    statusButton.type = "button";
    statusButton.className = "button button-secondary";
    statusButton.textContent = member.status === "ACTIVE" ? "Suspender" : "Reactivar";
    statusButton.addEventListener("click", () => changeMemberStatus(member));
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "button button-danger";
    remove.textContent = "Eliminar";
    remove.addEventListener("click", () => deleteMember(member.id));
    actions.append(edit, statusButton, remove);
    card.append(details, actions);
    list.append(card);
  }
  if (!members.length) addText(list, "p", "No hay miembros para mostrar.");
}

function editMember(member) {
  editingMemberId = member.id;
  const form = byId("member-form");
  for (const element of form.querySelectorAll("[data-create-only]")) element.hidden = true;
  field(form, "fullName").value = member.fullName;
  field(form, "email").value = member.email;
  field(form, "planId").value = member.planId;
  field(form, "documentNumber").required = false;
  field(form, "username").required = false;
  field(form, "password").required = false;
  showNotice(`Editando al miembro ${member.id}.`);
}

function resetMemberForm() {
  const form = byId("member-form");
  editingMemberId = null;
  form.reset();
  for (const element of form.querySelectorAll("[data-create-only]")) element.hidden = false;
  field(form, "documentNumber").required = true;
  field(form, "username").required = true;
  field(form, "password").required = true;
}

async function changeMemberStatus(member) {
  const action = member.status === "ACTIVE" ? "suspender" : "activar";
  try {
    await api(`/api/miembros/${member.id}/${action}`, { method: "PATCH" });
    showNotice("Estado del miembro actualizado.");
    await loadMembers();
  } catch (error) {
    showError(error);
  }
}

async function deleteMember(id) {
  if (!window.confirm(`¿Eliminar al miembro ${id}?`)) return;
  try {
    await api(`/api/miembros/${id}`, { method: "DELETE" });
    showNotice("Miembro eliminado.");
    await loadMembers();
  } catch (error) {
    showError(error);
  }
}

function buildServiceSelections(value) {
  if (!value.trim()) return [];
  return value.split(",").map((pair) => {
    const [serviceId, quantity] = pair.split(":").map((part) => Number(part.trim()));
    return { serviceId, quantity };
  });
}

function bookingQuery(form) {
  const data = formObject(form);
  const params = new URLSearchParams();
  if (profile.role === "MEMBER") params.set("miembroId", String(profile.miembroId));
  else if (data.miembroId) params.set("miembroId", data.miembroId);
  if (data.salaId) params.set("salaId", data.salaId);
  if (data.fecha) params.set("fecha", data.fecha);
  if (data.estado) params.set("estado", data.estado);
  return params;
}

function canManageBooking(booking) {
  return profile.role !== "MEMBER" || booking.memberId === profile.miembroId;
}

async function loadBookings() {
  const params = bookingQuery(byId("booking-filter"));
  const bookings = await api(`/api/reservas${params.size ? `?${params}` : ""}`);
  const list = byId("booking-list");
  list.replaceChildren();
  for (const booking of bookings) {
    const card = document.createElement("article");
    card.className = "record-card";
    const content = document.createElement("div");
    addText(content, "h3", `Reserva #${booking.id} · ${booking.status}`);
    const details = document.createElement("pre");
    details.textContent = JSON.stringify(booking, null, 2);
    content.append(details);
    const actions = document.createElement("div");
    actions.className = "record-actions";
    if (booking.status === "PENDING" && canManageBooking(booking)) {
      actions.append(actionButton("Agregar servicio", () => addBookingService(booking.id)));
      for (const service of booking.services) {
        actions.append(actionButton(`Quitar ${service.serviceName}`, () => removeBookingService(booking.id, service.serviceId)));
      }
    }
    if (profile.role !== "MEMBER" && booking.status === "PENDING") {
      actions.append(actionButton("Confirmar", () => bookingAction(booking.id, "confirmar")));
    }
    if (canManageBooking(booking) && ["PENDING", "CONFIRMED"].includes(booking.status)) {
      actions.append(actionButton("Cancelar", () => bookingAction(booking.id, "cancelar")));
    }
    if (profile.role !== "MEMBER" && booking.status === "CONFIRMED") {
      actions.append(actionButton("Completar", () => bookingAction(booking.id, "completar")));
    }
    card.append(content, actions);
    list.append(card);
  }
  if (!bookings.length) addText(list, "p", "No hay reservas para mostrar.");
}

function actionButton(label, action) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = "button button-secondary";
  button.textContent = label;
  button.addEventListener("click", action);
  return button;
}

async function bookingAction(id, action) {
  try {
    const result = await api(`/api/reservas/${id}/${action}`, { method: "POST" });
    showNotice(action === "cancelar"
      ? `Reserva cancelada. Cargo: ${result.cancellationFee}.`
      : "Estado de la reserva actualizado.");
    await loadBookings();
  } catch (error) {
    showError(error);
  }
}

async function addBookingService(id) {
  const serviceId = Number(window.prompt("ID del servicio adicional"));
  const quantity = Number(window.prompt("Cantidad"));
  if (!Number.isInteger(serviceId) || !Number.isInteger(quantity) || serviceId < 1 || quantity < 1) return;
  try {
    await api(`/api/reservas/${id}/servicios`, { method: "POST", body: { serviceId, quantity } });
    showNotice("Servicio agregado.");
    await loadBookings();
  } catch (error) {
    showError(error);
  }
}

async function removeBookingService(id, serviceId) {
  try {
    await api(`/api/reservas/${id}/servicios/${serviceId}`, { method: "DELETE" });
    showNotice("Servicio eliminado de la reserva.");
    await loadBookings();
  } catch (error) {
    showError(error);
  }
}

function showError(error) {
  showNotice(`${error.message}${error.code ? ` (${error.code})` : ""}`, true);
}

function configureRole() {
  const isMember = profile.role === "MEMBER";
  document.querySelectorAll("[data-roles]").forEach((item) => {
    item.hidden = !item.dataset.roles.split(",").includes(profile.role);
  });
  byId("booking-member-field").hidden = isMember;
  byId("booking-filter-member-field").hidden = isMember;
  byId("consumption-member-field").hidden = isMember;
  if (isMember) {
    field(byId("booking-form"), "memberId").value = profile.miembroId;
    field(byId("booking-filter"), "miembroId").value = profile.miembroId;
    field(byId("consumption-form"), "memberId").value = profile.miembroId;
  }
}

function resetSessionUi() {
  for (const id of ["catalog-list", "member-list", "booking-list", "availability-results", "consumption-result"]) {
    byId(id).replaceChildren();
  }
  byId("catalog-resource").selectedIndex = 0;
  buildCatalogFields();
  resetCatalogForm();
  resetMemberForm();
  byId("member-filter").reset();
  byId("availability-form").reset();
  byId("booking-form").reset();
  byId("booking-filter").reset();
  byId("consumption-form").reset();
  byId("login-form").reset();
  editingMemberId = null;
  editingCatalogId = null;
}

function showFirstAvailableTab() {
  const tab = [...document.querySelectorAll(".tab")].find((item) => !item.hidden);
  if (!tab) return;
  document.querySelectorAll(".tab").forEach((item) => item.classList.toggle("active", item === tab));
  document.querySelectorAll(".view").forEach((view) => {
    view.hidden = view.id !== `view-${tab.dataset.view}`;
  });
}

async function startSession(token) {
  setToken(token);
  profile = await api("/auth/perfil");
  resetSessionUi();
  loginPanel.hidden = true;
  appShell.hidden = false;
  sessionBar.hidden = false;
  byId("profile-label").textContent = `${profile.username} · ${profile.role}`;
  configureRole();
  showFirstAvailableTab();
  await Promise.all([loadCatalog(), loadBookings()]);
  if (profile.role !== "MEMBER") await loadMembers();
  showNotice("Sesión iniciada.");
}

function endSession() {
  clearToken();
  profile = null;
  resetSessionUi();
  appShell.hidden = true;
  sessionBar.hidden = true;
  loginPanel.hidden = false;
  showNotice("");
}

byId("login-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  showNotice("");
  try {
    const credentials = formObject(event.currentTarget);
    const session = await api("/auth/login", { method: "POST", body: credentials });
    await startSession(session.token);
  } catch (error) {
    showError(error);
  }
});

byId("logout-button").addEventListener("click", endSession);
window.addEventListener("coworkhub:unauthorized", () => {
  endSession();
  showNotice("La sesión venció. Inicia sesión nuevamente.", true);
});
window.addEventListener("coworkhub:loading", (event) => {
  byId("loading-indicator").hidden = event.detail.pendingRequests === 0;
});

document.querySelectorAll(".tab").forEach((tab) => tab.addEventListener("click", () => {
  document.querySelectorAll(".tab").forEach((item) => item.classList.toggle("active", item === tab));
  document.querySelectorAll(".view").forEach((view) => {
    view.hidden = view.id !== `view-${tab.dataset.view}`;
  });
}));

byId("catalog-resource").addEventListener("change", async () => {
  resetCatalogForm();
  buildCatalogFields();
  try { await loadCatalog(); } catch (error) { showError(error); }
});
byId("catalog-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  if (profile.role !== "ADMIN") return showNotice("Solo ADMIN puede modificar catálogos.", true);
  const resource = byId("catalog-resource").value;
  const spec = catalogs[resource];
  try {
    const data = readCatalogRequest(resource, event.currentTarget);
    const path = editingCatalogId ? `${spec.path}/${editingCatalogId}` : spec.path;
    await api(path, { method: editingCatalogId ? "PUT" : "POST", body: data });
    resetCatalogForm();
    showNotice("Catálogo guardado.");
    await loadCatalog();
  } catch (error) {
    showError(error);
  }
});
byId("catalog-reset").addEventListener("click", resetCatalogForm);
byId("catalog-refresh").addEventListener("click", () => loadCatalog().catch(showError));

byId("member-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const values = formObject(form);
  const payload = editingMemberId
    ? { fullName: values.fullName, email: values.email, planId: Number(values.planId) }
    : {
        documentNumber: values.documentNumber,
        fullName: values.fullName,
        email: values.email,
        planId: Number(values.planId),
        username: values.username,
        password: values.password,
      };
  try {
    await api(editingMemberId ? `/api/miembros/${editingMemberId}` : "/api/miembros", {
      method: editingMemberId ? "PUT" : "POST",
      body: payload,
    });
    resetMemberForm();
    showNotice("Miembro guardado.");
    await loadMembers();
  } catch (error) {
    showError(error);
  }
});
byId("member-reset").addEventListener("click", resetMemberForm);
byId("member-filter").addEventListener("submit", (event) => {
  event.preventDefault();
  loadMembers(formObject(event.currentTarget)).catch(showError);
});

byId("availability-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const values = formObject(event.currentTarget);
  const params = new URLSearchParams();
  for (const key of ["sedeId", "fecha", "horaInicio", "horaFin", "capacidadMinima"]) {
    if (values[key]) params.set(key, values[key]);
  }
  for (const id of values.equipamientoIds.split(",").map((value) => value.trim()).filter(Boolean)) {
    params.append("equipamientoIds", id);
  }
  try {
    const rooms = await api(`/api/disponibilidad?${params}`);
    const list = byId("availability-results");
    list.replaceChildren();
    for (const room of rooms) {
      const card = document.createElement("article");
      card.className = "record-card";
      const details = document.createElement("pre");
      details.textContent = JSON.stringify(room, null, 2);
      card.append(details);
      list.append(card);
    }
    if (!rooms.length) addText(list, "p", "No hay salas disponibles con esos criterios.");
    showNotice(`${rooms.length} sala(s) disponible(s).`);
  } catch (error) {
    showError(error);
  }
});

byId("booking-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const values = formObject(event.currentTarget);
  const payload = {
    memberId: profile.role === "MEMBER" ? profile.miembroId : Number(values.memberId),
    roomId: Number(values.roomId),
    startTime: values.startTime,
    endTime: values.endTime,
    attendees: Number(values.attendees),
    services: buildServiceSelections(values.services),
  };
  try {
    const created = await api("/api/reservas", { method: "POST", body: payload });
    event.currentTarget.reset();
    if (profile.role === "MEMBER") field(event.currentTarget, "memberId").value = profile.miembroId;
    showNotice(`Reserva #${created.id} creada. Total: ${created.totalCost}.`);
    await loadBookings();
  } catch (error) {
    showError(error);
  }
});

byId("booking-filter").addEventListener("submit", (event) => {
  event.preventDefault();
  loadBookings().catch(showError);
});

byId("consumption-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const values = formObject(event.currentTarget);
  const memberId = profile.role === "MEMBER" ? profile.miembroId : Number(values.memberId);
  const query = values.mes ? `?mes=${encodeURIComponent(values.mes)}` : "";
  try {
    const result = await api(`/api/miembros/${memberId}/consumo${query}`);
    const list = byId("consumption-result");
    list.replaceChildren();
    const card = document.createElement("article");
    card.className = "record-card";
    const details = document.createElement("pre");
    details.textContent = JSON.stringify(result, null, 2);
    card.append(details);
    list.append(card);
  } catch (error) {
    showError(error);
  }
});

buildCatalogFields();
if (getToken()) {
  startSession(getToken()).catch((error) => {
    clearToken();
    loginPanel.hidden = false;
    appShell.hidden = true;
    showError(error);
  });
}
