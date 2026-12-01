// Raised-bed repair entries for the selected plot (Member 2). Ground plots do not show this section.

const repairMessages = document.getElementById("repairMessages");
const repairForm = document.getElementById("repairForm");
const repairSearch = document.getElementById("repairSearch");
let editingRepair = null;

function fmtPeso(value) {
    return value === null || value === undefined ? blank("") : "PHP " + Number(value).toFixed(2);
}

async function searchRepairs() {
    clearMessages(repairMessages);
    const data = Object.fromEntries(new FormData(repairSearch));
    data.plot = current.plot.plotCode;
    try {
        const rows = await api("/api/repairs" + query(data));
        document.getElementById("repairRows").innerHTML = rows.map((r) => "<tr>"
            + "<td><strong>" + esc(r.repairCode) + "</strong></td>"
            + "<td>" + esc(r.repairDate) + "</td>"
            + "<td>" + esc(r.workDesc) + "</td>"
            + '<td class="num">' + fmtPeso(r.cost) + "</td>"
            + '<td class="num">'
            + '<button type="button" class="link" data-edit="' + esc(r.repairCode) + '">Correct</button> · '
            + '<button type="button" class="link" data-delete="' + esc(r.repairCode) + '">Delete</button>'
            + "</td></tr>").join("");
        document.getElementById("noRepairRows").classList.toggle("hidden", rows.length > 0);
    } catch (e) {
        showError(repairMessages, e);
    }
}

function openRepairForm(title, r) {
    editingRepair = r;
    document.getElementById("repairTitle").textContent = title;
    document.getElementById("gDate").value = r ? r.repairDate : "";
    document.getElementById("gDate").max = todayIso();
    document.getElementById("gDesc").value = r ? r.workDesc : "";
    document.getElementById("gCost").value = r && r.cost !== null ? r.cost : "";
    repairForm.classList.remove("hidden");
}

document.getElementById("openRepair").addEventListener("click", () => openRepairForm("Record a repair", null));
document.getElementById("cancelRepair").addEventListener("click", () => repairForm.classList.add("hidden"));

document.getElementById("repairRows").addEventListener("click", async (event) => {
    const button = event.target.closest("button");
    if (!button) return;
    clearMessages(repairMessages);
    try {
        if (button.dataset.delete) {
            const code = button.dataset.delete;
            if (!(await confirmAction("Delete repair entry " + code + "?"))) return;
            await api("/api/repairs/" + encodeURIComponent(code), { method: "DELETE" });
            repairForm.classList.add("hidden");
            await loadPlot();
            showNotice(repairMessages, "ok", "Repair '" + esc(code) + "' deleted.");
            return;
        }
        const r = await api("/api/repairs/" + encodeURIComponent(button.dataset.edit));
        openRepairForm("Correct repair " + r.repairCode, r);
    } catch (e) {
        showError(repairMessages, e);
    }
});

repairForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(repairMessages);
    const cost = document.getElementById("gCost").value;
    const body = {
        repairDate: document.getElementById("gDate").value || null,
        workDesc: document.getElementById("gDesc").value,
        cost: cost === "" ? null : Number(cost),
    };
    try {
        let saved;
        if (editingRepair) {
            body.revNo = editingRepair.revNo;
            saved = await api("/api/repairs/" + encodeURIComponent(editingRepair.repairCode), { method: "PUT", body });
        } else {
            body.plotCode = current.plot.plotCode;
            saved = await api("/api/repairs", { method: "POST", body });
        }
        repairForm.classList.add("hidden");
        await loadPlot();
        showNotice(repairMessages, "ok", "Repair '" + esc(saved.repairCode) + "' saved.");
    } catch (e) {
        showError(repairMessages, e, () => {
            repairForm.classList.add("hidden");
            searchRepairs();
        });
    }
});

repairSearch.addEventListener("submit", (event) => {
    event.preventDefault();
    searchRepairs();
});

onPlotLoaded.push(() => {
    document.getElementById("repairSection").classList.toggle("hidden", !isRaised());
    if (isRaised()) searchRepairs();
});
