// GazePlay 2 — petits effets du site, sans dépendance. Le site reste complet sans JavaScript.
(function () {
  "use strict";
  document.documentElement.classList.remove("no-js");

  var reduce = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // Les pastilles des titres se remplissent quand la section apparaît, comme une jauge de fixation.
  var sections = document.querySelectorAll("[data-seen]");
  if ("IntersectionObserver" in window && !reduce) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (e) {
        if (e.isIntersecting) {
          e.target.classList.add("is-seen");
          io.unobserve(e.target);
        }
      });
    }, { threshold: 0.25 });
    sections.forEach(function (s) { io.observe(s); });
  } else {
    sections.forEach(function (s) { s.classList.add("is-seen"); });
  }

  // L'aire de jeu : poser le pointeur (souris, doigt ou regard) sur une bulle et attendre.
  var field = document.querySelector(".playground");
  if (!field) return;

  // Couleurs de la charte GazePlay (lettres du logo), en décor.
  var colours = ["#ec0054", "#006de3", "#fff700", "#0bbe03"];
  var DWELL = 900;
  var count = 6; // une bulle par emplacement

  function rand(min, max) { return min + Math.random() * (max - min); }

  // Emplacements fixes (en %), un par bulle, pour que les bulles ne se chevauchent pas.
  var slots = [[24, 20], [72, 17], [47, 40], [21, 60], [76, 52], [52, 64]];

  function place(b) {
    var size = Math.round(Math.min(96, field.clientWidth * rand(0.15, 0.2)) || 72);
    var slot = slots[Number(b.dataset.slot) % slots.length];
    b.style.setProperty("--s", size + "px");
    b.style.left = slot[0] + rand(-5, 5) + "%";
    b.style.top = slot[1] + rand(-4, 4) + "%";
    b.style.setProperty("--c", colours[Math.floor(Math.random() * colours.length)]);
    b.style.setProperty("--mx", Math.round(rand(-18, 18)) + "px");
    b.style.setProperty("--my", Math.round(rand(-22, 22)) + "px");
    b.style.setProperty("--t", rand(5, 9).toFixed(1) + "s");
  }

  function sparks(b) {
    if (reduce) return;
    var c = b.style.getPropertyValue("--c");
    for (var i = 0; i < 10; i++) {
      var s = document.createElement("span");
      var a = (Math.PI * 2 * i) / 10;
      var d = rand(50, 80);
      s.className = "spark";
      s.style.left = b.style.left;
      s.style.top = b.style.top;
      s.style.setProperty("--c", c);
      s.style.setProperty("--dx", Math.round(Math.cos(a) * d) + "px");
      s.style.setProperty("--dy", Math.round(Math.sin(a) * d) + "px");
      field.appendChild(s);
      s.addEventListener("animationend", function () { this.remove(); });
    }
  }

  function makeBubble(index) {
    var b = document.createElement("span");
    b.className = "bubble";
    b.dataset.slot = String(index);
    place(b);
    var timer = null;

    function look() {
      if (b.classList.contains("is-popped") || timer) return;
      b.classList.add("is-looked");
      timer = window.setTimeout(pop, DWELL);
    }
    function away() {
      window.clearTimeout(timer);
      timer = null;
      b.classList.remove("is-looked");
    }
    function pop() {
      timer = null;
      b.classList.remove("is-looked");
      b.classList.add("is-popped");
      sparks(b);
      window.setTimeout(function () {
        place(b);
        b.classList.remove("is-popped");
      }, 1400);
    }

    b.addEventListener("pointerenter", look);
    b.addEventListener("pointerdown", look);
    b.addEventListener("pointerleave", away);
    b.addEventListener("pointercancel", away);
    return b;
  }

  for (var i = 0; i < count; i++) {
    field.insertBefore(makeBubble(i), field.firstChild);
  }
})();

// Filtres de la grille des jeux par thématique (sans JavaScript, tous les jeux restent visibles et les filtres sont masqués).
(function () {
  "use strict";
  var box = document.querySelector(".game-filters");
  var grid = document.querySelector(".games");
  if (!box || !grid) return;
  var buttons = box.querySelectorAll("button[data-filter]");
  var count = box.querySelector(".filter-count");
  var cards = grid.querySelectorAll(".game");
  box.hidden = false;

  function apply(filter) {
    var shown = 0;
    cards.forEach(function (card) {
      var cats = (card.getAttribute("data-categories") || "").split(" ");
      var visible = filter === "all" || cats.indexOf(filter) !== -1;
      card.hidden = !visible;
      if (visible) shown++;
    });
    buttons.forEach(function (b) {
      b.setAttribute("aria-pressed", b.getAttribute("data-filter") === filter ? "true" : "false");
    });
    if (count) {
      var tpl = count.getAttribute(shown === 1 ? "data-one" : "data-other") || "{n}";
      count.textContent = tpl.replace("{n}", String(shown));
    }
  }

  var group = box.querySelector(".filter-group");
  var reduce = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // indice visuel : bords estompés quand d'autres filtres sont hors de la vue
  function edges() {
    if (!group) return;
    var max = group.scrollWidth - group.clientWidth;
    group.classList.toggle("more-left", group.scrollLeft > 4);
    group.classList.toggle("more-right", group.scrollLeft < max - 4);
  }

  // amène un bouton dans la partie visible de la rangée (horizontalement seulement)
  function reveal(b, smooth) {
    if (!group) return;
    var g = group.getBoundingClientRect();
    var r = b.getBoundingClientRect();
    var delta = 0;
    if (r.left < g.left + 60) delta = r.left - g.left - 60;
    else if (r.right > g.right - 60) delta = r.right - g.right + 60;
    if (delta !== 0) {
      if (group.scrollBy) group.scrollBy({ left: delta, behavior: smooth ? "smooth" : "auto" });
      else group.scrollLeft += delta;
    }
  }

  buttons.forEach(function (b) {
    b.addEventListener("click", function () {
      apply(b.getAttribute("data-filter"));
      reveal(b, !reduce);
    });
    b.addEventListener("focus", function () {
      reveal(b, false);
    });
  });

  if (group) {
    group.addEventListener("scroll", edges, { passive: true });
    window.addEventListener("resize", edges);
    edges();
  }
})();
