const state = { products: [], suppliers: [], customers: [], categories: [], orders: [], lowStock: [], transitioningOrders: new Set(), filter: "", movementKind: "entries", loading: false, accessToken: null, role: null };
const byId = (id) => document.getElementById(id);

async function api(path, options = {}) {
  const headers = new Headers(options.headers || {});
  if (state.accessToken) headers.set("Authorization", `Bearer ${state.accessToken}`);
  const response = await fetch(path, { ...options, headers });
  if (response.status === 401 && state.accessToken) {
    state.accessToken = null;
    state.role = null;
    showLogin("Sua sessão expirou. Entre novamente.");
  }
  if (response.status === 204) return null;
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    const detail = payload.message || payload.details && Object.values(payload.details).join(" ");
    throw new Error(detail || `A API respondeu com erro ${response.status}.`);
  }
  return payload;
}

const currency = (value) => new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" }).format(value);
const dateTime = (value) => new Intl.DateTimeFormat("pt-BR", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
const escapeHtml = (value = "") => String(value).replace(/[&<>"']/g, (character) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[character]);

function setConnection(online) {
  const light = document.querySelector(".status-light");
  light.classList.toggle("offline", !online);
  light.classList.toggle("loading", false);
  byId("connection-label").textContent = online ? "API conectada" : "API indisponível";
}

function showError(message) {
  byId("error-message").textContent = message;
  byId("error-banner").hidden = false;
}

function hideError() { byId("error-banner").hidden = true; }

async function loadData() {
  if (!state.accessToken) return;
  if (state.loading) return;
  state.loading = true;
  hideError();
  byId("refresh-button").disabled = true;
  byId("table-count").innerHTML = '<span class="spinner"></span> Atualizando dados';
  try {
    const [page, suppliers, customers, categories, orderPage, lowStock] = await Promise.all([
      api("/api/v1/products?size=500&sort=name,asc"),
      api("/api/v1/suppliers?sort=name,asc"),
      api("/api/v1/customers?sort=name,asc"),
      api("/api/v1/categories"),
      api("/api/v1/orders?size=100&sort=createdAt,desc"),
      api("/api/v1/inventory/low-stock")
    ]);
    state.suppliers = suppliers;
    state.customers = customers;
    state.categories = categories;
    state.orders = orderPage.content;
    state.lowStock = lowStock;
    state.products = await Promise.all(page.content.map(async (product) => {
      const balance = await api(`/api/v1/inventory/products/${product.id}`);
      return { ...product, quantity: balance.quantity };
    }));
    setConnection(true);
    renderDashboard(page.totalElements);
    renderOrders(orderPage.totalElements);
    populateMovementForm();
    populateOrderCustomer();
    byId("registration-card").hidden = state.role !== "ADMIN";
    loadOrderSummary();
  } catch (error) {
    setConnection(false);
    showError(`${error.message} Confira se a API e o PostgreSQL estão em execução.`);
    byId("products-body").innerHTML = '<tr><td colspan="6" class="empty-state">Não foi possível carregar os dados.</td></tr>';
    byId("table-count").textContent = "Falha ao conectar";
  } finally {
    state.loading = false;
    byId("refresh-button").disabled = false;
  }
}

async function loadFilteredOrders() {
  const status = byId("order-status-filter").value;
  const query = new URLSearchParams({ size: "100", sort: "createdAt,desc" });
  if (status) query.set("status", status);
  try {
    const page = await api(`/api/v1/orders?${query}`);
    renderOrders(page.totalElements, page.content);
  } catch (error) {
    showError(`Não foi possível filtrar os pedidos: ${error.message}`);
  }
}

function renderDashboard(totalElements = state.products.length) {
  const active = state.products.filter((product) => product.active);
  byId("stat-products").textContent = totalElements.toLocaleString("pt-BR");
  byId("stat-active").textContent = `${active.length.toLocaleString("pt-BR")} ativos nesta página`;
  byId("stat-units").textContent = active.reduce((sum, product) => sum + product.quantity, 0).toLocaleString("pt-BR");
  byId("stat-low-stock").textContent = state.lowStock.length.toLocaleString("pt-BR");
  byId("stat-pending-orders").textContent = state.orders.filter((order) => order.status === "PENDING").length.toLocaleString("pt-BR");

  byId("low-stock-count").textContent = `${state.lowStock.length.toLocaleString("pt-BR")} produto(s)`;
  byId("low-stock-body").innerHTML = state.lowStock.length ? state.lowStock.map((product) => `
    <tr>
      <td>${escapeHtml(product.sku)}</td>
      <td><strong>${escapeHtml(product.name)}</strong></td>
      <td><span class="category-pill">${escapeHtml(product.categoryName)}</span></td>
      <td><span class="stock-count low">${product.quantity.toLocaleString("pt-BR")} un.</span></td>
      <td>${product.minimumStock.toLocaleString("pt-BR")} un.</td>
    </tr>`).join("") : '<tr><td colspan="5" class="empty-state">Nenhum produto no limite mínimo ou abaixo dele.</td></tr>';

  const query = state.filter.trim().toLocaleLowerCase("pt-BR");
  const visible = state.products.filter((product) => !query || `${product.name} ${product.sku} ${product.categoryName}`.toLocaleLowerCase("pt-BR").includes(query));
  byId("products-body").innerHTML = visible.length ? visible.map((product) => `
    <tr data-history-id="${product.id}" tabindex="0" aria-label="Ver histórico de ${escapeHtml(product.name)}">
      <td><div class="product-cell"><span class="product-avatar">${escapeHtml(product.name.slice(0, 1).toUpperCase())}</span><div><div class="product-name">${escapeHtml(product.name)}</div><div class="product-sku">${escapeHtml(product.sku)}</div></div></div></td>
      <td><span class="category-pill">${escapeHtml(product.categoryName)}</span></td>
      <td class="price">${currency(product.unitPrice)}</td>
      <td><span class="stock-count ${product.quantity <= product.minimumStock ? "low" : ""}">${product.quantity.toLocaleString("pt-BR")} un.</span><div class="product-sku">Mínimo: ${product.minimumStock.toLocaleString("pt-BR")} un.</div></td>
      <td><span class="status-pill ${product.active ? "active" : "inactive"}">${product.active ? "Ativo" : "Inativo"}</span></td>
      <td><button class="row-action" data-stock-id="${product.id}" aria-label="Registrar movimentação para ${escapeHtml(product.name)}" title="Registrar movimentação">↕</button></td>
    </tr>`).join("") : '<tr><td colspan="6" class="empty-state">Nenhum produto corresponde à busca.</td></tr>';
  const shown = visible.length.toLocaleString("pt-BR");
  const total = Number(totalElements).toLocaleString("pt-BR");
  byId("table-count").textContent = query ? `${shown} resultado(s)` : `${shown} produto(s) exibido(s) de ${total}`;
}

function renderOrders(totalElements = state.orders.length, orders = state.orders) {
  byId("orders-body").innerHTML = orders.length ? orders.map((order) => {
    const customer = state.customers.find((item) => item.id === order.customerId);
    const statusLabels = { PENDING: "Pendente", CONFIRMED: "Confirmado", CANCELLED: "Cancelado" };
    const statusClass = { PENDING: "pending", CONFIRMED: "confirmed", CANCELLED: "cancelled" };
    const actions = order.status === "PENDING"
      ? `<button class="mini-action confirm" data-order-action="confirm" data-order-id="${order.id}">Confirmar</button><button class="mini-action cancel" data-order-action="cancel" data-order-id="${order.id}">Cancelar</button>`
      : order.status === "CONFIRMED"
        ? `<button class="mini-action cancel" data-order-action="cancel" data-order-id="${order.id}">Cancelar e devolver</button>`
        : "—";
    const lineCount = order.items.reduce((sum, item) => sum + item.quantity, 0);
    const itemSummary = order.items.map((item) => {
      const product = state.products.find((entry) => entry.id === item.productId);
      return product ? product.name : item.productId.slice(0, 8);
    }).join(", ");
    return `<tr>
      <td><div class="order-id">#${order.id.slice(0, 8).toUpperCase()}</div><div class="order-subtitle">${order.items.length} produto(s)</div></td>
      <td>${escapeHtml(customer ? customer.name : order.customerId.slice(0, 8))}</td>
      <td class="order-items-cell"><strong>${lineCount} un.</strong><div class="order-subtitle">${escapeHtml(itemSummary)}</div></td>
      <td class="price">${currency(order.total)}</td>
      <td><span class="status-pill ${statusClass[order.status]}">${statusLabels[order.status]}</span></td>
      <td>${dateTime(order.createdAt)}</td>
      <td><div class="order-actions">${actions}</div></td>
    </tr>`;
  }).join("") : '<tr><td colspan="7" class="empty-state">Nenhum pedido cadastrado. Use “Novo pedido” para começar.</td></tr>';
  byId("orders-count").textContent = `${orders.length.toLocaleString("pt-BR")} exibido(s) de ${Number(totalElements).toLocaleString("pt-BR")} pedido(s)`;
  byId("orders-body").querySelectorAll("[data-order-action]").forEach((button) => {
    const orderId = button.dataset.orderId;
    const action = button.dataset.orderAction;
    button.type = "button";
    button.addEventListener("click", (event) => {
      event.preventDefault();
      event.stopPropagation();
      transitionOrder(orderId, action, button);
    });
  });
}

function populateMovementForm() {
  const products = state.products.filter((product) => product.active);
  byId("movement-product").innerHTML = '<option value="">Selecione um produto</option>' + products.map((product) => `<option value="${product.id}">${escapeHtml(product.name)} · ${escapeHtml(product.sku)} · ${product.quantity} un.</option>`).join("");
  const activeSuppliers = state.suppliers.filter((supplier) => supplier.active);
  byId("movement-supplier").innerHTML = '<option value="">Sem fornecedor associado</option>' + activeSuppliers.map((supplier) => `<option value="${supplier.id}">${escapeHtml(supplier.name)}</option>`).join("");
}

function populateOrderCustomer() {
  const customers = state.customers.filter((customer) => customer.active);
  byId("order-customer").innerHTML = '<option value="">Selecione um cliente ativo</option>'
    + customers.map((customer) => `<option value="${customer.id}">${escapeHtml(customer.name)}</option>`).join("");
}

const registrationConfig = {
  customer: { eyebrow: "NOVO CLIENTE", title: "Cadastrar cliente", endpoint: "customers", button: "Salvar cliente" },
  supplier: { eyebrow: "NOVO FORNECEDOR", title: "Cadastrar fornecedor", endpoint: "suppliers", button: "Salvar fornecedor" },
  category: { eyebrow: "NOVA CATEGORIA", title: "Cadastrar categoria", endpoint: "categories", button: "Salvar categoria" },
  product: { eyebrow: "NOVO PRODUTO", title: "Cadastrar produto", endpoint: "products", button: "Salvar produto" }
};

function openRegistration(type) {
  const config = registrationConfig[type];
  if (!config) return;
  const form = byId("registration-form");
  form.reset();
  form.dataset.type = type;
  byId("registration-form-error").hidden = true;
  byId("registration-modal-eyebrow").textContent = config.eyebrow;
  byId("registration-modal-title").textContent = config.title;
  byId("submit-registration").textContent = config.button;

  if (type === "category") {
    byId("registration-fields").innerHTML = '<label class="form-field">Nome da categoria<input name="name" type="text" maxlength="80" placeholder="Ex.: Ferramentas" required></label>';
  } else if (type === "customer" || type === "supplier") {
    byId("registration-fields").innerHTML = `
      <label class="form-field">Nome<input name="name" type="text" maxlength="120" placeholder="Nome do ${type === "customer" ? "cliente" : "fornecedor"}" required></label>
      <label class="form-field">E-mail <span class="optional-label">(opcional)</span><input name="email" type="email" maxlength="254" placeholder="contato@example.com"></label>
      <label class="form-field">Telefone <span class="optional-label">(opcional)</span><input name="phone" type="tel" maxlength="24" pattern="^\\+?[0-9() .-]{8,24}$" placeholder="+55 11 3333-4444"></label>`;
  } else {
    const categories = state.categories.filter((category) => category.active);
    const categoryOptions = categories.map((category) =>
      `<option value="${category.id}">${escapeHtml(category.name)}</option>`).join("");
    const categoryHint = categories.length ? "" : '<p class="category-empty-hint">Cadastre uma categoria para poder associá-la ao produto. <button type="button" class="text-button" data-registration-type="category">Criar categoria</button></p>';
    byId("registration-fields").innerHTML = `
      <label class="form-field">SKU<input name="sku" type="text" maxlength="32" placeholder="Ex.: FERR-001" required></label>
      <label class="form-field">Nome do produto<input name="name" type="text" maxlength="120" placeholder="Ex.: Chave inglesa" required></label>
      <label class="form-field">Descrição <span class="optional-label">(opcional)</span><textarea name="description" maxlength="1000" placeholder="Detalhes do produto"></textarea></label>
      <label class="form-field">Preço unitário<input name="unitPrice" type="number" min="0.01" step="0.01" placeholder="0,00" required></label>
      <label class="form-field">Estoque mínimo<input name="minimumStock" type="number" min="0" step="1" value="0" required></label>
      <label class="form-field">Categoria<select name="categoryId" required><option value="">Selecione uma categoria</option>${categoryOptions}</select></label>${categoryHint}`;
  }
  byId("registration-modal").hidden = false;
  byId("registration-fields").querySelector("input, select")?.focus();
}

function closeRegistration() { byId("registration-modal").hidden = true; }

function registrationPayload(type, formData) {
  if (type === "category") return { name: String(formData.get("name")).trim() };
  if (type === "customer" || type === "supplier") {
    const payload = { name: String(formData.get("name")).trim() };
    const email = String(formData.get("email") || "").trim();
    const phone = String(formData.get("phone") || "").trim();
    if (email) payload.email = email;
    if (phone) payload.phone = phone;
    return payload;
  }
  const payload = {
    sku: String(formData.get("sku")).trim(),
    name: String(formData.get("name")).trim(),
    unitPrice: Number(formData.get("unitPrice")),
    minimumStock: Number(formData.get("minimumStock")),
    categoryId: formData.get("categoryId")
  };
  const description = String(formData.get("description") || "").trim();
  if (description) payload.description = description;
  return payload;
}

function addOrderItemRow() {
  const row = document.createElement("div");
  row.className = "order-item-row";
  const availableProducts = state.products.filter((product) => product.active && product.quantity > 0);
  const options = availableProducts.map((product) =>
    `<option value="${product.id}">${escapeHtml(product.name)} · ${escapeHtml(product.sku)} · Disponível: ${product.quantity} un. · ${currency(product.unitPrice)}</option>`).join("");
  const emptyOption = availableProducts.length ? "Selecione um produto" : "Nenhum produto com estoque disponível";
  row.innerHTML = `<label class="form-field">Produto<select class="order-product" required><option value="">${emptyOption}</option>${options}</select></label>
    <label class="form-field">Unidades<input class="order-quantity" type="number" min="1" step="1" value="1" required></label>
    <button type="button" class="remove-item" aria-label="Remover produto">×</button>`;
  row.querySelector(".order-product").addEventListener("change", () => {
    updateOrderProductOptions();
    updateOrderQuantityLimit(row);
    updateOrderTotal();
  });
  row.querySelector(".order-quantity").addEventListener("input", () => {
    updateOrderQuantityLimit(row);
    updateOrderTotal();
  });
  row.querySelector(".remove-item").addEventListener("click", () => {
    if (byId("order-items-list").children.length > 1) row.remove();
    updateOrderProductOptions();
    updateOrderTotal();
  });
  byId("order-items-list").append(row);
  updateOrderProductOptions();
  updateOrderTotal();
}

function updateOrderQuantityLimit(row) {
  const productId = row.querySelector(".order-product").value;
  const product = state.products.find((item) => item.id === productId);
  const quantity = row.querySelector(".order-quantity");
  if (!product) {
    quantity.removeAttribute("max");
    quantity.setCustomValidity("");
    return;
  }
  quantity.max = String(product.quantity);
  quantity.setCustomValidity(Number(quantity.value) > product.quantity
    ? `Há somente ${product.quantity} unidade(s) disponível(is).`
    : "");
}

function updateOrderProductOptions() {
  const rows = [...byId("order-items-list").querySelectorAll(".order-item-row")];
  const selected = rows.map((row) => row.querySelector(".order-product").value).filter(Boolean);
  rows.forEach((row) => {
    const select = row.querySelector(".order-product");
    [...select.options].forEach((option) => {
      option.disabled = option.value && option.value !== select.value && selected.includes(option.value);
    });
  });
}

function updateOrderTotal() {
  const total = [...byId("order-items-list").querySelectorAll(".order-item-row")].reduce((sum, row) => {
    const product = state.products.find((item) => item.id === row.querySelector(".order-product").value);
    const quantity = Number(row.querySelector(".order-quantity").value) || 0;
    return sum + (product ? Number(product.unitPrice) * quantity : 0);
  }, 0);
  byId("order-total-preview").textContent = currency(total);
}

function openOrderModal() {
  byId("order-form").reset();
  byId("order-form-error").hidden = true;
  byId("order-items-list").replaceChildren();
  addOrderItemRow();
  byId("order-modal").hidden = false;
}

function closeOrderModal() { byId("order-modal").hidden = true; }

async function transitionOrder(orderId, action, button) {
  const verb = action === "confirm" ? "confirmar" : "cancelar";
  if (action === "cancel" && !window.confirm("Cancelar este pedido? Se ele já foi confirmado, o estoque será devolvido.")) return;
  if (state.transitioningOrders.has(orderId)) return;
  state.transitioningOrders.add(orderId);
  button.disabled = true;
  try {
    await api(`/api/v1/orders/${orderId}/${action}`, { method: "POST" });
    toast(action === "confirm" ? "Pedido confirmado e estoque atualizado." : "Pedido cancelado.");
    await loadData();
  } catch (error) {
    showError(`Não foi possível ${verb} o pedido: ${error.message}`);
  } finally {
    state.transitioningOrders.delete(orderId);
    button.disabled = false;
  }
}

function openMovement(productId = "") {
  byId("form-error").hidden = true;
  byId("movement-form").reset();
  byId("movement-product").value = productId;
  byId("movement-modal").hidden = false;
  byId("movement-quantity").focus();
}

function closeMovement() { byId("movement-modal").hidden = true; }

function setMovementKind(kind) {
  state.movementKind = kind;
  document.querySelectorAll(".movement-tab").forEach((tab) => {
    const selected = tab.dataset.kind === kind;
    tab.classList.toggle("selected", selected);
    tab.setAttribute("aria-selected", String(selected));
  });
  byId("supplier-field").hidden = kind !== "entries";
  byId("submit-movement").textContent = kind === "entries" ? "Confirmar entrada" : "Confirmar saída";
}

async function showHistory(productId) {
  const product = state.products.find((item) => item.id === productId);
  if (!product) return;
  byId("history-title").textContent = product.name;
  byId("history-subtitle").textContent = `${product.sku} · saldo atual: ${product.quantity} un.`;
  byId("history-content").innerHTML = '<p class="history-empty"><span class="spinner"></span> Carregando histórico…</p>';
  byId("history-panel").classList.add("open");
  byId("history-panel").setAttribute("aria-hidden", "false");
  try {
    const movements = await api(`/api/v1/inventory/products/${productId}/movements`);
    byId("history-content").innerHTML = movements.length ? movements.map((movement) => {
      const entry = movement.type === "MANUAL_ENTRY" || movement.type === "CANCELLATION_RETURN";
      const supplier = movement.supplierId ? state.suppliers.find((item) => item.id === movement.supplierId) : null;
      const labels = { MANUAL_ENTRY: "Entrada manual", MANUAL_EXIT: "Saída manual", SALE: "Venda por pedido", CANCELLATION_RETURN: "Devolução de pedido" };
      const order = movement.orderId ? ` · Pedido ${movement.orderId.slice(0, 8)}` : "";
      return `<article class="history-item ${entry ? "entry" : "exit"}"><span class="history-qty">${entry ? "+" : "−"}${movement.quantity} un.</span><div class="history-type">${labels[movement.type] || "Movimentação"}</div><div class="history-meta">${dateTime(movement.occurredAt)}${supplier ? ` · ${escapeHtml(supplier.name)}` : ""}${order}</div></article>`;
    }).join("") : '<p class="history-empty">Nenhuma movimentação registrada para este produto.</p>';
  } catch (error) {
    byId("history-content").innerHTML = `<p class="history-empty">${escapeHtml(error.message)}</p>`;
  }
}

function closeHistory() {
  byId("history-panel").classList.remove("open");
  byId("history-panel").setAttribute("aria-hidden", "true");
}

function toast(message) {
  const element = byId("toast");
  element.textContent = message;
  element.classList.add("show");
  window.setTimeout(() => element.classList.remove("show"), 2800);
}

function showLogin(message = "") {
  byId("login-gate").hidden = false;
  byId("login-error").textContent = message;
  byId("login-error").hidden = !message;
  byId("user-role").textContent = "";
  byId("registration-card").hidden = true;
}

function localDateInput(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

async function loadOrderSummary(event) {
  event?.preventDefault();
  const from = byId("summary-from").value;
  const to = byId("summary-to").value;
  const button = byId("load-summary");
  const error = byId("summary-error");
  if (!from || !to) return;
  button.disabled = true;
  error.hidden = true;
  try {
    const summary = await api(`/api/v1/orders/summary?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
    byId("summary-total").textContent = summary.totalOrders.toLocaleString("pt-BR");
    byId("summary-pending").textContent = summary.pendingOrders.toLocaleString("pt-BR");
    byId("summary-confirmed").textContent = summary.confirmedOrders.toLocaleString("pt-BR");
    byId("summary-cancelled").textContent = summary.cancelledOrders.toLocaleString("pt-BR");
    byId("summary-revenue").textContent = currency(summary.confirmedRevenue);
    byId("summary-period").textContent = `Período: ${new Intl.DateTimeFormat("pt-BR", { dateStyle: "medium", timeZone: "UTC" }).format(new Date(`${from}T12:00:00Z`))} a ${new Intl.DateTimeFormat("pt-BR", { dateStyle: "medium", timeZone: "UTC" }).format(new Date(`${to}T12:00:00Z`))}`;
  } catch (requestError) {
    error.textContent = requestError.message;
    error.hidden = false;
  } finally {
    button.disabled = false;
  }
}

byId("today-label").textContent = new Intl.DateTimeFormat("pt-BR", { weekday: "long", day: "numeric", month: "long" }).format(new Date()).toUpperCase();
const today = new Date();
byId("summary-from").value = localDateInput(new Date(today.getFullYear(), today.getMonth(), 1));
byId("summary-to").value = localDateInput(today);
byId("order-summary-form").addEventListener("submit", loadOrderSummary);
byId("login-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const button = byId("login-submit");
  button.disabled = true;
  byId("login-error").hidden = true;
  try {
    const formData = new FormData(event.currentTarget);
    const session = await api("/api/v1/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: formData.get("email"), password: formData.get("password") })
    });
    state.accessToken = session.accessToken;
    state.role = session.role;
    byId("login-gate").hidden = true;
    byId("user-role").textContent = state.role === "ADMIN" ? "Administrador" : "Operador";
    await loadData();
  } catch (error) {
    byId("login-error").textContent = error.message;
    byId("login-error").hidden = false;
  } finally {
    button.disabled = false;
    event.currentTarget.elements.password.value = "";
  }
});
byId("logout-button").addEventListener("click", () => {
  state.accessToken = null;
  state.role = null;
  showLogin();
  byId("login-form").reset();
});
byId("open-movement").addEventListener("click", () => openMovement());
byId("open-order").addEventListener("click", openOrderModal);
byId("refresh-button").addEventListener("click", loadData);
byId("refresh-orders").addEventListener("click", loadData);
byId("order-status-filter").addEventListener("change", loadFilteredOrders);
byId("dismiss-error").addEventListener("click", hideError);
byId("close-modal").addEventListener("click", closeMovement);
byId("cancel-modal").addEventListener("click", closeMovement);
byId("close-history").addEventListener("click", closeHistory);
byId("close-order-modal").addEventListener("click", closeOrderModal);
byId("cancel-order-modal").addEventListener("click", closeOrderModal);
byId("close-registration-modal").addEventListener("click", closeRegistration);
byId("cancel-registration-modal").addEventListener("click", closeRegistration);
byId("add-order-item").addEventListener("click", addOrderItemRow);
byId("search-input").addEventListener("input", (event) => { state.filter = event.target.value; renderDashboard(); });
document.querySelectorAll(".movement-tab").forEach((tab) => tab.addEventListener("click", () => setMovementKind(tab.dataset.kind)));
document.querySelectorAll("[data-open-movement]").forEach((link) => link.addEventListener("click", (event) => { event.preventDefault(); openMovement(); }));
byId("movement-modal").addEventListener("click", (event) => { if (event.target === byId("movement-modal")) closeMovement(); });
byId("products-body").addEventListener("click", (event) => {
  const movementButton = event.target.closest("[data-stock-id]");
  if (movementButton) { event.stopPropagation(); openMovement(movementButton.dataset.stockId); return; }
  const row = event.target.closest("[data-history-id]");
  if (row) showHistory(row.dataset.historyId);
});
byId("products-body").addEventListener("keydown", (event) => {
  if ((event.key === "Enter" || event.key === " ") && event.target.matches("tr[data-history-id]")) {
    event.preventDefault(); showHistory(event.target.dataset.historyId);
  }
});
byId("order-modal").addEventListener("click", (event) => { if (event.target === byId("order-modal")) closeOrderModal(); });
byId("registration-modal").addEventListener("click", (event) => {
  if (event.target === byId("registration-modal")) closeRegistration();
});
document.body.addEventListener("click", (event) => {
  const button = event.target.closest("[data-registration-type]");
  if (!button) return;
  event.preventDefault();
  openRegistration(button.dataset.registrationType);
});
byId("registration-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const type = form.dataset.type;
  const config = registrationConfig[type];
  const button = byId("submit-registration");
  button.disabled = true;
  byId("registration-form-error").hidden = true;
  try {
    const payload = registrationPayload(type, new FormData(form));
    await api(`/api/v1/${config.endpoint}`, {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });
    closeRegistration();
    const successMessages = {
      customer: "Cliente cadastrado com sucesso.",
      supplier: "Fornecedor cadastrado com sucesso.",
      category: "Categoria cadastrada com sucesso.",
      product: "Produto cadastrado com sucesso."
    };
    toast(successMessages[type]);
    await loadData();
  } catch (error) {
    byId("registration-form-error").textContent = error.message;
    byId("registration-form-error").hidden = false;
  } finally {
    button.disabled = false;
  }
});
byId("order-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const items = [...byId("order-items-list").querySelectorAll(".order-item-row")].map((row) => ({
    productId: row.querySelector(".order-product").value,
    quantity: Number(row.querySelector(".order-quantity").value)
  }));
  const button = byId("submit-order");
  button.disabled = true;
  byId("order-form-error").hidden = true;
  try {
    const order = await api("/api/v1/orders", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ customerId: byId("order-customer").value, items })
    });
    closeOrderModal();
    toast(`Pedido #${order.id.slice(0, 8).toUpperCase()} criado como pendente.`);
    await loadData();
  } catch (error) {
    byId("order-form-error").textContent = error.message;
    byId("order-form-error").hidden = false;
  } finally {
    button.disabled = false;
  }
});
byId("movement-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const productId = byId("movement-product").value;
  const quantity = Number(byId("movement-quantity").value);
  const button = byId("submit-movement");
  button.disabled = true;
  byId("form-error").hidden = true;
  try {
    const body = { quantity };
    if (state.movementKind === "entries" && byId("movement-supplier").value) body.supplierId = byId("movement-supplier").value;
    await api(`/api/v1/inventory/products/${productId}/${state.movementKind}`, {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body)
    });
    closeMovement();
    toast(state.movementKind === "entries" ? "Entrada registrada com sucesso." : "Saída registrada com sucesso.");
    await loadData();
  } catch (error) {
    byId("form-error").textContent = error.message;
    byId("form-error").hidden = false;
  } finally {
    button.disabled = false;
  }
});

showLogin();
