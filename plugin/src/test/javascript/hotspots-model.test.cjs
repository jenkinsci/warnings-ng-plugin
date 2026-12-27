const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const vm = require("node:vm");

const script = fs.readFileSync(path.join(__dirname,
  "../../main/resources/io/jenkins/plugins/analysis/core/model/HotspotsModel/hotspots-model.js"), "utf8");

function render(stored, changed) {
  let value;
  let configuration;
  let onChange;
  const document = {};
  const window = {};
  function $(selector) {
    if (selector === document) {
      return { ready: (callback) => callback() };
    }
    if (selector === "#wng-hotspots-top") {
      return {
        val(next) {
          if (arguments.length) { value = String(next); return this; }
          return value;
        }
      };
    }
    return {
      val: () => "all",
      on: (event, callback) => { if (typeof selector === "string" && selector.includes("#wng-hotspots-top")) { onChange = callback; } }
    };
  }
  const WarningsCharts = {
    createStorage: () => ({ read: () => stored, write() {}, restoreSelection() {} }),
    showToolIcon() {},
    getCssColor() {}
  };
  vm.runInNewContext(script, {
    document, window, jQuery3: $, WarningsCharts,
    proxy: { getHotspots: (json) => { configuration = JSON.parse(json); } }
  });
  if (changed !== undefined) {
    value = changed;
    onChange();
  }
  return { displayed: value, sent: configuration.numberOfHotspots };
}

test("clamps restored counts to the displayed and requested range", () => {
  assert.deepEqual(render("101"), { displayed: "100", sent: 100 });
  assert.deepEqual(render("-2"), { displayed: "1", sent: 1 });
});

test("normalizes edited counts and defaults empty input", () => {
  assert.deepEqual(render(null, "1e3"), { displayed: "100", sent: 100 });
  assert.deepEqual(render(null, "4.8"), { displayed: "4", sent: 4 });
  assert.deepEqual(render(null, ""), { displayed: "10", sent: 10 });
});
