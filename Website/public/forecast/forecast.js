const segment = location.pathname.split("/").filter(Boolean)[1] || "";
const match = segment.match(/^(\d{1,9})(?:-|$)/);
if (match) {
  document.getElementById("spot-id").textContent = match[1];
  document.getElementById("windguru-link").href = "https://www.windguru.cz/" + match[1];
}
