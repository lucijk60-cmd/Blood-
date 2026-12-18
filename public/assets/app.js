/* Blood Donor Alert - blood group compatibility checker.
   Red-cell (donor -> patient) compatibility. No external requests, no cookies. */
(function () {
  "use strict";

  var compatibility = {
    "A+": { donateTo: ["A+", "AB+"], receiveFrom: ["A+", "A-", "O+", "O-"] },
    "A-": { donateTo: ["A+", "A-", "AB+", "AB-"], receiveFrom: ["A-", "O-"] },
    "B+": { donateTo: ["B+", "AB+"], receiveFrom: ["B+", "B-", "O+", "O-"] },
    "B-": { donateTo: ["B+", "B-", "AB+", "AB-"], receiveFrom: ["B-", "O-"] },
    "AB+": {
      donateTo: ["AB+"],
      receiveFrom: ["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"]
    },
    "AB-": { donateTo: ["AB+", "AB-"], receiveFrom: ["AB-", "A-", "B-", "O-"] },
    "O+": { donateTo: ["O+", "A+", "B+", "AB+"], receiveFrom: ["O+", "O-"] },
    "O-": {
      donateTo: ["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"],
      receiveFrom: ["O-"]
    }
  };

  var groups = Object.keys(compatibility);
  var buttonsEl = document.getElementById("groupButtons");
  var donateEl = document.getElementById("donateToList");
  var receiveEl = document.getElementById("receiveFromList");
  var donateLabel = document.getElementById("donateToLabel");
  var receiveLabel = document.getElementById("receiveFromLabel");
  var statusEl = document.getElementById("compatStatus");
  var activeGroup = "O+";

  function chips(target, list) {
    target.textContent = "";
    list.forEach(function (g) {
      var span = document.createElement("span");
      span.className = "group-chip";
      span.textContent = g;
      target.appendChild(span);
    });
  }

  function render() {
    buttonsEl.textContent = "";
    groups.forEach(function (g) {
      var btn = document.createElement("button");
      btn.type = "button";
      btn.className = "group-btn";
      btn.textContent = g;
      btn.setAttribute("role", "tab");
      btn.setAttribute("aria-selected", g === activeGroup ? "true" : "false");
      btn.setAttribute("tabindex", g === activeGroup ? "0" : "-1");
      btn.setAttribute("aria-controls", "compatPanels");
      btn.addEventListener("click", function () {
        select(g);
      });
      buttonsEl.appendChild(btn);
    });

    var info = compatibility[activeGroup];
    donateLabel.textContent = activeGroup + " গ্রুপ যাঁদের রক্ত দিতে পারবেন:";
    receiveLabel.textContent = activeGroup + " গ্রুপ যাঁদের থেকে রক্ত নিতে পারবেন:";
    chips(donateEl, info.donateTo);
    chips(receiveEl, info.receiveFrom);
    statusEl.textContent =
      activeGroup + " গ্রুপ: " + info.donateTo.length + "টি গ্রুপকে রক্ত দিতে এবং " +
      info.receiveFrom.length + "টি গ্রুপ থেকে রক্ত নিতে পারেন।";
  }

  function select(group) {
    activeGroup = group;
    render();
    var buttons = buttonsEl.querySelectorAll(".group-btn");
    buttons.forEach(function (b) {
      if (b.textContent === group) b.focus();
    });
  }

  buttonsEl.addEventListener("keydown", function (event) {
    var idx = groups.indexOf(activeGroup);
    if (event.key === "ArrowRight" || event.key === "ArrowDown") {
      event.preventDefault();
      select(groups[(idx + 1) % groups.length]);
    } else if (event.key === "ArrowLeft" || event.key === "ArrowUp") {
      event.preventDefault();
      select(groups[(idx - 1 + groups.length) % groups.length]);
    }
  });

  render();
})();
