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
    const request = buildLessonRequest(form);
    if (!request.ok) {
        result.textContent = request.error;
        return;
    }
    const options = {method: request.method};
    if (request.body !== null) {
        options.body = request.body;
        options.headers = {"Content-Type": "application/json"};
    }
    fetch(request.url, options)
        .then((response) => response.text().then((body) => {
            result.textContent = request.method + " " + request.url + "\n" + String(response.status) + "\n" + body;
        }))
        .catch((error) => {
            result.textContent = request.method + " " + request.url + "\n" + String(error);
        });
}

function buildLessonRequest(form) {
    const method = form.dataset.method || "GET";
    let path = form.dataset.path || "";
    const fields = form.querySelectorAll("input, textarea");
    fields.forEach((field) => {
        const token = "{" + field.name + "}";
        if (path.includes(token)) {
            path = path.split(token).join(encodePathPiece(field.value));
        }
    });
    if (!isSameOriginPath(path)) {
        return {ok: false, error: "エラー: パスは / で始まる同一オリジンだけです"};
    }
    const params = new URLSearchParams();
    const payload = {};
    let hasBody = false;
    fields.forEach((field) => {
        if (field.dataset.query === "true") {
            params.append(field.name, field.value);
        }
        if (field.dataset.body === "true") {
            payload[field.name] = field.value;
            hasBody = true;
        }
    });
    const query = params.toString();
    const url = query === "" ? path : path + (path.includes("?") ? "&" : "?") + query;
    return {ok: true, method: method, url: url, body: hasBody ? JSON.stringify(payload) : null};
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
