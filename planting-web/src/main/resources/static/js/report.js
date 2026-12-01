// Report 3: Crop Establishment Summary.

const form = document.getElementById("reportForm");
const messages = document.getElementById("messages");
const output = document.getElementById("output");

function facts(pairs) {
    return pairs.map(([label, value]) => "<dt>" + esc(label) + "</dt><dd>" + value + "</dd>").join("");
}

function render(report) {
    document.getElementById("reportTitle").textContent = report.title;
    const filters = Object.entries(report.filters).map(([k, v]) => esc(k) + ": " + esc(v)).join(" · ");
    document.getElementById("reportFacts").innerHTML = facts([
        ["Responsible member", esc(report.responsibleMember)],
        ["Period (inclusive)", esc(report.from) + " to " + esc(report.to)],
        ["Filters", filters],
        ["Minimum planted area", fmtArea(report.minimumArea)],
    ]);

    document.getElementById("rows").innerHTML = report.rows.map((r) => "<tr>"
        + "<td><strong>" + esc(r.cropCode) + "</strong></td>"
        + "<td>" + esc(r.cropName) + "</td>"
        + "<td>" + esc(r.variety) + "</td>"
        + "<td>" + esc(r.methodLabel) + "</td>"
        + '<td class="num">' + esc(r.batchCount) + "</td>"
        + '<td class="num">' + esc(r.distinctPlots) + "</td>"
        + '<td class="num">' + fmtArea(r.totalArea) + "</td>"
        + '<td class="num">' + fmtArea(r.averageArea) + "</td>"
        + "</tr>").join("");

    const noRows = document.getElementById("noRows");
    noRows.textContent = report.message || "";
    noRows.classList.toggle("hidden", report.rows.length > 0);
    output.classList.remove("hidden");
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    try {
        render(await api("/api/reports/crop-establishment" + query(Object.fromEntries(new FormData(form)))));
    } catch (e) {
        output.classList.add("hidden");
        showError(messages, e);
    }
});

(async function init() {
    const year = new Date().getFullYear();
    document.getElementById("from").value = year + "-01-01";
    document.getElementById("to").value = todayIso();
    try {
        const [crops, methods, types] = await Promise.all([
            loadLookup("crops"), loadLookup("methods"), loadLookup("plot-types")]);
        fillSelect(document.getElementById("crop"), crops, (c) => c.code,
            (c) => c.code + " · " + c.name + " (" + c.variety + ")", "All crops");
        fillSelect(document.getElementById("method"), methods, (m) => m.code, (m) => m.label, "All methods");
        fillSelect(document.getElementById("plotType"), types, (t) => t.code, (t) => t.label, "All plot types");
    } catch (e) {
        showError(messages, e);
    }
})();
