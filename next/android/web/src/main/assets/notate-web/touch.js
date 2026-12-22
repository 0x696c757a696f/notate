// Injected into every frame of a web document before the page's own scripts (document start).
//
// Write mode: a finger scrolls the page wherever it lands. Pages hang touch listeners on formulas (MathJax menus), images
// (zoom, lightbox), animations and canvases; such a listener may cancel the scroll, so the browser has to wait for the
// page's script before every scroll that starts there. On a page busy with an animation that wait is long, and with a
// listener that cancels, the page does not scroll at all. While `on`, those listeners are registered passive (they still
// run, but can no longer hold or cancel the scroll) and `touch-action` restrictions are lifted.
// Interact mode (`on` false): listeners are registered the way the page asked, so its widgets own the touches again.
// The mode can change while the page is open: every such listener is remembered and re-registered when it does.
(function () {
  if (window.__notateTouch) return;
  var T = (window.__notateTouch = { on: false });
  var TYPES = { touchstart: 1, touchmove: 1, wheel: 1, mousewheel: 1 };
  var ET = EventTarget.prototype, add = ET.addEventListener, remove = ET.removeEventListener;
  var hasWeak = typeof WeakRef === 'function';
  var entries = [];

  function targetOf(e) { return hasWeak ? e.ref.deref() : e.ref; }
  function find(t, type, fn, c) {
    for (var i = 0; i < entries.length; i++) {
      var e = entries[i];
      if (e.type === type && e.fn === fn && e.c === c && targetOf(e) === t) return i;
    }
    return -1;
  }
  function register(e, t) {
    var o = { capture: e.c };
    if (e.signal) o.signal = e.signal;
    if (T.on) o.passive = true; else if (e.passive !== undefined) o.passive = e.passive;
    add.call(t, e.type, e.h, o);
  }

  ET.addEventListener = function (type, fn, o) {
    if (!TYPES[type] || !fn) return add.apply(this, arguments);
    var obj = o !== null && typeof o === 'object';
    var passive = obj && 'passive' in o ? !!o.passive : undefined;
    if (passive === true) return add.apply(this, arguments);        // cannot hold a scroll anyway
    var t = this == null ? window : this;
    var c = obj ? !!o.capture : !!o;
    if (find(t, type, fn, c) >= 0) return;                            // the same listener twice is one listener
    var e = { ref: hasWeak ? new WeakRef(t) : t, type: type, fn: fn, c: c, passive: passive, signal: obj ? o.signal : undefined, h: fn };
    if (obj && o.once) {
      e.h = function (ev) {
        var i = entries.indexOf(e);
        if (i >= 0) entries.splice(i, 1);
        remove.call(this, type, e.h, c);
        return typeof fn === 'function' ? fn.call(this, ev) : fn.handleEvent(ev);
      };
    }
    entries.push(e);
    register(e, t);
  };

  ET.removeEventListener = function (type, fn, o) {
    if (!TYPES[type] || !fn) return remove.apply(this, arguments);
    var t = this == null ? window : this;
    var c = o !== null && typeof o === 'object' ? !!o.capture : !!o;
    var i = find(t, type, fn, c);
    if (i < 0) return remove.apply(this, arguments);
    var e = entries[i];
    entries.splice(i, 1);
    remove.call(t, type, e.h, c);
  };

  function style(on) {
    var s = document.getElementById('__notate_ta');
    if (!on) { if (s) s.remove(); return; }
    if (s) return;
    var root = document.head || document.documentElement;
    if (!root) return;                                               // document start: added again on DOMContentLoaded
    s = document.createElement('style');
    s.id = '__notate_ta';
    s.textContent = '*{touch-action:auto!important}';
    root.appendChild(s);
  }

  T.set = function (on) {
    on = !!on;
    if (T.on !== on) {
      T.on = on;
      entries = entries.filter(function (e) {
        var t = targetOf(e);
        if (!t) return false;                                         // the element is gone
        remove.call(t, e.type, e.h, e.c);
        register(e, t);
        return true;
      });
    }
    style(on);
    // Frames inside this one (embedded animations) follow.
    try { for (var i = 0; i < window.frames.length; i++) window.frames[i].postMessage({ __notateTouch: on }, '*'); } catch (err) {}
  };

  add.call(window, 'message', function (ev) {
    var d = ev.data;
    if (d && typeof d === 'object' && '__notateTouch' in d && ev.source === window.parent && window.parent !== window) {
      ev.stopImmediatePropagation();
      T.set(d.__notateTouch);
    }
  }, true);
  add.call(document, 'DOMContentLoaded', function () { style(T.on); });
})();
