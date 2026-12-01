// New batch page: eligible assignment picker plus batch details.

const form = document.getElementById("create");
const messages = document.getElementById("messages");
const plantDate = document.getElementById("plantDate");
const assignmentRows = document.getElementById("assignments");
const noAssignments = document.getElementById("noAssignments");
const submit = document.getElementById("submit");

let eligible = [];
let selected = null;

function period(a) {
    return esc(a.startDate) + " to " + (a.endDate ? esc(a.endDate) : blank("open-ended"));
}

function renderAssignments() {
    assignmentRows.innerHTML = eligible.map((a) => '<tr class="clickable' + (selected === a.assignCode ? " selected" : "")
        + '" data-code="' + esc(a.assignCode) + '">'
        + '<td><input type="radio" name="assignment" value="' + esc(a.assignCode) + '"'
        + (selected === a.assignCode ? " checked" : "") + "></td>"
        + "<td><strong>" + esc(a.assignCode) + "</strong></td>"
        + "<td>" + esc(a.householdLabel) + '<span class="sub">' + esc(a.householdCode) + "</span></td>"
        + "<td>" + esc(a.plotCode) + " · " + esc(a.plotType) + '<span class="sub">' + esc(a.plotLocation) + "</span></td>"
        + "<td>" + period(a) + "</td>"
        + '<td class="num">' + fmtArea(a.plotArea) + "</td>"
        + "</tr>").join("");

    if (eligible.length === 0) {
        noAssignments.textContent = plantDate.value
            ? "No assignment covers " + plantDate.value + " for these filters. A batch cannot be created until an eligible assignment exists."
            : "No assignments match these filters. A batch cannot be created until an eligible assignment exists.";
        noAssignments.classList.remove("hidden");
    } else {
        noAssignments.classList.add("hidden");
    }
    submit.disabled = eligible.length === 0;
    updateAreaHint();
}

function updateAreaHint() {
    const a = eligible.find((x) => x.assignCode === selected);
    document.getElementById("areaHint").textContent = a
        ? "Plot " + a.plotCode + " has " + Number(a.plotArea).toFixed(2) + " m² usable; batches growing at the same time must fit together."
        : "Must fit within the plot's free area.";
}

let timer = null;

function scheduleLoad() {
    clearTimeout(timer);
    timer = setTimeout(loadAssignments, 250);
}

async function loadAssignments() {
    try {
        eligible = await api("/api/assignments/eligible" + query({
            household: document.getElementById("household").value,
            plot: document.getElementById("plot").value,
            plantDate: plantDate.value,
        }));
        if (!eligible.some((a) => a.assignCode === selected)) {
            selected = eligible.length === 1 ? eligible[0].assignCode : null;
        }
        renderAssignments();
    } catch (e) {
        showError(messages, e);
    }
}

assignmentRows.addEventListener("click", (event) => {
    const row = event.target.closest("tr[data-code]");
    if (row) {
        selected = row.dataset.code;
        renderAssignments();
    }
});

["household", "plot"].forEach((id) => document.getElementById(id).addEventListener("input", scheduleLoad));
plantDate.addEventListener("change", loadAssignments);

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    if (!selected) {
        showNotice(messages, "error", "Choose the assignment this batch was planted under.");
        return;
    }
    const method = form.querySelector('input[name="method"]:checked');
    try {
        const saved = await api("/api/plantings", {
            method: "POST",
            body: {
                plantCode: document.getElementById("plantCode").value,
                assignCode: selected,
                cropCode: document.getElementById("cropCode").value,
                plantDate: plantDate.value || null,
                methodCode: method ? method.value : "",
                plantArea: document.getElementById("plantArea").value || null,
            },
        });
        location.href = "detail.html?code=" + encodeURIComponent(saved.planting.plantCode);
    } catch (e) {
        showError(messages, e);
    }
});

(async function init() {
    plantDate.max = todayIso();
    try {
        const [crops, methods] = await Promise.all([loadLookup("crops"), loadLookup("methods")]);
        fillSelect(document.getElementById("cropCode"), crops, (c) => c.code,
            (c) => c.code + " · " + c.name + " (" + c.variety + ")", "Choose a crop");
        document.getElementById("methods").innerHTML = methods.map((m) => '<label class="choice">'
            + '<input type="radio" name="method" value="' + esc(m.code) + '" required>'
            + "<span><strong>" + esc(m.label) + "</strong>"
            + '<span class="sub">' + esc(m.description) + ". " + esc(m.guide) + "</span></span>"
            + "</label>").join("");
    } catch (e) {
        showError(messages, e);
    }
    loadAssignments();
})();
