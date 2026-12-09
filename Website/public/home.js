const cityForm = document.getElementById("city-form");
if (cityForm) {
  ventusFillCitySelect(cityForm.querySelector("select"), "bariloche");
  ventusConnectCityPicker(cityForm);
}
