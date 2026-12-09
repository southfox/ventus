const VENTUS_CITIES = [
  { region: "Argentina", id: "bariloche", name: "Bariloche", latitude: -41.1281, longitude: -71.348, windguru: 64141 },
  { region: "Argentina", id: "buenos-aires", name: "Buenos Aires", latitude: -34.6132, longitude: -58.3772, windguru: 261 },
  { region: "United States", id: "new-york", name: "New York", latitude: 40.7128, longitude: -74.006, windguru: 98698 },
  { region: "United States", id: "san-francisco", name: "San Francisco", latitude: 37.7749, longitude: -122.4194, windguru: 75401 },
  { region: "United States", id: "miami-beach", name: "Miami Beach", latitude: 25.7907, longitude: -80.1301, windguru: 229 },
  { region: "Germany", id: "berlin", name: "Berlin", latitude: 52.5244, longitude: 13.4105, windguru: 130534 },
  { region: "Germany", id: "hamburg", name: "Hamburg", latitude: 53.5507, longitude: 9.993, windguru: 171348 },
  { region: "Spain", id: "madrid", name: "Madrid", latitude: 40.4168, longitude: -3.7038, windguru: 3619 },
  { region: "Spain", id: "barcelona", name: "Barcelona", latitude: 41.3888, longitude: 2.159, windguru: 48887 },
  { region: "Spain", id: "tarifa", name: "Tarifa", latitude: 36.0139, longitude: -5.607, windguru: 43 },
  { region: "Brazil", id: "rio-de-janeiro", name: "Rio de Janeiro", latitude: -22.9064, longitude: -43.1822, windguru: 263 },
  { region: "Brazil", id: "sao-paulo", name: "São Paulo", latitude: -23.5505, longitude: -46.6333, windguru: 434 },
  { region: "France", id: "paris", name: "Paris", latitude: 48.8566, longitude: 2.3522, windguru: 519 },
  { region: "France", id: "marseille", name: "Marseille", latitude: 43.297, longitude: 5.3811, windguru: 9355 },
  { region: "Portugal", id: "lisbon", name: "Lisbon", latitude: 38.7223, longitude: -9.1393, windguru: 181561 },
  { region: "Portugal", id: "porto", name: "Porto", latitude: 41.1579, longitude: -8.6291, windguru: 4167 },
  { region: "Asia", id: "tokyo", name: "Tokyo", latitude: 35.6895, longitude: 139.6917, windguru: 298527 },
  { region: "Asia", id: "hong-kong", name: "Hong Kong", latitude: 22.2783, longitude: 114.1747, windguru: 4900 },
  { region: "Asia", id: "singapore", name: "Singapore", latitude: 1.2897, longitude: 103.8501, windguru: 312 },
  { region: "Africa", id: "cape-town", name: "Cape Town", latitude: -33.9258, longitude: 18.4232, windguru: 91 },
  { region: "Africa", id: "hurghada", name: "Hurghada", latitude: 27.2574, longitude: 33.8129, windguru: 13 },
  { region: "Oceania", id: "sydney", name: "Sydney", latitude: -33.8679, longitude: 151.2073, windguru: 221 },
  { region: "Oceania", id: "auckland", name: "Auckland", latitude: -36.8485, longitude: 174.7635, windguru: 25747 }
];

function ventusCityPath(city) {
  return "/forecast/" + city.id + "/";
}

function ventusCityById(id) {
  return VENTUS_CITIES.find((city) => city.id === String(id).toLowerCase());
}

function ventusFillCitySelect(select, selectedId) {
  const groups = new Map();
  for (const city of VENTUS_CITIES) {
    if (!groups.has(city.region)) {
      const group = document.createElement("optgroup");
      group.label = typeof ventusRegion === "function" ? ventusRegion(city.region) : city.region;
      groups.set(city.region, group);
      select.append(group);
    }
    const option = document.createElement("option");
    option.value = city.id;
    option.textContent = city.name;
    option.selected = city.id === selectedId;
    groups.get(city.region).append(option);
  }
}

function ventusConnectCityPicker(form) {
  const select = form.querySelector("select");
  const link = form.querySelector("a");
  const update = () => {
    const city = ventusCityById(select.value);
    if (city) link.href = ventusCityPath(city);
  };
  select.addEventListener("change", update);
  form.addEventListener("submit", (event) => {
    event.preventDefault();
    update();
    location.assign(link.href);
  });
  update();
}
