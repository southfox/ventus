const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const vm = require("node:vm");

const publicDirectory = path.resolve(__dirname, "../../public");
const cities = fs.readFileSync(path.join(publicDirectory, "cities.js"), "utf8");
const forecast = fs.readFileSync(path.join(publicDirectory, "forecast/forecast.js"), "utf8");
const translations = fs.readFileSync(path.join(publicDirectory, "i18n-strings.js"), "utf8");

function openForecast(target, translations = {}) {
  const element = () => ({ textContent: "", removed: false, remove() { this.removed = true; } });
  const elements = Object.fromEntries(["spot-title", "spot-region", "windguru-link", "lede", "app-clip"].map((id) => [id, element()]));
  const document = {
    title: "Spot forecast — Ventus",
    getElementById(id) { return elements[id] || null; },
    querySelector(selector) { return selector === ".lede" ? elements.lede : elements["app-clip"]; }
  };
  const context = vm.createContext({
    location: new URL(target, "https://ventus.ar"), document, URLSearchParams,
    ventusTranslate: (text) => translations[text] || text
  });
  vm.runInContext(cities + "\n" + forecast, context);
  return { elements, document };
}

test("every city slug opens its own location and external Windguru link", () => {
  const catalog = vm.runInNewContext(cities + "; VENTUS_CITIES.map(city => ({ ...city, path: ventusCityPath(city) }))");
  for (const city of catalog) {
    assert.equal(city.path, "/forecast/" + city.id + "/");
    const { elements, document } = openForecast(city.path);
    assert.equal(elements["spot-title"].textContent, city.name);
    assert.equal(elements["spot-region"].textContent, city.region);
    assert.equal(document.title, city.name + " forecast — Ventus");
    assert.equal(elements["windguru-link"].href, "https://www.windguru.cz/" + city.windguru);
  }
});

test("the base route defaults to Bariloche and a city query selects its location", () => {
  assert.equal(openForecast("/forecast/").elements["spot-title"].textContent, "Bariloche");
  assert.equal(openForecast("/forecast/?city=tarifa").elements["spot-title"].textContent, "Tarifa");
});

test("coordinate links show the requested point without an external spot link", () => {
  const { elements, document } = openForecast("/forecast/?lat=-38.0055&lon=-57.5426");
  assert.equal(elements["spot-title"].textContent, "-38.0055, -57.5426");
  assert.equal(document.title, "-38.0055, -57.5426 forecast — Ventus");
  assert.equal(elements["windguru-link"].removed, true);
  assert.equal(elements["app-clip"].removed, false);
  assert.equal(openForecast("/forecast/?lat=0&lon=0").elements["spot-title"].textContent, "0.0000, 0.0000");
  assert.equal(openForecast("/forecast/?lat=90&lon=-180").elements["spot-title"].textContent, "90.0000, -180.0000");
});

test("unsupported links show an error without substituting another location", () => {
  for (const target of ["/forecast/43/", "/forecast/43-tarifa/", "/forecast/bariloche-dina-huapi/", "/forecast/unknown/", "/forecast/?city=unknown", "/forecast/?city=", "/forecast/tarifa/extra/"]) {
    const { elements, document } = openForecast(target);
    assert.equal(elements["spot-title"].textContent, "Page not found", target);
    assert.equal(document.title, "Page not found — Ventus", target);
    assert.equal(elements["windguru-link"].removed, true, target);
    assert.equal(elements["app-clip"].removed, true, target);
  }
});

test("invalid or incomplete coordinates cannot open a different location", () => {
  for (const query of ["lat=12abc&lon=20", "lat=&lon=20", "lat=10", "lon=20", "lat=91&lon=20", "lat=10&lon=181", "lat=NaN&lon=20", "lat=Infinity&lon=20", "lat=0x10&lon=20"]) {
    const { elements } = openForecast("/forecast/?" + query);
    assert.equal(elements["spot-title"].textContent, "Page not found", query);
    assert.equal(elements["windguru-link"].removed, true, query);
  }
});

test("a city path takes priority over coordinate query parameters", () => {
  assert.equal(openForecast("/forecast/tarifa/?lat=10&lon=20").elements["spot-title"].textContent, "Tarifa");
});

test("invalid links use the existing localized error messages", () => {
  const catalogs = vm.runInNewContext(translations + "; VENTUS_I18N");
  for (const { strings } of Object.values(catalogs)) {
    const { elements, document } = openForecast("/forecast/unknown/", strings);
    assert.ok(strings["Page not found"]);
    assert.ok(strings["Page not found — Ventus"]);
    assert.ok(strings["This page doesn't exist. It may have moved, or the link may be mistyped."]);
    assert.equal(elements["spot-title"].textContent, strings["Page not found"]);
    assert.equal(document.title, strings["Page not found — Ventus"]);
    assert.equal(elements.lede.textContent, strings["This page doesn't exist. It may have moved, or the link may be mistyped."]);
  }
});
