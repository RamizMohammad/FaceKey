/*
 * FaceKey tick ring, in motion.
 * The 72 ticks turn slowly in 3D, like the orbiting spiral in the reference:
 * the ring is tilted away from the viewer and spins around its own centre,
 * so ticks at the back fade and shrink and ticks at the front come forward.
 * Without JavaScript, or when the device asks for reduced motion, the flat
 * ring in the page stays as it is. Runs only on this page; makes no requests.
 */
(function () {
  "use strict";

  var svg = document.querySelector(".ring");
  if (!svg || !window.requestAnimationFrame) return;

  var lines = Array.prototype.slice.call(svg.querySelectorAll("line"));
  var n = lines.length;
  if (!n) return;

  var btn = document.querySelector(".motion-toggle");
  var reduce = window.matchMedia ? window.matchMedia("(prefers-reduced-motion: reduce)") : null;

  var C = 170;          // centre of the 340-unit box
  var R1 = 137;         // inner end of each tick
  var R2 = 150;         // outer end of each tick
  var SW = 3.3;         // stroke width of the flat ring
  var FOCAL = 620;      // perspective distance
  var SPIN_MS = 48000;  // one full turn
  var TILT_MS = 15000;  // one tilt cycle
  var SWAY_MS = 23000;  // one sideways sway cycle
  var STEP = 360 / n;

  // Keep the flat ring so it can be put back.
  var flat = lines.map(function (l) {
    return {
      x1: l.getAttribute("x1"), y1: l.getAttribute("y1"),
      x2: l.getAttribute("x2"), y2: l.getAttribute("y2")
    };
  });

  var userPaused = false;
  var onScreen = true;
  var raf = 0;
  var start = 0;
  var elapsed = 0;

  function rad(d) { return d * Math.PI / 180; }

  function project(r, a, cosT, sinT, cosY, sinY) {
    var x = r * Math.cos(a);
    var y = r * Math.sin(a);
    // tilt about the horizontal axis: the top goes back, the bottom comes forward
    var y2 = y * cosT;
    var z2 = y * sinT;
    // sway about the vertical axis
    var x3 = x * cosY + z2 * sinY;
    var z3 = -x * sinY + z2 * cosY;
    var s = FOCAL / (FOCAL - z3);
    return { x: C + x3 * s, y: C + y2 * s, z: z3, s: s };
  }

  function draw(t) {
    var spin = (t / SPIN_MS) * 360;
    var tilt = rad(48 + 9 * Math.sin((t / TILT_MS) * 2 * Math.PI));
    var sway = rad(12 * Math.sin((t / SWAY_MS) * 2 * Math.PI));
    var cosT = Math.cos(tilt), sinT = Math.sin(tilt);
    var cosY = Math.cos(sway), sinY = Math.sin(sway);

    for (var i = 0; i < n; i++) {
      var a = rad(i * STEP - 90 + spin);
      var p1 = project(R1, a, cosT, sinT, cosY, sinY);
      var p2 = project(R2, a, cosT, sinT, cosY, sinY);
      var depth = ((p1.z + p2.z) / 2) / R2;          // -1 back .. 1 front
      var near = (depth + 1) / 2;                      // 0 back .. 1 front
      var l = lines[i];
      l.setAttribute("x1", p1.x.toFixed(2));
      l.setAttribute("y1", p1.y.toFixed(2));
      l.setAttribute("x2", p2.x.toFixed(2));
      l.setAttribute("y2", p2.y.toFixed(2));
      l.style.strokeWidth = (SW * 1.25 * (p1.s + p2.s) / 2).toFixed(2);
      l.style.opacity = (0.22 + 0.78 * near).toFixed(3);
    }
  }

  function restoreFlat() {
    for (var i = 0; i < n; i++) {
      var l = lines[i], f = flat[i];
      l.setAttribute("x1", f.x1);
      l.setAttribute("y1", f.y1);
      l.setAttribute("x2", f.x2);
      l.setAttribute("y2", f.y2);
      l.style.strokeWidth = "";
      l.style.opacity = "";
    }
  }

  function frame(now) {
    if (!start) start = now - elapsed;
    elapsed = now - start;
    draw(elapsed);
    raf = window.requestAnimationFrame(frame);
  }

  function stop() {
    if (raf) window.cancelAnimationFrame(raf);
    raf = 0;
    start = 0;
  }

  function update() {
    var reduced = reduce && reduce.matches;
    if (btn) btn.hidden = reduced;
    if (reduced) {
      stop();
      elapsed = 0;
      restoreFlat();
      return;
    }
    if (userPaused || !onScreen) {
      stop();
      if (userPaused) draw(elapsed);
      return;
    }
    if (!raf) raf = window.requestAnimationFrame(frame);
  }

  if (btn) {
    btn.addEventListener("click", function () {
      userPaused = !userPaused;
      btn.textContent = userPaused ? "Play motion" : "Pause motion";
      update();
    });
  }

  if (reduce) {
    if (reduce.addEventListener) reduce.addEventListener("change", update);
    else if (reduce.addListener) reduce.addListener(update);
  }

  if ("IntersectionObserver" in window) {
    new IntersectionObserver(function (entries) {
      onScreen = entries[0].isIntersecting;
      update();
    }).observe(svg);
  }

  update();
})();
