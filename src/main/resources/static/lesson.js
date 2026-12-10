"use strict";

document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("lesson-form");
    if (form) {
        form.addEventListener("submit", (event) => {
            event.preventDefault();
            execute(form);
        });
    }
    loadSources();
});

function execute(form) {
    const result = document.getElementById("result");
    const method = form.dataset.method || "GET";
    let path = form.dataset.path || "";
    const inputs = form.querySelectorAll("input");
    inputs.forEach((input) => {
        const token = "{" + input.name + "}";
        if (path.includes(token)) {
            path = path.split(token).join(encodePathPiece(input.value));
        }
    });
    if (!isSameOriginPath(path)) {
        result.textContent = "エラー: パスは / で始まる同一オリジンだけです";
        return;
    }
    const params = new URLSearchParams();
    inputs.forEach((input) => {
        if (input.dataset.query === "true") {
            params.append(input.name, input.value);
        }
    });
    const query = params.toString();
    const url = query === "" ? path : path + (path.includes("?") ? "&" : "?") + query;
    fetch(url, {method: method})
        .then((response) => response.text().then((body) => {
            result.textContent = method + " " + url + "\n" + String(response.status) + "\n" + body;
        }))
        .catch((error) => {
            result.textContent = method + " " + url + "\n" + String(error);
        });
}

function encodePathPiece(raw) {
    if (!raw.startsWith("/")) {
        return encodeURIComponent(raw);
    }
    return raw.split("/").map((segment) => encodeURIComponent(segment)).join("/");
}

function isSameOriginPath(path) {
    return path.startsWith("/")
        && !path.startsWith("//")
        && !path.includes("://")
        && !path.includes("\\");
}

function loadSources() {
    const list = document.getElementById("source-list");
    const lessonId = document.body.dataset.lessonId;
    if (!list || !lessonId) {
        return;
    }
    const url = "/api/lessons/" + encodeURIComponent(lessonId) + "/sources";
    fetch(url)
        .then((response) => {
            if (!response.ok) {
                list.textContent = "ソースの取得に失敗しました (" + response.status + ")";
                return null;
            }
            return response.json();
        })
        .then((sources) => {
            if (!sources) {
                return;
            }
            list.textContent = "";
            sources.forEach((source) => {
                const block = document.createElement("section");
                const name = document.createElement("h3");
                name.textContent = source.className;
                const code = document.createElement("pre");
                code.textContent = source.source;
                block.append(name, code);
                list.append(block);
            });
        })
        .catch((error) => {
            list.textContent = "ソースの取得に失敗しました (" + error + ")";
        });
}
