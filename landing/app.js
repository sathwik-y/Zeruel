// Zeruel landing — progressive scroll reveals. No dependencies, no network.
(function () {
  "use strict";

  var reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  var revealables = Array.prototype.slice.call(document.querySelectorAll(".reveal"));

  // If motion is reduced or IntersectionObserver is missing, just show everything.
  if (reduceMotion || !("IntersectionObserver" in window)) {
    revealables.forEach(function (el) { el.classList.add("is-visible"); });
    return;
  }

  var observer = new IntersectionObserver(
    function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    },
    { threshold: 0.12, rootMargin: "0px 0px -8% 0px" }
  );

  // Stagger siblings within the same parent so groups cascade in.
  var lastParent = null;
  var index = 0;
  revealables.forEach(function (el) {
    if (el.parentElement !== lastParent) { lastParent = el.parentElement; index = 0; }
    el.style.transitionDelay = Math.min(index * 70, 350) + "ms";
    index += 1;
    observer.observe(el);
  });
})();
