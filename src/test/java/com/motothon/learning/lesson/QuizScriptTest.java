package com.motothon.learning.lesson;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuizScriptTest {

    @Test
    void emptyQuizSaysThereIsNoQuizYet() throws Exception {
        String report = run("empty");
        assertEquals("クイズはまだありません", line(report, "body"));
    }

    @Test
    void questionsRenderAGradeButtonAndRadios() throws Exception {
        String report = run("render");
        assertTrue(report.contains("button=採点"));
        assertTrue(report.contains("radios=4"));
        assertFalse(report.contains("クイズはまだありません"));
    }

    @Test
    void submitPostsOnlyTheCheckedChoice() throws Exception {
        String report = run("submit");
        assertTrue(report.contains("POST /api/lessons/get-and-rest-controller/quiz/answers"));
        assertTrue(report.contains("application/json"));
        assertTrue(report.contains("{\"answers\":[{\"id\":\"get-mapping\",\"choice\":0}]}"));
        assertFalse(report.contains("rest-controller-json"));
    }

    @Test
    void showGradeShowsScoreMarksAndExplanations() throws Exception {
        String report = run("grade");
        assertEquals("1 / 3|正解 because-get|不正解 because-rest", line(report, "lines"));
        assertEquals("", line(report, "error"));
        assertFalse(report.contains("古いエラー"));
        assertFalse(report.contains("古い結果"));
    }

    @Test
    void showGradeClearsPreviousErrorAndScore() throws Exception {
        String report = run("clear");
        assertEquals("", line(report, "error"));
        assertEquals("1 / 3|正解 because-get|不正解 because-rest", line(report, "lines"));
        assertFalse(report.contains("古いエラー"), report);
        assertFalse(report.contains("古い結果"), report);
    }

    @Test
    void badStatusShowsStatusAndBody() throws Exception {
        String report = run("error");
        assertTrue(report.contains("error=400\n{\"status\":400,\"detail\":\"選択肢の番号が範囲外です\"}"));
    }

    private static String run(String scenario) throws Exception {
        String script = Files.readString(Path.of("src/main/resources/static/lesson.js"), StandardCharsets.UTF_8);
        Context context = Context.enter();
        try {
            context.setLanguageVersion(Context.VERSION_ES6);
            Scriptable scope = context.initStandardObjects();
            context.evaluateString(scope, HARNESS, "quiz-harness.js", 1, null);
            context.evaluateString(scope, script, "lesson.js", 1, null);
            Function runScenario = (Function) scope.get("runScenario", scope);
            Object result = runScenario.call(context, scope, scope, new Object[]{scenario});
            return Context.toString(result);
        } finally {
            Context.exit();
        }
    }

    private static String line(String report, String key) {
        for (String line : report.split("\n")) {
            if (line.startsWith(key + "=")) {
                return line.substring(key.length() + 1);
            }
        }
        throw new AssertionError(report);
    }

    private static final String HARNESS = """
            function element(tag) {
              var node = {
                tagName: tag,
                id: "",
                children: [],
                dataset: {},
                type: "",
                name: "",
                value: "",
                checked: false,
                _text: "",
                listeners: {},
                append: function() {
                  for (var i = 0; i < arguments.length; i++) {
                    var child = arguments[i];
                    if (typeof child === "string") node._text += child;
                    else node.children.push(child);
                  }
                },
                addEventListener: function(type, fn) { node.listeners[type] = fn; },
                querySelector: function(selector) { return queryChecked(node, selector); }
              };
              Object.defineProperty(node, "textContent", {
                get: function() { return node._text; },
                set: function(value) {
                  node._text = value == null ? "" : String(value);
                  node.children = [];
                }
              });
              return node;
            }
            function queryChecked(root, selector) {
              var match = selector.match(/input\\[name="([^"]+)"\\]:checked/);
              var name = match ? match[1] : "";
              var found = null;
              function walk(current) {
                if (!current || found) return;
                if (current.tagName === "input" && current.type === "radio" && current.name === name && current.checked) {
                  found = current;
                  return;
                }
                (current.children || []).forEach(walk);
              }
              walk(root);
              return found;
            }
            function walk(node, visit) {
              if (!node) return;
              visit(node);
              (node.children || []).forEach(function(child) { walk(child, visit); });
            }
            function later(value) {
              return {
                then: function(onOk, onErr) {
                  try {
                    var next = onOk ? onOk(value) : value;
                    if (next && typeof next.then === "function") return next;
                    return later(next);
                  } catch (error) {
                    if (onErr) onErr(error);
                    return later("");
                  }
                },
                catch: function(onErr) { return this.then(null, onErr); }
              };
            }
            var nodes = {
              "quiz-body": element("div"),
              "quiz-score": element("div"),
              "quiz-error": element("pre")
            };
            var document = {
              getElementById: function(id) { return nodes[id] || null; },
              createElement: function(tag) { return element(tag); },
              createTextNode: function(text) {
                var node = element("#text");
                node.textContent = String(text);
                return node;
              },
              body: {dataset: {lessonId: "get-and-rest-controller"}},
              addEventListener: function() {}
            };
            function runScenario(name) {
              var getBody = "[]";
              var postStatus = 200;
              var postBody = "{\\"correctCount\\":1,\\"questionCount\\":2,\\"results\\":[{\\"id\\":\\"get-mapping\\",\\"correct\\":true,\\"explanation\\":\\"because\\"}]}";
              if (name === "render" || name === "submit" || name === "error") {
                getBody = JSON.stringify([
                  {id: "get-mapping", prompt: "GET?", choices: ["@GetMapping", "@PostMapping"]},
                  {id: "rest-controller-json", prompt: "JSON?", choices: ["html", "json"]}
                ]);
              }
              if (name === "error") {
                postStatus = 400;
                postBody = "{\\"status\\":400,\\"detail\\":\\"選択肢の番号が範囲外です\\"}";
              }
              var captured = "";
              this.fetch = function(url, options) {
                options = options || {};
                var method = options.method || "GET";
                var status = method === "POST" ? postStatus : 200;
                var body = method === "POST" ? postBody : getBody;
                if (method === "POST") {
                  var type = options.headers ? options.headers["Content-Type"] : "";
                  captured = method + " " + url + "\\n" + type + "\\n" + options.body;
                }
                var response = {ok: status >= 200 && status < 300, status: status, text: function() { return later(body); }};
                return later(response);
              };
              loadQuiz();
              if (name === "clear") {
                nodes["quiz-error"].textContent = "古いエラー";
                var stale = document.createElement("p");
                stale.textContent = "古い結果";
                nodes["quiz-score"].append(stale);
                showGrade({
                  correctCount: 1,
                  questionCount: 3,
                  results: [
                    {id: "get-mapping", correct: true, explanation: "because-get"},
                    {id: "rest-controller-json", correct: false, explanation: "because-rest"}
                  ]
                });
              }
              if (name === "grade") {
                nodes["quiz-error"].textContent = "古いエラー";
                var stale = element("p");
                stale.textContent = "古い結果";
                nodes["quiz-score"].append(stale);
                showGrade({
                  correctCount: 1,
                  questionCount: 3,
                  results: [
                    {id: "get-mapping", correct: true, explanation: "because-get"},
                    {id: "rest-controller-json", correct: false, explanation: "because-rest"}
                  ]
                });
              }
              if (name === "submit" || name === "error") {
                var form = nodes["quiz-body"].children[0];
                var checked = false;
                walk(form, function(node) {
                  if (!checked && node.tagName === "input" && node.name === "get-mapping") {
                    node.checked = true;
                    checked = true;
                  }
                });
                form.listeners.submit({preventDefault: function() {}});
              }
              var radios = 0;
              var button = "";
              var lines = [];
              walk(nodes["quiz-body"], function(node) {
                if (node.tagName === "input" && node.type === "radio") radios++;
                if (node.tagName === "button") button = node.textContent;
              });
              walk(nodes["quiz-score"], function(node) {
                if (node.tagName === "p") lines.push(node.textContent);
              });
              return "body=" + nodes["quiz-body"].textContent
                + "\\nlines=" + lines.join("|")
                + "\\nerror=" + nodes["quiz-error"].textContent
                + "\\nbutton=" + button
                + "\\nradios=" + radios
                + "\\n" + captured;
            }
            """;
}
