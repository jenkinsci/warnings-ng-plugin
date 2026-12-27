const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const vm = require("node:vm");

const script = fs.readFileSync(path.join(__dirname,
  "../../main/resources/io/jenkins/plugins/analysis/core/model/SourceModel/source-model.js"), "utf8");

function renderMarkers(hash) {
  const markers = [{ id: "issue-42", dataset: {} }, { id: "issue-43", dataset: {} }];
  const events = [];
  const select = { value: "selected", options: [{ value: "selected" }], addEventListener() {} };
  const document = {
    readyState: "complete",
    getElementById: () => null,
    querySelector: (selector) => selector === "#wng-source-show" ? select : null,
    querySelectorAll: () => markers,
    dispatchEvent: (event) => events.push(event.type)
  };
  vm.runInNewContext(script, {
    document,
    window: { location: { hash, search: "" }, addEventListener() {} },
    localStorage: { getItem: () => null },
    URLSearchParams,
    CustomEvent: class { constructor(type) { this.type = type; } }
  });
  return { hidden: markers.map((marker) => marker.hidden), events };
}

test("selects a marker from a percent-encoded fragment", () => {
  assert.deepEqual(renderMarkers("#issue%2D42"), {
    hidden: [false, true], events: ["prism-markers-changed"]
  });
});

test("continues filtering when the fragment has invalid percent encoding", () => {
  assert.deepEqual(renderMarkers("#issue-%E0%A4"), {
    hidden: [true, true], events: ["prism-markers-changed"]
  });
});
