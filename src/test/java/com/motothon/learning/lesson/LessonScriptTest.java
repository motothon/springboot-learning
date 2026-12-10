package com.motothon.learning.lesson;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LessonScriptTest {

    @Test
    void getLessonsSendNoBody() throws Exception {
        assertEquals("GET\n/api/hello\nnull\n", run("getHello"));
        assertEquals("GET\n/api/greetings/%E5%A4%AA%E9%83%8E?lang=ja\nnull\n", run("getGreeting"));
    }

    @Test
    void dataBodySendsJsonForWriteMethods() throws Exception {
        assertEquals("POST\n/api/notes\n{\"title\":\"a\",\"text\":\"こんにちは\"}\napplication/json", run("postNote"));
        assertEquals("PUT\n/api/notes/1\n{\"done\":\"true\"}\napplication/json", run("putNote"));
        assertEquals("DELETE\n/api/notes/1\n{\"unused\":\"\"}\napplication/json", run("deleteNote"));
    }

    @Test
    void numberBodyUsesJsonNumbersOrOmitsEmpty() throws Exception {
        assertEquals("POST\n/api/practice-logs\n{\"title\":\"a\"}\napplication/json", run("numberEmpty"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":0}\napplication/json", run("numberZero"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":-2}\napplication/json", run("numberNegative"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":1.5}\napplication/json", run("numberDecimal"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":\"abc\"}\napplication/json", run("numberText"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":\"1.2.3\"}\napplication/json", run("numberBroken"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":\"  \"}\napplication/json", run("numberBlank"));
        assertEquals("POST\n/api/practice-logs\n{\"minutes\":25}\napplication/json", run("numberTrimmed"));
    }

    @Test
    void booleanBodyUsesCheckboxState() throws Exception {
        assertEquals("POST\n/api/practice-logs\n{\"published\":true}\napplication/json", run("booleanOn"));
        assertEquals("POST\n/api/practice-logs\n{\"published\":false}\napplication/json", run("booleanOff"));
    }

    @Test
    void resultShowsStatusForSuccessAndError() throws Exception {
        assertEquals("POST /api/practice-logs\n201\n{\"id\":1}", run("showCreated"));
        assertEquals("POST /api/practice-logs\n400\n{\"status\":400}", run("showRejected"));
    }

    private static String run(String scenario) throws Exception {
        String script = Files.readString(Path.of("src/main/resources/static/lesson.js"), StandardCharsets.UTF_8);
        Context context = Context.enter();
        try {
            context.setLanguageVersion(Context.VERSION_ES6);
            Scriptable scope = context.initStandardObjects();
            context.evaluateString(scope, HARNESS, "harness.js", 1, null);
            context.evaluateString(scope, script, "lesson.js", 1, null);
            Function runScenario = (Function) scope.get("runScenario", scope);
            Object result = runScenario.call(context, scope, scope, new Object[]{scenario});
            return Context.toString(result);
        } finally {
            Context.exit();
        }
    }

    private static final String HARNESS = """
            var resultNode = {textContent: ""};
            var document = {
              addEventListener: function() {},
              getElementById: function(id) { return id === "result" ? resultNode : {textContent: ""}; },
              body: {dataset: {}}
            };
            function URLSearchParams() { this.pairs = []; }
            URLSearchParams.prototype.append = function(name, value) {
              this.pairs.push(encodeURIComponent(name) + "=" + encodeURIComponent(value));
            };
            URLSearchParams.prototype.toString = function() { return this.pairs.join("&"); };
            function field(name, value, tag, query, body, type, checked) {
              return {
                name: name,
                value: value,
                tag: tag,
                checked: checked === true,
                dataset: {query: query ? "true" : "", body: body ? "true" : "", type: type || ""}
              };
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
            function formFor(method, path, fields) {
              return {
                dataset: {method: method, path: path},
                querySelectorAll: function(selector) {
                  var wantInput = selector.indexOf("input") !== -1;
                  var wantArea = selector.indexOf("textarea") !== -1;
                  var matched = [];
                  fields.forEach(function(item) {
                    if (item.tag === "textarea" ? wantArea : wantInput) matched.push(item);
                  });
                  return matched;
                }
              };
            }
            function runScenario(name) {
              var form;
              if (name === "getHello") {
                form = formFor("GET", "{url}", [field("url", "/api/hello", "input", false, false)]);
              } else if (name === "getGreeting") {
                form = formFor("GET", "/api/greetings/{name}", [
                  field("name", "太郎", "input", false, false),
                  field("lang", "ja", "input", true, false)
                ]);
              } else if (name === "postNote") {
                form = formFor("POST", "/api/notes", [
                  field("title", "a", "input", false, true),
                  field("text", "こんにちは", "textarea", false, true)
                ]);
              } else if (name === "putNote") {
                form = formFor("PUT", "/api/notes/1", [field("done", "true", "input", false, true)]);
              } else if (name === "deleteNote") {
                form = formFor("DELETE", "/api/notes/1", [field("unused", "", "textarea", false, true)]);
              } else if (name === "numberEmpty") {
                form = formFor("POST", "/api/practice-logs", [
                  field("title", "a", "input", false, true),
                  field("minutes", "", "input", false, true, "number", false)
                ]);
              } else if (name === "numberZero") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "0", "input", false, true, "number", false)]);
              } else if (name === "numberNegative") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "-2", "input", false, true, "number", false)]);
              } else if (name === "numberDecimal") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "1.5", "input", false, true, "number", false)]);
              } else if (name === "numberText") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "abc", "input", false, true, "number", false)]);
              } else if (name === "numberBroken") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "1.2.3", "input", false, true, "number", false)]);
              } else if (name === "numberBlank") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", "  ", "input", false, true, "number", false)]);
              } else if (name === "numberTrimmed") {
                form = formFor("POST", "/api/practice-logs", [field("minutes", " 25 ", "input", false, true, "number", false)]);
              } else if (name === "booleanOn") {
                form = formFor("POST", "/api/practice-logs", [field("published", "on", "input", false, true, "boolean", true)]);
              } else if (name === "booleanOff") {
                form = formFor("POST", "/api/practice-logs", [field("published", "on", "input", false, true, "boolean", false)]);
              } else if (name === "showCreated" || name === "showRejected") {
                form = formFor("POST", "/api/practice-logs", [field("title", "a", "input", false, true)]);
              }
              var captured = "";
              this.fetch = function(url, options) {
                options = options || {};
                var type = options.headers ? options.headers["Content-Type"] : "";
                var body = options.body == null ? "null" : String(options.body);
                captured = String(options.method) + "\\n" + String(url) + "\\n" + body + "\\n" + type;
                var status = name === "showRejected" ? 400 : 201;
                var responseBody = name === "showRejected" ? "{\\"status\\":400}" : "{\\"id\\":1}";
                var response = {status: status, text: function() { return later(responseBody); }};
                return later(response);
              };
              execute(form);
              if (name === "showCreated" || name === "showRejected") {
                return resultNode.textContent;
              }
              return captured;
            }
            """;
}
