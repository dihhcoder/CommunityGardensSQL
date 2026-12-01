// New plot (Member 2). The plot code is assigned on save, as in the console app.

const form = document.getElementById("form");
const messages = document.getElementById("messages");
const typeSelect = document.getElementById("typeCode");

function showTypeFields() {
    document.getElementById("groundFields").classList.toggle("hidden", typeSelect.value !== "GND");
    document.getElementById("raisedFields").classList.toggle("hidden", typeSelect.value !== "RSD");
}

function number(id) {
    const v = document.getElementById(id).value;
    return v === "" ? null : Number(v);
}

typeSelect.addEventListener("change", showTypeFields);

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    const ground = typeSelect.value === "GND";
    try {
        const saved = await api("/api/plots", {
            method: "POST",
            body: {
                location: document.getElementById("location").value,
                area: number("area"),
                typeCode: typeSelect.value,
                textureCode: ground ? document.getElementById("textureCode").value : null,
                ph: ground ? number("ph") : null,
                materialCode: ground ? null : document.getElementById("materialCode").value,
                height: ground ? null : number("height"),
            },
        });
        location.href = "plot.html?code=" + encodeURIComponent(saved.plot.plotCode);
    } catch (e) {
        showError(messages, e);
    }
});

(async function init() {
    try {
        const [types, textures, materials] = await Promise.all([
            loadLookup("plot-types"), loadLookup("textures"), loadLookup("materials")]);
        fillSelect(typeSelect, types, (t) => t.code, (t) => t.label, "Choose a type");
        fillSelect(document.getElementById("textureCode"), textures, (t) => t.code, (t) => t.label, "Choose a texture");
        fillSelect(document.getElementById("materialCode"), materials, (m) => m.code, (m) => m.label, "Choose a material");
    } catch (e) {
        showError(messages, e);
    }
})();
