// Batch detail page: saved values, assignment context and harvest entries.

const code = new URLSearchParams(location.search).get("code") || "";
const messages = document.getElementById("messages");
const content = document.getElementById("content");

/** The detail last loaded from the server; edits send its revision number. */
let current = null;

function facts(pairs) {
    return pairs.map(([label, value]) => "<dt>" + esc(label) + "</dt><dd>" + value + "</dd>").join("");
}

function render(detail) {
    current = detail;
    const p = detail.planting;
    const a = detail.assignment;

    document.title = p.plantCode + " · Community Garden";
    document.getElementById("title").textContent = "Batch " + p.plantCode;
    document.getElementById("subtitle").textContent =
        p.cropName + " (" + p.variety + ") on plot " + a.plotCode;
    document.getElementById("status").innerHTML = statusBadge(p.closeDate);

    document.getElementById("batchFacts").innerHTML = facts([
        ["Crop", esc(p.cropCode) + " · " + esc(p.cropName) + '<span class="sub">' + esc(p.variety) + "</span>"],
        ["Planting date", esc(p.plantDate)],
        ["Method", esc(p.methodLabel)],
        ["Batch area", fmtArea(p.plantArea)],
        ["Closure date", fmtDate(p.closeDate, "Ongoing (not closed)")],
        ["Revision", esc(p.revNo)],
    ]);

    document.getElementById("assignmentFacts").innerHTML = facts([
        ["Assignment", esc(a.assignCode)],
        ["Household", esc(a.householdLabel) + '<span class="sub">' + esc(a.householdCode)
            + " · contact " + esc(a.contact) + "</span>"],
        ["Plot", esc(a.plotCode) + " · " + esc(a.plotType)
            + '<span class="sub">' + esc(a.plotLocation) + " · " + fmtArea(a.plotArea) + " usable</span>"],
        ["Authorized from", esc(a.startDate)],
        ["Authorized to", fmtDate(a.endDate, "Open-ended")],
    ]);

    const harvests = document.getElementById("harvests");
    harvests.innerHTML = detail.harvests.map((h) => "<tr>"
        + "<td>" + esc(h.seq) + "</td>"
        + "<td>" + esc(h.harvestDate) + "</td>"
        + '<td class="num">' + fmtKg(h.qtyKg) + "</td>"
        + "<td>" + (h.remarks ? esc(h.remarks) : blank()) + "</td>"
        + "</tr>").join("");
    document.getElementById("noHarvests").classList.toggle("hidden", detail.harvests.length > 0);

    content.classList.remove("hidden");
    renderActions(detail);
}

// ---------- Edit / close / delete ----------

const editForm = document.getElementById("editForm");
const closeForm = document.getElementById("closeForm");
const deleteDialog = document.getElementById("deleteDialog");

function hideForms() {
    editForm.classList.add("hidden");
    closeForm.classList.add("hidden");
}

function renderActions(detail) {
    const p = detail.planting;
    const harvested = detail.harvests.length > 0;
    document.getElementById("openClose").textContent = p.closeDate ? "Correct closure date" : "Close batch";
    const deleteButton = document.getElementById("openDelete");
    deleteButton.disabled = harvested;
    document.getElementById("deleteNote").textContent = harvested
        ? "This batch has harvest entries, so it is kept as history and cannot be deleted."
        : "";
}

async function openEdit() {
    hideForms();
    const p = current.planting;
    const [crops, methods] = await Promise.all([loadLookup("crops"), loadLookup("methods")]);
    const crop = document.getElementById("editCrop");
    fillSelect(crop, crops, (c) => c.code, (c) => c.code + " · " + c.name + " (" + c.variety + ")");
    crop.value = p.cropCode;
    const harvested = current.harvests.length > 0;
    crop.disabled = harvested;
    document.getElementById("cropHint").textContent = harvested
        ? "Locked: this batch already has harvest entries."
        : "";
    const method = document.getElementById("editMethod");
    fillSelect(method, methods, (m) => m.code, (m) => m.label);
    method.value = p.methodCode;
    const date = document.getElementById("editDate");
    date.value = p.plantDate;
    date.max = todayIso();
    document.getElementById("editArea").value = Number(p.plantArea).toFixed(2);
    editForm.classList.remove("hidden");
}

