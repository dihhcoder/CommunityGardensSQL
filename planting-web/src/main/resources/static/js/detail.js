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
}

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
