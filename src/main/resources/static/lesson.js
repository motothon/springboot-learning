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
    loadQuiz();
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
            const typed = typedBodyValue(field);
            if (!typed.omit) {
                payload[field.name] = typed.value;
            }
            hasBody = true;
        }
    });
    const query = params.toString();
    const url = query === "" ? path : path + (path.includes("?") ? "&" : "?") + query;
    return {ok: true, method: method, url: url, body: hasBody ? JSON.stringify(payload) : null};
}

function typedBodyValue(field) {
    const kind = field.dataset.type;
    if (kind === "number") {
        return typedNumber(field.value);
    }
    if (kind === "boolean") {
        return {omit: false, value: field.checked === true};
    }
    return {omit: false, value: field.value};
}

function typedNumber(raw) {
    if (raw === "") {
        return {omit: true};
    }
    const numeric = Number(raw);
    if (raw.trim() !== "" && Number.isFinite(numeric)) {
        return {omit: false, value: numeric};
    }
    return {omit: false, value: raw};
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

function loadQuiz() {
    const slot = document.getElementById("quiz-body");
    const lessonId = document.body && document.body.dataset ? document.body.dataset.lessonId : "";
    if (!slot || !lessonId) {
        return;
    }
    const url = "/api/lessons/" + encodeURIComponent(lessonId) + "/quiz";
    fetch(url)
        .then((response) => response.text().then((text) => {
            if (!response.ok) {
                showQuizError(response.status, text);
                return;
            }
            const questions = JSON.parse(text);
            if (!questions.length) {
                slot.textContent = "クイズはまだありません";
                return;
            }
            renderQuiz(slot, lessonId, questions);
        }))
        .catch((error) => {
            showQuizError(0, String(error));
        });
}

function renderQuiz(slot, lessonId, questions) {
    const form = document.createElement("form");
    form.id = "quiz-form";
    questions.forEach((question) => {
        const fieldset = document.createElement("fieldset");
        const legend = document.createElement("legend");
        legend.textContent = question.prompt;
        fieldset.append(legend);
        question.choices.forEach((choice, index) => {
            const label = document.createElement("label");
            const input = document.createElement("input");
            input.type = "radio";
            input.name = question.id;
            input.value = String(index);
            label.append(input, document.createTextNode(choice));
            fieldset.append(label);
        });
        form.append(fieldset);
    });
    const button = document.createElement("button");
    button.type = "submit";
    button.textContent = "採点";
    form.append(button);
    form.addEventListener("submit", (event) => {
        event.preventDefault();
        submitQuiz(form, lessonId, questions);
    });
    slot.textContent = "";
    slot.append(form);
}

function submitQuiz(form, lessonId, questions) {
    const answers = [];
    questions.forEach((question) => {
        const selected = form.querySelector('input[name="' + question.id + '"]:checked');
        if (selected) {
            answers.push({id: question.id, choice: Number(selected.value)});
        }
    });
    const url = "/api/lessons/" + encodeURIComponent(lessonId) + "/quiz/answers";
    fetch(url, {
        method: "POST",
        headers: {"Content-Type": "application/json"},
        body: JSON.stringify({answers: answers})
    }).then((response) => response.text().then((text) => {
        if (!response.ok) {
            showQuizError(response.status, text);
            return;
        }
        showGrade(JSON.parse(text));
    })).catch((error) => {
        showQuizError(0, String(error));
    });
}

function showGrade(grade) {
    document.getElementById("quiz-error").textContent = "";
    const score = document.getElementById("quiz-score");
    score.textContent = "";
    const summary = document.createElement("p");
    summary.textContent = grade.correctCount + " / " + grade.questionCount;
    score.append(summary);
    grade.results.forEach((item) => {
        const line = document.createElement("p");
        line.textContent = (item.correct ? "正解" : "不正解") + " " + item.explanation;
        score.append(line);
    });
}

function showQuizError(status, text) {
    document.getElementById("quiz-error").textContent = String(status) + "\n" + text;
}
