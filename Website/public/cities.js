const VENTUS_CITIES = [
  { region: "Argentina", id: 64141, name: "Bariloche" },
  { region: "Argentina", id: 261, name: "Buenos Aires" },
  { region: "United States", id: 98698, name: "New York (Gilgo Beach)" },
  { region: "United States", id: 75401, name: "San Francisco" },
  { region: "United States", id: 229, name: "Miami Beach" },
  { region: "Germany", id: 130534, name: "Berlin" },
  { region: "Germany", id: 171348, name: "Hamburg" },
  { region: "Spain", id: 3619, name: "Madrid (Valmayor)" },
  { region: "Spain", id: 48887, name: "Barcelona" },
  { region: "Spain", id: 43, name: "Tarifa" },
  { region: "Brazil", id: 263, name: "Rio de Janeiro" },
  { region: "Brazil", id: 434, name: "São Paulo (Guarapiranga)" },
  { region: "France", id: 519, name: "Paris (Île-de-France)" },
  { region: "France", id: 9355, name: "Marseille" },
  { region: "Portugal", id: 181561, name: "Lisbon (Belém)" },
  { region: "Portugal", id: 4167, name: "Porto (Matosinhos)" },
  { region: "Asia", id: 298527, name: "Tokyo" },
  { region: "Asia", id: 4900, name: "Hong Kong" },
  { region: "Asia", id: 312, name: "Singapore" },
  { region: "Africa", id: 91, name: "Cape Town" },
  { region: "Africa", id: 13, name: "Hurghada" },
  { region: "Oceania", id: 221, name: "Sydney" },
  { region: "Oceania", id: 25747, name: "Auckland" }
];

function ventusCitySlug(city) {
  return city.name.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
}

function ventusCityPath(city) {
  return "/forecast/" + city.id + "-" + ventusCitySlug(city) + "/";
}

function ventusCityById(id) {
  return VENTUS_CITIES.find((city) => String(city.id) === String(id));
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
    option.value = String(city.id);
    option.textContent = city.name;
    option.selected = String(city.id) === String(selectedId);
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
