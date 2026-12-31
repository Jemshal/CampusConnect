"use strict";

const menu = document.querySelector(".menu-toggle");
const navigation = document.querySelector("#main-nav");
const mobile = window.matchMedia("(max-width: 760px)");

if (menu && navigation) {
    const updateMenu = () => {
        menu.hidden = !mobile.matches;
        menu.setAttribute("aria-expanded", "false");
        navigation.hidden = mobile.matches;
    };
    updateMenu();
    mobile.addEventListener("change", updateMenu);
    menu.addEventListener("click", () => {
        navigation.hidden = !navigation.hidden;
        menu.setAttribute("aria-expanded", String(!navigation.hidden));
    });
}

document.querySelectorAll(".sidebar nav a").forEach(link => {
    if (link.pathname === window.location.pathname) link.setAttribute("aria-current", "page");
});

document.addEventListener("submit", event => {
    const form = event.target;
    const confirmation = event.submitter?.dataset.confirm ?? form.dataset.confirm;
    if (confirmation && !window.confirm(confirmation)) {
        event.preventDefault();
        return;
    }
    if (form.method.toLowerCase() === "post" && event.submitter) {
        const button = event.submitter;
        if (button.getAttribute("aria-disabled") === "true") {
            event.preventDefault();
            return;
        }
        button.setAttribute("aria-disabled", "true");
        button.setAttribute("aria-busy", "true");
    }
});

window.addEventListener("pageshow", () => {
    document.querySelectorAll('button[aria-busy="true"]').forEach(button => {
        button.removeAttribute("aria-busy");
        button.removeAttribute("aria-disabled");
    });
});
