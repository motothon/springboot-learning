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
            var document = {
              addEventListener: function() {},
              getElementById: function() { return {textContent: ""}; },
              body: {dataset: {}}
            };
            function URLSearchParams() { this.pairs = []; }
            URLSearchParams.prototype.append = function(name, value) {
              this.pairs.push(encodeURIComponent(name) + "=" + encodeURIComponent(value));
            };
            URLSearchParams.prototype.toString = function() { return this.pairs.join("&"); };
            function field(name, value, tag, query, body) {
              return {name: name, value: value, tag: tag, dataset: {query: query ? "true" : "", body: body ? "true" : ""}};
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
              }
              var captured = "";
              this.fetch = function(url, options) {
                var type = options.headers ? options.headers["Content-Type"] : "";
                var body = options.body == null ? "null" : String(options.body);
                captured = String(options.method) + "\\n" + String(url) + "\\n" + body + "\\n" + type;
                var promise = {
                  then: function() { return promise; },
                  catch: function() { return promise; }
                };
                return promise;
              };
              execute(form);
              return captured;
            }
            """;
}
