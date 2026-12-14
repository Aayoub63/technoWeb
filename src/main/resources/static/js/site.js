// Petites améliorations progressives : la page fonctionne aussi sans JavaScript.
// Aucun script en ligne (la politique CSP l'interdit) : tout passe par ce fichier.
(function () {
    "use strict";

    // Demande une confirmation avant les actions irréversibles (formulaires data-confirmer).
    document.addEventListener("submit", function (evenement) {
        var question = evenement.target.getAttribute("data-confirmer");
        if (question && !window.confirm(question)) {
            evenement.preventDefault();
        }
    });

    // Menu repliable sur petit écran. Sans script, le bouton reste caché et le menu déplié.
    var boutonMenu = document.querySelector(".bouton-menu");
    var menu = document.getElementById("nav-principale");
    if (boutonMenu && menu) {
        boutonMenu.hidden = false;
        document.documentElement.classList.add("menu-repliable");
        boutonMenu.addEventListener("click", function () {
            var ouvert = boutonMenu.getAttribute("aria-expanded") === "true";
            boutonMenu.setAttribute("aria-expanded", String(!ouvert));
            menu.classList.toggle("ouvert", !ouvert);
        });
    }

    // Menu du compte (<details>) : se referme au clic à l'extérieur et avec Échap.
    var menuCompte = document.querySelector(".menu-compte");
    if (menuCompte) {
        document.addEventListener("click", function (evenement) {
            if (menuCompte.open && !menuCompte.contains(evenement.target)) {
                menuCompte.open = false;
            }
        });
        document.addEventListener("keydown", function (evenement) {
            if (evenement.key === "Escape" && menuCompte.open) {
                menuCompte.open = false;
                menuCompte.querySelector("summary").focus();
            }
        });
    }

    var entete = document.querySelector("meta[name=csrf-entete]");
    var jeton = document.querySelector("meta[name=csrf-jeton]");

    // Marque la conversation affichée comme lue par un PATCH explicite :
    // le GET de la page reste sans effet de bord, comme l'exige HTTP.
    var conversation = document.querySelector("[data-marquer-lu]");
    if (conversation && entete && jeton) {
        var entetes = {
            "Content-Type": "application/merge-patch+json",
            "Accept": "application/json"
        };
        entetes[entete.content] = jeton.content;
        fetch(conversation.getAttribute("data-marquer-lu"), {
            method: "PATCH",
            headers: entetes,
            credentials: "same-origin",
            body: JSON.stringify({ lu: true })
        });
    }

    // Une longue conversation s'ouvre sur le dernier message, sauf s'il faut lire une erreur en haut de page.
    var fil = document.querySelector(".fil");
    if (fil && fil.lastElementChild && !document.querySelector(".alerte.erreur") && !window.location.hash) {
        fil.lastElementChild.scrollIntoView({ block: "center" });
    }

    // Le bouton de favori passe en « Retirer » si l'annonce est déjà en favori (204), via l'API.
    var favori = document.querySelector("form[data-favori]");
    if (favori) {
        fetch(favori.getAttribute("data-favori"), {
            headers: { "Accept": "application/json" },
            credentials: "same-origin"
        }).then(function (reponse) {
            if (reponse.status === 204) {
                favori.querySelector("input[name=_method]").value = "delete";
                favori.querySelector("button").textContent = "★ Retirer des favoris";
            }
            return reponse.text(); // corps lu : la requête se termine aussitôt
        });
    }
})();
