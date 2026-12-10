(() => {
  const SUPPORTED = ["en", "de", "es", "fr", "pt-BR"];
  const DIRECTORIES = { en: "", de: "de/", es: "es/", fr: "fr/", "pt-BR": "pt-br/" };
  const KEY = "ventus.language";
  const catalogs = typeof VENTUS_I18N === "undefined" ? {} : VENTUS_I18N;
  const stored = () => {
    try { return localStorage.getItem(KEY); } catch { return null; }
  };
  const store = (language) => {
    try { localStorage.setItem(KEY, language); } catch {}
  };
  const browserLanguage = () => {
    for (const tag of navigator.languages || [navigator.language || ""]) {
      const lower = String(tag).toLowerCase();
      if (lower.startsWith("pt")) return "pt-BR";
      const base = lower.split("-")[0];
      if (SUPPORTED.includes(base)) return base;
    }
    return "en";
  };
  const links = [...document.querySelectorAll(".languages a[data-lang]")];
  const dynamic = links.some((link) => link.getAttribute("href") === "#");
  const saved = stored();

  if (!dynamic && location.pathname === "/" && !saved) {
    const preferred = browserLanguage();
    if (preferred !== "en") {
      location.replace("/" + DIRECTORIES[preferred] + location.hash);
      return;
    }
  }

  const language = dynamic ? (SUPPORTED.includes(saved) ? saved : browserLanguage()) : document.documentElement.lang;
  if (!dynamic) store(language);
  const catalog = catalogs[language] || { strings: {}, regions: {} };
  window.ventusTranslate = (text) => catalog.strings[text] || text;
  window.ventusRegion = (region) => catalog.regions[region] || region;

  for (const link of links) {
    link.addEventListener("click", (event) => {
      store(link.dataset.lang);
      if (dynamic) {
        event.preventDefault();
        location.reload();
      }
    });
  }

  if (!dynamic || language === "en") {
    if (dynamic) links.find((link) => link.dataset.lang === "en")?.setAttribute("aria-current", "true");
    return;
  }
  document.documentElement.lang = language;
  const localLinks = { "/": "", "/about/": "about/", "/support/": "support/", "/privacy/": "privacy/", "/#download": "#download" };
  for (const anchor of document.querySelectorAll("a[href]:not([hreflang])")) {
    const target = localLinks[anchor.getAttribute("href")];
    if (target !== undefined) anchor.setAttribute("href", "/" + DIRECTORIES[language] + target);
  }
  links.find((link) => link.dataset.lang === language)?.setAttribute("aria-current", "true");
  const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  const nodes = [];
  while (walker.nextNode()) nodes.push(walker.currentNode);
  for (const node of nodes) {
    const key = node.nodeValue.replace(/\s+/g, " ").trim();
    if (key && catalog.strings[key]) node.nodeValue = node.nodeValue.replace(node.nodeValue.trim(), catalog.strings[key]);
  }
  for (const element of document.querySelectorAll("[alt], [title], [aria-label], meta[name='description'][content]")) {
    for (const name of ["alt", "title", "aria-label", "content"]) {
      const value = element.getAttribute(name);
      if (value && catalog.strings[value]) element.setAttribute(name, catalog.strings[value]);
    }
  }
  document.title = window.ventusTranslate(document.title);
})();
