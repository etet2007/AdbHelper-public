const preferenceKey = "adbhelper-language";
const languageSwitch = document.querySelector(".language-switch");
const languageButtons = languageSwitch.querySelectorAll("button");

const translations = Array.from(
  document.querySelectorAll("[data-en], [data-en-content], [data-en-aria-label], [data-en-alt], [data-en-href]"),
  (element) => {
    const fields = ["content", "aria-label", "alt", "href"]
      .filter((name) => element.hasAttribute(`data-en-${name}`))
      .map((name) => ({
        chinese: element.getAttribute(name),
        english: element.getAttribute(`data-en-${name}`),
        write: (value) => element.setAttribute(name, value),
      }));

    if (element.hasAttribute("data-en")) {
      fields.push({
        chinese: element.textContent,
        english: element.dataset.en,
        write: (value) => { element.textContent = value; },
      });
    }

    return fields;
  },
).flat();

function setLanguage(language) {
  document.documentElement.lang = language;
  for (const { chinese, english, write } of translations) {
    write(language === "en" ? english : chinese);
  }
  for (const button of languageButtons) {
    button.setAttribute("aria-pressed", String(button.dataset.language === language));
  }
}

for (const button of languageButtons) {
  button.addEventListener("click", () => {
    const { language } = button.dataset;
    setLanguage(language);
    try {
      localStorage.setItem(preferenceKey, language);
    } catch {
      // Switching remains available when browser storage is disabled.
    }
  });
}

try {
  if (localStorage.getItem(preferenceKey) === "en") setLanguage("en");
} catch {
  // Keep the initial Chinese content when browser storage is unavailable.
}
languageSwitch.hidden = false;
