// One household: saved values, assignment history, contact edits and deletion (Member 1).

const code = new URLSearchParams(location.search).get("code") || "";
const messages = document.getElementById("messages");
const editForm = document.getElementById("editForm");
const deleteDialog = document.getElementById("deleteDialog");
let current = null;

function facts(pairs) {
    return pairs.map(([label, value]) => "<dt>" + esc(label) + "</dt><dd>" + value + "</dd>").join("");
}

function render(detail) {
    current = detail;
    const h = detail.household;
    document.getElementById("title").textContent = "Household " + h.code;
    document.getElementById("subtitle").textContent = h.label;
    document.getElementById("facts").innerHTML = facts([
        ["Household number", esc(h.code)],
        ["Registration date", esc(h.registered)],
        ["Label", esc(h.label)],
        ["Contact", esc(h.contact)],
        ["Mobile", h.mobile ? esc(h.mobile) : blank("Not available")],
        ["Address", esc(h.address)],
        ["Neighborhood", esc(h.zone) + " · " + esc(h.zoneName)],
        ["Revision", esc(h.revNo)],
    ]);
    document.getElementById("assignments").innerHTML = detail.assignments.map((a) => "<tr>"
        + "<td><strong>" + esc(a.assignCode) + "</strong></td>"
        + '<td><a href="plot.html?code=' + encodeURIComponent(a.plotCode) + '">' + esc(a.plotCode) + "</a></td>"
        + "<td>" + esc(a.plotLocation) + "</td>"
        + "<td>" + esc(a.startDate) + "</td>"
        + "<td>" + fmtDate(a.endDate, "Open-ended") + "</td>"
        + "<td>" + (a.remarks ? esc(a.remarks) : blank("")) + "</td>"
        + "</tr>").join("");
    const used = detail.assignments.length > 0;
    document.getElementById("noAssignments").classList.toggle("hidden", used);
    document.getElementById("openDelete").disabled = used;
    document.getElementById("deleteNote").textContent = used
        ? "Deletion blocked: assignments refer to this household." : "";
    document.getElementById("content").classList.remove("hidden");
}

async function load() {
    clearMessages(messages);
    try {
        render(await api("/api/households/" + encodeURIComponent(code)));
    } catch (e) {
        document.getElementById("content").classList.add("hidden");
        showError(messages, e);
    }
}

document.getElementById("openEdit").addEventListener("click", () => {
    const h = current.household;
    document.getElementById("contact").value = h.contact;
    document.getElementById("mobile").value = h.mobile || "";
    document.getElementById("address").value = h.address;
    editForm.classList.remove("hidden");
});

document.getElementById("cancelEdit").addEventListener("click", () => editForm.classList.add("hidden"));

editForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    try {
        render(await api("/api/households/" + encodeURIComponent(current.household.code), {
            method: "PUT",
            body: {
                contact: document.getElementById("contact").value,
                mobile: document.getElementById("mobile").value,
                address: document.getElementById("address").value,
                revNo: current.household.revNo,
            },
        }));
        editForm.classList.add("hidden");
        showNotice(messages, "ok", "Updated (contact replaced on the same household; no new household).");
    } catch (e) {
        showError(messages, e, load);
    }
});

document.getElementById("openDelete").addEventListener("click", () => {
    document.getElementById("confirmLabel").textContent =
        "Type the household number (" + current.household.code + ") to confirm deletion";
    document.getElementById("confirmCode").value = "";
    deleteDialog.showModal();
});

document.getElementById("cancelDelete").addEventListener("click", () => deleteDialog.close());

document.getElementById("confirmDelete").addEventListener("click", async () => {
    const h = current.household;
    if (document.getElementById("confirmCode").value.trim().toUpperCase() !== h.code.toUpperCase()) {
        deleteDialog.close();
        showNotice(messages, "info", "Deletion cancelled.");
        return;
    }
    deleteDialog.close();
    try {
        await api("/api/households/" + encodeURIComponent(h.code) + "?revNo=" + h.revNo, { method: "DELETE" });
        location.href = "households.html";
    } catch (e) {
        showError(messages, e, load);
    }
});

load();
