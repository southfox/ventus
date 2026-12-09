const params = new URLSearchParams(location.search);
const latitude = Number.parseFloat(params.get("lat"));
const longitude = Number.parseFloat(params.get("lon"));
const isPoint = Number.isFinite(latitude) && Number.isFinite(longitude) && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
const segment = (location.pathname.split("/").filter(Boolean)[1] || params.get("city") || "").toLowerCase();
const city = isPoint ? null : ventusCityById(segment) || ventusCityById("bariloche");
const translate = typeof ventusTranslate === "function" ? ventusTranslate : (text) => text;
const windguru = document.getElementById("windguru-link");

if (city) {
  document.getElementById("spot-title").textContent = city.name;
  document.getElementById("spot-region").textContent = typeof ventusRegion === "function" ? ventusRegion(city.region) : city.region;
  document.title = translate("{city} forecast — Ventus").replace("{city}", city.name);
  windguru.href = "https://www.windguru.cz/" + city.windguru;
} else {
  const label = latitude.toFixed(4) + ", " + longitude.toFixed(4);
  document.getElementById("spot-title").textContent = label;
  document.title = translate("{city} forecast — Ventus").replace("{city}", label);
  windguru.remove();
}

const cityForm = document.getElementById("city-form");
if (cityForm) {
  ventusFillCitySelect(cityForm.querySelector("select"), city ? city.id : "bariloche");
  ventusConnectCityPicker(cityForm);
}
