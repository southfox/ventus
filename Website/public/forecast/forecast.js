const query = new URLSearchParams(location.search).get("spot");
if (query && /^\d{1,9}$/.test(query)) {
  const known = ventusCityById(query);
  location.replace(known ? ventusCityPath(known) : "/forecast/" + query + "/");
}

const segment = location.pathname.split("/").filter(Boolean)[1] || "";
const match = segment.match(/^(\d{1,9})(?:-|$)/);
const spotId = match ? match[1] : "64141";
const city = ventusCityById(spotId);

document.getElementById("windguru-link").href = "https://www.windguru.cz/" + spotId;
if (city) {
  document.getElementById("spot-title").textContent = city.name;
  const translate = typeof ventusTranslate === "function" ? ventusTranslate : (text) => text;
  document.getElementById("spot-region").textContent = typeof ventusRegion === "function" ? ventusRegion(city.region) : city.region;
  document.title = translate("{city} forecast — Ventus").replace("{city}", city.name);
} else if (match) {
  document.getElementById("spot-id").textContent = spotId;
}

const cityForm = document.getElementById("city-form");
if (cityForm) {
  ventusFillCitySelect(cityForm.querySelector("select"), city ? city.id : 64141);
  ventusConnectCityPicker(cityForm);
}
