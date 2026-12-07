const cityForm = document.getElementById("city-form");
if (cityForm) {
  ventusFillCitySelect(cityForm.querySelector("select"), 64141);
  ventusConnectCityPicker(cityForm);
}
