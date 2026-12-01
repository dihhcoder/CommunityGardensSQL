// Report 2: Plot Allocation Starts (Member 2).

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
        ["Minimum assignment starts", esc(report.minimumStarts)],
    ]);

    document.getElementById("rows").innerHTML = report.rows.map((r) => "<tr>"
        + "<td><strong>" + esc(r.plotCode) + "</strong></td>"
        + "<td>" + esc(r.plotLocation) + "</td>"
        + "<td>" + esc(r.plotType) + "</td>"
        + '<td class="num">' + esc(r.totalStarts) + "</td>"
        + '<td class="num">' + esc(r.distinctHouseholds) + "</td>"
        + "<td>" + fmtDate(r.earliestStart, "") + "</td>"
        + "<td>" + fmtDate(r.latestStart, "") + "</td>"
        + "</tr>").join("");

    const noRows = document.getElementById("noRows");
    noRows.textContent = report.message || "";
    noRows.classList.toggle("hidden", report.rows.length > 0);
    output.classList.remove("hidden");
}

async function run() {
    clearMessages(messages);
    const params = query(Object.fromEntries(new FormData(form)));
    // Keep the filters in the address bar so a report can be bookmarked or shared.
    history.replaceState(null, "", "report2.html" + params);
    try {
        render(await api("/api/reports/plot-allocation-starts" + params));
    } catch (e) {
        output.classList.add("hidden");
        showError(messages, e);
    }
}

form.addEventListener("submit", (event) => {
    event.preventDefault();
    run();
});

/** Restores filters from the URL; returns true when a period was given. */
function restoreFromUrl() {
    const params = new URLSearchParams(location.search);
    for (const [key, value] of params) {
        const input = form.elements.namedItem(key);
        if (input) input.value = value;
    }
    return params.has("from") && params.has("to");
}

(async function init() {
    const year = new Date().getFullYear();
    document.getElementById("from").value = year + "-01-01";
    document.getElementById("to").value = todayIso();
    try {
        // Member 2's query matches plot types by label.
        const types = await loadLookup("plot-types");
        fillSelect(document.getElementById("plotType"), types, (t) => t.label, (t) => t.label, "All plot types");
    } catch (e) {
        showError(messages, e);
        return;
    }
    if (restoreFromUrl()) {
        run();
    }
})();