function openClose() {
    hideForms();
    const p = current.planting;
    const a = current.assignment;
    const lastHarvest = current.harvests.reduce((max, h) => (h.harvestDate > max ? h.harvestDate : max), "");
    const date = document.getElementById("closeDate");
    date.value = p.closeDate || "";
    date.min = lastHarvest > p.plantDate ? lastHarvest : p.plantDate;
    date.max = a.endDate && a.endDate < todayIso() ? a.endDate : todayIso();
    document.getElementById("closeTitle").textContent = p.closeDate ? "Correct closure date" : "Close batch";
    const rules = ["on or after the planting date " + p.plantDate];
    if (lastHarvest) rules.push("on or after the last harvest " + lastHarvest);
    if (a.endDate) rules.push("on or before the assignment end " + a.endDate);
    rules.push("not in the future");
    document.getElementById("closeHint").textContent = "The date must be " + rules.join(", ") + ".";
    closeForm.classList.remove("hidden");
}

function openDelete() {
    hideForms();
    const p = current.planting;
    document.getElementById("deleteFacts").innerHTML = facts([
        ["Batch", esc(p.plantCode)],
        ["Crop", esc(p.cropName) + " (" + esc(p.variety) + ")"],
        ["Planted", esc(p.plantDate)],
        ["Area", fmtArea(p.plantArea)],
    ]);
    deleteDialog.showModal();
}

async function submitEdit(event) {
    event.preventDefault();
    clearMessages(messages);
    try {
        const updated = await api("/api/plantings/" + encodeURIComponent(current.planting.plantCode), {
            method: "PUT",
            body: {
                cropCode: document.getElementById("editCrop").value,
                plantDate: document.getElementById("editDate").value || null,
                methodCode: document.getElementById("editMethod").value,
                plantArea: document.getElementById("editArea").value || null,
                revNo: current.planting.revNo,
            },
        });
        hideForms();
        render(updated);
        showNotice(messages, "ok", "Changes saved.");
    } catch (e) {
        showError(messages, e, load);
    }
}

async function submitClose(event) {
    event.preventDefault();
    clearMessages(messages);
    try {
        const updated = await api("/api/plantings/" + encodeURIComponent(current.planting.plantCode) + "/close", {
            method: "POST",
            body: { closeDate: document.getElementById("closeDate").value || null, revNo: current.planting.revNo },
        });
        hideForms();
        render(updated);
        showNotice(messages, "ok", "Closure date saved. The batch and its harvests are kept.");
    } catch (e) {
        showError(messages, e, load);
    }
}

async function confirmDelete() {
    deleteDialog.close();
    clearMessages(messages);
    const p = current.planting;
    try {
        await api("/api/plantings/" + encodeURIComponent(p.plantCode) + query({ revNo: p.revNo }), {
            method: "DELETE",
        });
        content.classList.add("hidden");
        showNotice(messages, "ok", "Batch " + esc(p.plantCode) + ' was deleted. <a href="index.html">Back to batches</a>.');
    } catch (e) {
        showError(messages, e, load);
    }
}

document.getElementById("openEdit").addEventListener("click", () => openEdit().catch((e) => showError(messages, e)));
document.getElementById("openClose").addEventListener("click", openClose);
document.getElementById("openDelete").addEventListener("click", openDelete);
document.getElementById("confirmDelete").addEventListener("click", confirmDelete);
document.getElementById("cancelDelete").addEventListener("click", () => deleteDialog.close());
editForm.addEventListener("submit", submitEdit);
closeForm.addEventListener("submit", submitClose);
document.querySelectorAll("[data-cancel]").forEach((b) => b.addEventListener("click", hideForms));

async function load() {
    clearMessages(messages);
    if (!code.trim()) {
        content.classList.add("hidden");
        showNotice(messages, "error", 'No batch was selected. <a href="index.html">Search for a batch</a>.');
        return;
    }
    try {
        render(await api("/api/plantings/" + encodeURIComponent(code)));
    } catch (e) {
        content.classList.add("hidden");
        showError(messages, e);
    }
}

load();
