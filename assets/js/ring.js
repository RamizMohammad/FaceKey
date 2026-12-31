/*
 * FaceKey tick ring, in motion (Home only).
 * The 72 ticks orbit the phone in a slowly turning, tilted ring, after the
 * spiral in the reference video. Two copies of the ring are drawn: ticks on
 * the far side go in the copy behind the phone, ticks on the near side in the
 * copy in front of it. Without JavaScript, or when the device asks for reduced
 * motion, the flat ring behind the phone stays as it is. Makes no requests.
 */
(function () {
  "use strict";

  var stage = document.querySelector(".stage");
  if (!stage || !window.requestAnimationFrame) return;
  var back = stage.querySelector(".ring-back");
  var front = stage.querySelector(".ring-front");
  if (!back || !front) return;

  var backLines = Array.prototype.slice.call(back.querySelectorAll("line"));
  var frontLines = Array.prototype.slice.call(front.querySelectorAll("line"));
  var n = backLines.length;
  if (!n || frontLines.length !== n) return;

  var btn = stage.querySelector(".motion-toggle");
  var reduce = window.matchMedia ? window.matchMedia("(prefers-reduced-motion: reduce)") : null;

  var C = 170, R1 = 137, R2 = 150, SW = 3.3;
  var FOCAL = 620;
  var SPIN_MS = 48000, TILT_MS = 15000, SWAY_MS = 23000;
  var STEP = 360 / n;

  var flat = backLines.map(function (l) {
    return [l.getAttribute("x1"), l.getAttribute("y1"), l.getAttribute("x2"), l.getAttribute("y2")];
  });

  var userPaused = false, onScreen = true, raf = 0, start = 0, elapsed = 0;

  function rad(d) { return d * Math.PI / 180; }

  function project(r, a, cosT, sinT, cosY, sinY) {
    var x = r * Math.cos(a), y = r * Math.sin(a);
    var y2 = y * cosT, z2 = y * sinT;               // tilt: top back, bottom forward
    var x3 = x * cosY + z2 * sinY;                  // sway about the vertical axis
    var z3 = -x * sinY + z2 * cosY;
    var s = FOCAL / (FOCAL - z3);
    return { x: C + x3 * s, y: C + y2 * s, z: z3, s: s };
  }

  function setLine(l, p1, p2, w, o) {
    l.setAttribute("x1", p1.x.toFixed(2));
    l.setAttribute("y1", p1.y.toFixed(2));
    l.setAttribute("x2", p2.x.toFixed(2));
    l.setAttribute("y2", p2.y.toFixed(2));
    l.style.strokeWidth = w;
    l.style.opacity = o;
  }

  function draw(t) {
    var spin = (t / SPIN_MS) * 360;
    var tilt = rad(62 + 8 * Math.sin((t / TILT_MS) * 2 * Math.PI));
    var sway = rad(10 * Math.sin((t / SWAY_MS) * 2 * Math.PI));
    var cosT = Math.cos(tilt), sinT = Math.sin(tilt);
    var cosY = Math.cos(sway), sinY = Math.sin(sway);

    for (var i = 0; i < n; i++) {
      var a = rad(i * STEP - 90 + spin);
      var p1 = project(R1, a, cosT, sinT, cosY, sinY);
      var p2 = project(R2, a, cosT, sinT, cosY, sinY);
      var depth = ((p1.z + p2.z) / 2) / R2;   // -1 far .. 1 near
      var near = (depth + 1) / 2;
      var w = (SW * 1.3 * (p1.s + p2.s) / 2).toFixed(2);
      var o = (0.25 + 0.75 * near).toFixed(3);
      var isFront = depth > 0;
      setLine(backLines[i], p1, p2, w, isFront ? "0" : o);
      setLine(frontLines[i], p1, p2, w, isFront ? o : "0");
    }
  }

  function restoreFlat() {
    for (var i = 0; i < n; i++) {
      var l = backLines[i], f = flat[i];
      l.setAttribute("x1", f[0]); l.setAttribute("y1", f[1]);
      l.setAttribute("x2", f[2]); l.setAttribute("y2", f[3]);
      l.style.strokeWidth = ""; l.style.opacity = "";
    }
    stage.classList.remove("is-moving");
  }

  function frame(now) {
    if (!start) start = now - elapsed;
    elapsed = now - start;
    draw(elapsed);
    raf = window.requestAnimationFrame(frame);
  }

  function stop() {
    if (raf) window.cancelAnimationFrame(raf);
    raf = 0; start = 0;
  }

  function update() {
    var reduced = reduce && reduce.matches;
    if (btn) btn.hidden = reduced;
    if (reduced) { stop(); elapsed = 0; restoreFlat(); return; }
    stage.classList.add("is-moving");
    if (userPaused || !onScreen) { stop(); draw(elapsed); return; }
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
    }).observe(stage);
  }
  update();
})();
