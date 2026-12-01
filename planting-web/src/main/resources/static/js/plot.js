// One plot with its physical details (Member 2). Assignments and repairs live in their own scripts.

const plotCode = new URLSearchParams(location.search).get("code") || "";
const messages = document.getElementById("messages");
const editForm = document.getElementById("editForm");
const deleteDialog = document.getElementById("deleteDialog");
const onPlotLoaded = [];
let current = null;

function facts(pairs) {
    return pairs.map(([label, value]) => "<dt>" + esc(label) + "</dt><dd>" + value + "</dd>").join("");
}

function isRaised() {
    return current.plot.typeCode === "RSD";
}

function render(detail) {
    current = detail;
    const p = detail.plot;
    document.getElementById("title").textContent = "Plot " + p.plotCode;
    document.getElementById("subtitle").textContent = p.location;
    const details = isRaised()
        ? [["Bed material", esc(p.material)], ["Bed height", Number(p.height).toFixed(2) + " cm"]]
        : [["Soil texture", esc(p.texture)], ["Soil pH", p.ph === null ? blank("Unassessed") : esc(Number(p.ph).toFixed(2))]];
    document.getElementById("facts").innerHTML = facts([
        ["Plot code", esc(p.plotCode)],
        ["Location", esc(p.location)],
        ["Usable area", fmtArea(p.area)],
        ["Plot type", esc(p.plotType)],
        ...details,
        ["Revision", esc(p.revNo)],
    ]);
    const used = detail.assignments.length > 0 || (detail.repairs || []).length > 0;
    document.getElementById("openDelete").disabled = used;
    document.getElementById("deleteNote").textContent = used
        ? "Delete blocked: this plot has assignments or repairs." : "";
    document.querySelectorAll(".ground-only").forEach((el) => el.classList.toggle("hidden", isRaised()));
    document.querySelectorAll(".raised-only").forEach((el) => el.classList.toggle("hidden", !isRaised()));
    document.getElementById("content").classList.remove("hidden");
    onPlotLoaded.forEach((fn) => fn(detail));
}

async function loadPlot() {
    try {
        render(await api("/api/plots/" + encodeURIComponent(plotCode)));
    } catch (e) {
        document.getElementById("content").classList.add("hidden");
        showError(messages, e);
    }
}

function numberOrNull(id) {
    const v = document.getElementById(id).value;
    return v === "" ? null : Number(v);
}

document.getElementById("openEdit").addEventListener("click", async () => {
    const p = current.plot;
    const [textures, materials] = await Promise.all([loadLookup("textures"), loadLookup("materials")]);
    fillSelect(document.getElementById("editTexture"), textures, (t) => t.code, (t) => t.label);
    fillSelect(document.getElementById("editMaterial"), materials, (m) => m.code, (m) => m.label);
    document.getElementById("editLocation").value = p.location;
    document.getElementById("editArea").value = p.area;
    document.getElementById("editTexture").value = p.textureCode || "";
    document.getElementById("editPh").value = p.ph === null ? "" : p.ph;
    document.getElementById("editMaterial").value = p.materialCode || "";
    document.getElementById("editHeight").value = p.height === null ? "" : p.height;
    editForm.classList.remove("hidden");
});

document.getElementById("cancelEdit").addEventListener("click", () => editForm.classList.add("hidden"));

editForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    const raised = isRaised();
    try {
        render(await api("/api/plots/" + encodeURIComponent(current.plot.plotCode), {
            method: "PUT",
            body: {
                location: document.getElementById("editLocation").value,
                area: numberOrNull("editArea"),
                textureCode: raised ? null : document.getElementById("editTexture").value,
                ph: raised ? null : numberOrNull("editPh"),
                materialCode: raised ? document.getElementById("editMaterial").value : null,
                height: raised ? numberOrNull("editHeight") : null,
                revNo: current.plot.revNo,
            },
        }));
        editForm.classList.add("hidden");
        showNotice(messages, "ok", "Plot updated.");
    } catch (e) {
        showError(messages, e, () => {
            clearMessages(messages);
            editForm.classList.add("hidden");
            loadPlot();
        });
    }
});

document.getElementById("openDelete").addEventListener("click", () => {
    document.getElementById("deleteTitle").textContent = "Delete plot " + current.plot.plotCode + "?";
    deleteDialog.showModal();
});

document.getElementById("cancelDelete").addEventListener("click", () => deleteDialog.close());

document.getElementById("confirmDelete").addEventListener("click", async () => {
    deleteDialog.close();
    try {
        await api("/api/plots/" + encodeURIComponent(current.plot.plotCode), { method: "DELETE" });
        location.href = "plots.html";
    } catch (e) {
        showError(messages, e);
    }
});

// Runs after the other plot scripts have registered their onPlotLoaded handlers.
document.addEventListener("DOMContentLoaded", loadPlot);
