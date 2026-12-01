// Assignments for the selected plot: search, assign, correct, release and delete (Member 2).

const assignMessages = document.getElementById("assignMessages");
const assignForm = document.getElementById("assignForm");
const assignSearch = document.getElementById("assignSearch");
let assignRows = [];
let assignMode = null; // "create", "edit" or "release"
let editing = null;
let openBatches = [];

/** Asks a yes/no question in the shared dialog. */
function confirmAction(text) {
    const dialog = document.getElementById("confirmDialog");
    document.getElementById("confirmText").textContent = text;
    dialog.showModal();
    return new Promise((resolve) => {
        const done = (answer) => {
            dialog.close();
            document.getElementById("confirmYes").onclick = null;
            document.getElementById("confirmNo").onclick = null;
            resolve(answer);
        };
        document.getElementById("confirmYes").onclick = () => done(true);
        document.getElementById("confirmNo").onclick = () => done(false);
    });
}

async function searchAssignments() {
    clearMessages(assignMessages);
    const data = Object.fromEntries(new FormData(assignSearch));
    data.plot = current.plot.plotCode;
    try {
        assignRows = await api("/api/assignments" + query(data));
        document.getElementById("assignRows").innerHTML = assignRows.map((a) => "<tr>"
            + "<td><strong>" + esc(a.assignCode) + "</strong></td>"
            + '<td><a href="household.html?code=' + encodeURIComponent(a.householdCode) + '">'
            + esc(a.householdLabel) + '</a><span class="sub">' + esc(a.householdCode) + "</span></td>"
            + "<td>" + esc(a.startDate) + "</td>"
            + "<td>" + fmtDate(a.endDate, "Open-ended") + "</td>"
            + '<td class="num">'
            + '<button type="button" class="link" data-edit="' + esc(a.assignCode) + '">Correct</button> · '
            + '<button type="button" class="link" data-release="' + esc(a.assignCode) + '">Release</button> · '
            + '<button type="button" class="link" data-delete="' + esc(a.assignCode) + '">Delete</button>'
            + "</td></tr>").join("");
        document.getElementById("noAssignRows").classList.toggle("hidden", assignRows.length > 0);
    } catch (e) {
        showError(assignMessages, e);
    }
}

function openAssignForm(mode, title, a) {
    assignMode = mode;
    editing = a;
    document.getElementById("assignTitle").textContent = title;
    document.getElementById("householdField").classList.toggle("hidden", mode !== "create");
    document.getElementById("startField").classList.toggle("hidden", mode === "release");
    document.getElementById("fEndLabel").textContent = mode === "release" ? "End date" : "End date (blank if open-ended)";
    document.getElementById("fStart").value = a ? a.startDate : "";
    document.getElementById("fEnd").value = a && a.endDate ? a.endDate : "";
    document.getElementById("fRemarks").value = a && a.remarks ? a.remarks : "";
    openBatches = [];
    document.getElementById("openBatches").classList.add("hidden");
    assignForm.classList.remove("hidden");
}

/** Ongoing batches under the assignment being released; they are closed in the same save. */
async function showOpenBatches(a) {
    const rows = await api("/api/plantings" + query({ plot: a.plotCode, status: "ONGOING" }));
    openBatches = rows.filter((p) => p.assignCode === a.assignCode);
    document.getElementById("openBatchRows").innerHTML = openBatches.map((p) => "<tr>"
        + "<td><strong>" + esc(p.plantCode) + "</strong></td>"
        + "<td>" + esc(p.cropName) + '<span class="sub">' + esc(p.variety) + "</span></td>"
        + "<td>" + esc(p.plantDate) + "</td>"
        + '<td><input type="date" data-close="' + esc(p.plantCode) + '" max="' + todayIso() + '"></td>'
        + "</tr>").join("");
    document.getElementById("openBatches").classList.toggle("hidden", openBatches.length === 0);
}

document.getElementById("openAssign").addEventListener("click", async () => {
    try {
        const households = await api("/api/assignments/household-choices");
        fillSelect(document.getElementById("fHousehold"), households, (h) => h.code,
            (h) => h.code + " · " + h.label, "Choose a household");
        openAssignForm("create", "Assign " + current.plot.plotCode + " to a household", null);
    } catch (e) {
        showError(assignMessages, e);
    }
});

document.getElementById("cancelAssign").addEventListener("click", () => assignForm.classList.add("hidden"));

document.getElementById("assignRows").addEventListener("click", async (event) => {
    const button = event.target.closest("button");
    if (!button) return;
    clearMessages(assignMessages);
    try {
        if (button.dataset.delete) {
            const code = button.dataset.delete;
            if (!(await confirmAction("Delete unused assignment " + code + "?"))) return;
            await api("/api/assignments/" + encodeURIComponent(code), { method: "DELETE" });
            assignForm.classList.add("hidden");
            await loadPlot();
            showNotice(assignMessages, "ok", "Unused assignment '" + esc(code) + "' deleted.");
            return;
        }
        // Load the saved values (with the revision number) before correction or release.
        const a = await api("/api/assignments/" + encodeURIComponent(button.dataset.edit || button.dataset.release));
        if (button.dataset.edit) openAssignForm("edit", "Correct assignment " + a.assignCode, a);
        else {
            openAssignForm("release", "Release assignment " + a.assignCode, a);
            await showOpenBatches(a);
        }
    } catch (e) {
        showError(assignMessages, e);
    }
});

assignForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(assignMessages);
    const value = (id) => document.getElementById(id).value || null;
    try {
        let saved;
        if (assignMode === "create") {
            saved = await api("/api/assignments", {
                method: "POST",
                body: { householdCode: value("fHousehold"), plotCode: current.plot.plotCode,
                    startDate: value("fStart"), endDate: value("fEnd"), remarks: value("fRemarks") },
            });
        } else if (assignMode === "edit") {
            saved = await api("/api/assignments/" + encodeURIComponent(editing.assignCode), {
                method: "PUT",
                body: { startDate: value("fStart"), endDate: value("fEnd"), remarks: value("fRemarks"),
                    revNo: editing.revNo },
            });
        } else if (openBatches.length > 0) {
            const closures = openBatches.map((p) => ({
                plantCode: p.plantCode,
                closeDate: document.querySelector('[data-close="' + p.plantCode + '"]').value || null,
                revNo: p.revNo,
            }));
            saved = await api("/api/plantings/close-and-release/" + encodeURIComponent(editing.assignCode), {
                method: "POST",
                body: { endDate: value("fEnd"), remarks: value("fRemarks"), revNo: editing.revNo, closures },
            });
        } else {
            saved = await api("/api/assignments/" + encodeURIComponent(editing.assignCode) + "/release", {
                method: "POST",
                body: { endDate: value("fEnd"), remarks: value("fRemarks"), revNo: editing.revNo },
            });
        }
        assignForm.classList.add("hidden");
        await loadPlot();
        showNotice(assignMessages, "ok", "Assignment '" + esc(saved.assignCode) + "' saved.");
    } catch (e) {
        showError(assignMessages, e, () => {
            assignForm.classList.add("hidden");
            searchAssignments();
        });
    }
});

assignSearch.addEventListener("submit", (event) => {
    event.preventDefault();
    searchAssignments();
});

onPlotLoaded.push(() => searchAssignments());
